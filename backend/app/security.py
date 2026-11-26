import hashlib
import hmac
import ipaddress
import logging
import os
import re
import secrets
import uuid
from datetime import datetime, timedelta, timezone
from typing import Tuple

import jwt
import phonenumbers
from phonenumbers import NumberParseException, PhoneNumberFormat

logger = logging.getLogger("paysaathi.security")

OTP_CTX_RE = re.compile(
    r"(?i)(otp|pin|passcode|verification\s*code|cvv|mpin|upi\s*pin)([\s:is=-]{1,12})(\d{3,8})\b"
)
PAN_RE = re.compile(r"\b[A-Z]{5}\d{4}[A-Z]\b")
AADHAAR_RE = re.compile(r"\b\d{4}[\s-]?\d{4}[\s-]?\d{4}\b")
ACCOUNT_RE = re.compile(r"\b(?:\d[\s-]?){12,19}\b")

MIN_SECRET_LENGTH = 32


def _require_secret(env_name: str) -> str:
    value = os.getenv(env_name, "").strip()
    if len(value) < MIN_SECRET_LENGTH:
        raise RuntimeError(
            f"{env_name} must be set to a stable secret of at least {MIN_SECRET_LENGTH} characters "
            f"in backend/.env. Generate one with: "
            f"python3 -c \"import secrets; print(secrets.token_urlsafe(48))\""
        )
    return value


def get_jwt_secret() -> str:
    return _require_secret("JWT_SECRET_KEY")


def get_otp_pepper() -> str:
    return _require_secret("OTP_HASH_PEPPER")


def validate_security_config() -> None:
    """Fail fast at FastAPI startup if required cryptographic secrets are missing or weak."""
    get_jwt_secret()
    get_otp_pepper()


def _parse_trusted_proxy_networks() -> list:
    raw = os.getenv("TRUSTED_PROXY_IPS", "").strip()
    if not raw:
        return []
    networks = []
    for entry in raw.split(","):
        token = entry.strip()
        if not token:
            continue
        try:
            networks.append(ipaddress.ip_network(token, strict=False))
        except ValueError:
            logger.warning("Ignoring invalid TRUSTED_PROXY_IPS entry: %s", token)
    return networks


def extract_trusted_client_ip(direct_ip: str | None, forwarded_for: str | None) -> str:
    """
    Return the client IP for rate limiting.
    Trusts X-Forwarded-For ONLY when the direct TCP peer IP belongs to TRUSTED_PROXY_IPS.
    """
    peer = (direct_ip or "").strip()
    if not peer:
        return "unknown"

    trusted_networks = _parse_trusted_proxy_networks()
    if not trusted_networks or not forwarded_for:
        return peer[:64]

    try:
        peer_addr = ipaddress.ip_address(peer)
    except ValueError:
        return peer[:64]

    if not any(peer_addr in net for net in trusted_networks):
        return peer[:64]

    # Walk X-Forwarded-For from right to left, stripping trusted proxies to find the first untrusted client IP
    hops = [hop.strip() for hop in forwarded_for.split(",") if hop.strip()]
    for hop in reversed(hops):
        try:
            hop_addr = ipaddress.ip_address(hop)
        except ValueError:
            continue
        if not any(hop_addr in net for net in trusted_networks):
            return str(hop_addr)[:64]

    return peer[:64]


def get_access_token_ttl_minutes() -> int:
    return max(5, int(os.getenv("ACCESS_TOKEN_EXPIRE_MINUTES", "30")))


def get_refresh_token_ttl_days() -> int:
    return max(1, int(os.getenv("REFRESH_TOKEN_EXPIRE_DAYS", "30")))


def get_otp_expire_seconds() -> int:
    return max(60, int(os.getenv("OTP_EXPIRE_SECONDS", "300")))


def get_otp_resend_cooldown_seconds() -> int:
    return max(15, int(os.getenv("OTP_RESEND_COOLDOWN_SECONDS", "60")))


def get_otp_max_attempts() -> int:
    return max(3, int(os.getenv("OTP_MAX_ATTEMPTS", "5")))


def get_otp_max_requests_per_phone_hour() -> int:
    return max(2, int(os.getenv("OTP_MAX_REQUESTS_PER_PHONE_HOUR", "5")))


def get_otp_max_requests_per_ip_hour() -> int:
    return max(5, int(os.getenv("OTP_MAX_REQUESTS_PER_IP_HOUR", "15")))


def mask_sensitive_text(raw: str) -> str:
    text = raw.strip()
    text = OTP_CTX_RE.sub(r"\1\2[OTP_MASKED]", text)
    text = PAN_RE.sub("[PAN_MASKED]", text)
    text = AADHAAR_RE.sub("[ID_MASKED]", text)
    text = ACCOUNT_RE.sub("[ACCOUNT_MASKED]", text)
    return text


def normalize_identifier_key(raw_identifier: str) -> str:
    normalized = re.sub(r"\s+", "", raw_identifier.strip().lower())
    digest = hashlib.sha256(normalized.encode("utf-8")).hexdigest()[:32]
    return f"id_{digest}"


def normalize_phone_e164(raw_phone: str, region_iso: str | None = None) -> Tuple[str, str]:
    """
    Validate and normalize any international phone number into canonical E.164 format
    using Google's libphonenumber (Python phonenumbers port).
    Returns (e164_string, detected_iso_region).
    Raises ValueError if the number is invalid.
    """
    cleaned = raw_phone.strip()
    if not cleaned:
        raise ValueError("Phone number is required.")

    default_region = None if cleaned.startswith("+") else (region_iso or "IN").strip().upper()
    try:
        parsed = phonenumbers.parse(cleaned, default_region)
    except NumberParseException as exc:
        raise ValueError("Please enter a valid international phone number.") from exc

    if not phonenumbers.is_possible_number(parsed) or not phonenumbers.is_valid_number(parsed):
        raise ValueError("The phone number is not valid for the selected country.")

    e164 = phonenumbers.format_number(parsed, PhoneNumberFormat.E164)
    detected_region = phonenumbers.region_code_for_number(parsed) or (default_region or "IN")
    return e164, detected_region


def mask_phone_e164(phone_e164: str) -> str:
    if len(phone_e164) <= 6:
        return phone_e164
    return f"{phone_e164[:4]}••••{phone_e164[-4:]}"


def generate_secure_otp() -> str:
    """Generate a cryptographically random 6-digit OTP using OS entropy."""
    return f"{secrets.randbelow(1_000_000):06d}"


def hash_otp(otp_code: str, phone_e164: str) -> Tuple[str, str]:
    """Return (otp_hash_hex, salt_hex) using PBKDF2-HMAC-SHA256 with random salt and server pepper."""
    salt = secrets.token_bytes(16)
    material = f"{phone_e164}:{otp_code}:{get_otp_pepper()}".encode("utf-8")
    digest = hashlib.pbkdf2_hmac("sha256", material, salt, 120_000)
    return digest.hex(), salt.hex()


def verify_otp(otp_code: str, phone_e164: str, stored_hash: str, salt_hex: str) -> bool:
    try:
        salt = bytes.fromhex(salt_hex)
        material = f"{phone_e164}:{otp_code}:{get_otp_pepper()}".encode("utf-8")
        digest = hashlib.pbkdf2_hmac("sha256", material, salt, 120_000)
        return hmac.compare_digest(digest.hex(), stored_hash)
    except ValueError:
        return False


def create_access_token(user_id: str, phone_e164: str) -> Tuple[str, int]:
    ttl_seconds = get_access_token_ttl_minutes() * 60
    now = datetime.now(timezone.utc)
    payload = {
        "sub": user_id,
        "phone": phone_e164,
        "typ": "access",
        "jti": str(uuid.uuid4()),
        "iat": int(now.timestamp()),
        "exp": int((now + timedelta(seconds=ttl_seconds)).timestamp()),
    }
    token = jwt.encode(payload, get_jwt_secret(), algorithm="HS256")
    return token, ttl_seconds


def decode_access_token(token: str) -> dict:
    payload = jwt.decode(token, get_jwt_secret(), algorithms=["HS256"])
    if payload.get("typ") != "access" or not payload.get("sub"):
        raise jwt.InvalidTokenError("Invalid access token type.")
    return payload


def generate_refresh_token() -> str:
    return secrets.token_urlsafe(48)


def hash_refresh_token(raw_token: str) -> str:
    return hashlib.sha256(raw_token.encode("utf-8")).hexdigest()
