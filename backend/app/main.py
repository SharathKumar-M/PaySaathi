from contextlib import asynccontextmanager
import json
import os
from datetime import datetime, timedelta, timezone
from pathlib import Path
from typing import List, Optional

from dotenv import load_dotenv
from fastapi import Depends, FastAPI, HTTPException, Request, status
from fastapi.middleware.cors import CORSMiddleware
from pydantic import BaseModel, Field
from sqlalchemy import desc
from sqlalchemy.exc import IntegrityError
from sqlalchemy.orm import Session

load_dotenv(dotenv_path=Path(__file__).resolve().parents[1] / ".env")

from .auth_deps import get_current_user  # noqa: E402
from .database import get_db  # noqa: E402
from .ml.fraud_model import fraud_ensemble  # noqa: E402
from .models import (  # noqa: E402
    IncidentReport,
    MessageAnalysis,
    OtpChallenge,
    PaymentCheck,
    RefreshSession,
    ScamGymProgress,
    ScamReputation,
    User,
    utcnow,
)
from .security import (  # noqa: E402
    create_access_token,
    extract_trusted_client_ip,
    generate_refresh_token,
    generate_secure_otp,
    get_otp_expire_seconds,
    get_otp_max_attempts,
    get_otp_max_requests_per_ip_hour,
    get_otp_max_requests_per_phone_hour,
    get_otp_resend_cooldown_seconds,
    get_refresh_token_ttl_days,
    hash_otp,
    hash_refresh_token,
    mask_phone_e164,
    mask_sensitive_text,
    normalize_identifier_key,
    normalize_phone_e164,
    validate_security_config,
    verify_otp,
)
from .sms_provider import SmsConfigurationError, SmsDeliveryError, send_otp_sms  # noqa: E402


@asynccontextmanager
async def lifespan(_app: FastAPI):
    # Fail securely at startup if stable JWT_SECRET_KEY or OTP_HASH_PEPPER is missing
    validate_security_config()
    yield


app = FastAPI(
    title="PaySaathi Anti-Fraud & Phone OTP API",
    version="2.1.0",
    lifespan=lifespan,
)

_allowed_origins = [
    origin.strip()
    for origin in os.getenv("CORS_ALLOWED_ORIGINS", "http://localhost:3000").split(",")
    if origin.strip() and origin.strip() != "*"
]
app.add_middleware(
    CORSMiddleware,
    allow_origins=_allowed_origins,
    allow_credentials=False,
    allow_methods=["GET", "POST", "PATCH", "DELETE", "OPTIONS"],
    allow_headers=["Authorization", "Content-Type"],
)


# --- Pydantic Schemas ---

class OtpRequestPayload(BaseModel):
    phone_number: str = Field(..., min_length=4, max_length=32)
    country_iso: Optional[str] = Field(None, min_length=2, max_length=4)


class OtpVerifyPayload(BaseModel):
    challenge_id: str = Field(..., min_length=8, max_length=64)
    phone_number: str = Field(..., min_length=4, max_length=32)
    country_iso: Optional[str] = Field(None, min_length=2, max_length=4)
    otp_code: str = Field(..., pattern=r"^\d{6}$")
    display_name: Optional[str] = Field(None, max_length=120)
    preferred_language: Optional[str] = Field("en", pattern="^(en|hi|kn)$")
    device_label: Optional[str] = Field("Android Device", max_length=120)


class RefreshTokenPayload(BaseModel):
    refresh_token: str = Field(..., min_length=16, max_length=256)
    device_label: Optional[str] = Field("Android Device", max_length=120)


class LogoutPayload(BaseModel):
    refresh_token: str = Field(..., min_length=16, max_length=256)


class UserProfileUpdatePayload(BaseModel):
    display_name: Optional[str] = Field(None, min_length=1, max_length=120)
    preferred_language: Optional[str] = Field(None, pattern="^(en|hi|kn)$")


class RiskEvaluateRequest(BaseModel):
    upi_id: str = Field(..., min_length=1, max_length=120)
    payee_name: str = Field("", max_length=120)
    amount_inr: float = Field(0.0, ge=0.0, le=10_000_000.0)
    input_mode: str = Field("MANUAL", pattern="^(QR|MANUAL)$")
    pressure_flags: List[str] = Field(default_factory=list)


class PaymentCheckSaveRequest(BaseModel):
    upi_id: str = Field(..., min_length=1, max_length=120)
    payee_name: str = Field("", max_length=120)
    amount_inr: float = Field(0.0, ge=0.0, le=10_000_000.0)
    input_mode: str = Field("MANUAL", pattern="^(QR|MANUAL)$")
    pressure_flags: List[str] = Field(default_factory=list)
    risk_level: str = Field(..., pattern="^(GREEN|AMBER|RED)$")
    risk_score: int = Field(..., ge=0, le=100)
    reasons: List[str] = Field(default_factory=list)


class MessageAnalysisCreateRequest(BaseModel):
    masked_excerpt: str = Field(..., min_length=1, max_length=1000)
    source_type: str = Field("TEXT", pattern="^(TEXT|SCREENSHOT)$")
    risk_level: str = Field("AMBER", pattern="^(GREEN|AMBER|RED)$")
    fraud_pattern: str = Field("NONE", max_length=64)
    summary: str = Field(..., min_length=1, max_length=2000)
    red_flags: List[str] = Field(default_factory=list)
    recommended_action: str = Field("", max_length=600)
    masked_count: int = Field(0, ge=0, le=1000)


class ScamGymProgressCreateRequest(BaseModel):
    scenario_id: str = Field(..., min_length=1, max_length=64)
    selected_choice: str = Field(..., min_length=1, max_length=64)
    correct: bool


class IncidentCreateRequest(BaseModel):
    suspect_identifier: str = Field(..., min_length=1, max_length=120)
    identifier_type: str = Field("UPI", pattern="^(UPI|PHONE|HANDLE)$")
    scam_category: str = Field(..., min_length=1, max_length=64)
    masked_description: str = Field(..., min_length=1, max_length=1000)
    amount_lost_inr: float = Field(0.0, ge=0.0, le=100_000_000.0)
    share_to_reputation: bool = True


# --- Helpers ---

def _user_to_dict(user: User) -> dict:
    return {
        "id": user.id,
        "phone_e164": user.phone_e164,
        "country_iso": user.country_iso,
        "display_name": user.display_name,
        "preferred_language": user.preferred_language,
        "is_phone_verified": user.is_phone_verified,
        "created_at": user.created_at.isoformat() if user.created_at else None,
        "last_login_at": user.last_login_at.isoformat() if user.last_login_at else None,
    }


def _client_ip(request: Request) -> str:
    direct_ip = request.client.host if request.client else None
    forwarded = request.headers.get("x-forwarded-for")
    return extract_trusted_client_ip(direct_ip=direct_ip, forwarded_for=forwarded)


def _ensure_utc(dt: datetime) -> datetime:
    if dt.tzinfo is None:
        return dt.replace(tzinfo=timezone.utc)
    return dt


# --- Health ---

@app.get("/health")
def health_check():
    return {
        "status": "ok",
        "service": "paysaathi-fastapi",
        "auth_mode": "phone_sms_otp_jwt",
    }


# --- Phone Number + SMS OTP Authentication (PostgreSQL Single Source of Truth) ---

@app.post("/api/v1/auth/otp/request")
def request_otp(payload: OtpRequestPayload, request: Request, db: Session = Depends(get_db)):
    try:
        phone_e164, detected_country = normalize_phone_e164(
            payload.phone_number, payload.country_iso
        )
    except ValueError as exc:
        raise HTTPException(status_code=status.HTTP_422_UNPROCESSABLE_ENTITY, detail=str(exc)) from exc

    now = utcnow()
    one_hour_ago = now - timedelta(hours=1)
    client_ip = _client_ip(request)

    # 1. Enforce active resend cooldown on the most recent challenge for this phone
    latest = (
        db.query(OtpChallenge)
        .filter(OtpChallenge.phone_e164 == phone_e164)
        .order_by(desc(OtpChallenge.created_at))
        .first()
    )
    if latest is not None and _ensure_utc(latest.resend_available_at) > now:
        remaining = int((_ensure_utc(latest.resend_available_at) - now).total_seconds()) + 1
        raise HTTPException(
            status_code=status.HTTP_429_TOO_MANY_REQUESTS,
            detail=f"Please wait {remaining} seconds before requesting another OTP.",
        )

    # 2. Enforce per-phone hourly rate limit
    phone_requests_last_hour = (
        db.query(OtpChallenge)
        .filter(
            OtpChallenge.phone_e164 == phone_e164,
            OtpChallenge.created_at >= one_hour_ago,
        )
        .count()
    )
    if phone_requests_last_hour >= get_otp_max_requests_per_phone_hour():
        raise HTTPException(
            status_code=status.HTTP_429_TOO_MANY_REQUESTS,
            detail="Too many OTP requests for this phone number. Please try again in an hour.",
        )

    # 3. Enforce per-IP hourly rate limit (trusted-proxy validated IP)
    ip_requests_last_hour = (
        db.query(OtpChallenge)
        .filter(
            OtpChallenge.request_ip == client_ip,
            OtpChallenge.created_at >= one_hour_ago,
        )
        .count()
    )
    if ip_requests_last_hour >= get_otp_max_requests_per_ip_hour():
        raise HTTPException(
            status_code=status.HTTP_429_TOO_MANY_REQUESTS,
            detail="Too many verification requests from this network. Please try again later.",
        )

    # 4. Generate cryptographic 6-digit OTP and send via real SMS provider BEFORE storing
    otp_code = generate_secure_otp()
    expire_seconds = get_otp_expire_seconds()
    cooldown_seconds = get_otp_resend_cooldown_seconds()
    max_attempts = get_otp_max_attempts()

    try:
        receipt = send_otp_sms(
            phone_e164=phone_e164,
            otp_code=otp_code,
            expire_minutes=max(1, expire_seconds // 60),
        )
    except SmsConfigurationError as exc:
        raise HTTPException(status_code=status.HTTP_503_SERVICE_UNAVAILABLE, detail=str(exc)) from exc
    except SmsDeliveryError as exc:
        raise HTTPException(status_code=status.HTTP_502_BAD_GATEWAY, detail=str(exc)) from exc

    # 5. Invalidate any prior unconsumed OTP challenges for this phone number
    (
        db.query(OtpChallenge)
        .filter(
            OtpChallenge.phone_e164 == phone_e164,
            OtpChallenge.consumed_at.is_(None),
        )
        .update({OtpChallenge.consumed_at: now}, synchronize_session=False)
    )

    # 6. Hash OTP with unique random salt + server pepper; plaintext OTP is never stored
    otp_hash, salt_hex = hash_otp(otp_code, phone_e164)
    challenge = OtpChallenge(
        phone_e164=phone_e164,
        country_iso=detected_country,
        otp_hash=otp_hash,
        salt=salt_hex,
        expires_at=now + timedelta(seconds=expire_seconds),
        resend_available_at=now + timedelta(seconds=cooldown_seconds),
        attempt_count=0,
        max_attempts=max_attempts,
        request_ip=client_ip,
        provider_name=receipt.provider_name,
        provider_message_id=receipt.provider_message_id,
    )
    db.add(challenge)
    db.commit()
    db.refresh(challenge)

    return {
        "challenge_id": challenge.id,
        "phone_e164": phone_e164,
        "masked_phone": mask_phone_e164(phone_e164),
        "country_iso": detected_country,
        "expires_in_seconds": expire_seconds,
        "resend_after_seconds": cooldown_seconds,
    }


@app.post("/api/v1/auth/otp/verify")
def verify_otp_endpoint(payload: OtpVerifyPayload, db: Session = Depends(get_db)):
    try:
        phone_e164, detected_country = normalize_phone_e164(
            payload.phone_number, payload.country_iso
        )
    except ValueError as exc:
        raise HTTPException(status_code=status.HTTP_422_UNPROCESSABLE_ENTITY, detail=str(exc)) from exc

    # Row-level lock (SELECT ... FOR UPDATE) prevents concurrent verification replay of the same OTP
    challenge = (
        db.query(OtpChallenge)
        .filter(
            OtpChallenge.id == payload.challenge_id,
            OtpChallenge.phone_e164 == phone_e164,
        )
        .with_for_update()
        .first()
    )
    if challenge is None:
        raise HTTPException(
            status_code=status.HTTP_400_BAD_REQUEST,
            detail="Verification session not found. Please request a new OTP.",
        )

    now = utcnow()
    if challenge.consumed_at is not None:
        raise HTTPException(
            status_code=status.HTTP_400_BAD_REQUEST,
            detail="This OTP has already been used or superseded. Please request a new code.",
        )
    if challenge.locked_at is not None or challenge.attempt_count >= challenge.max_attempts:
        raise HTTPException(
            status_code=status.HTTP_429_TOO_MANY_REQUESTS,
            detail="Too many incorrect attempts. Please request a new OTP code.",
        )
    if _ensure_utc(challenge.expires_at) <= now:
        raise HTTPException(
            status_code=status.HTTP_400_BAD_REQUEST,
            detail="This OTP code has expired. Tap Resend OTP to receive a fresh code.",
        )

    is_valid = verify_otp(payload.otp_code, phone_e164, challenge.otp_hash, challenge.salt)
    if not is_valid:
        challenge.attempt_count += 1
        remaining = max(0, challenge.max_attempts - challenge.attempt_count)
        if remaining == 0:
            challenge.locked_at = now
        db.commit()
        if remaining == 0:
            raise HTTPException(
                status_code=status.HTTP_429_TOO_MANY_REQUESTS,
                detail="Maximum verification attempts reached. Please request a new OTP code.",
            )
        raise HTTPException(
            status_code=status.HTTP_400_BAD_REQUEST,
            detail=f"Incorrect 6-digit code. {remaining} attempt(s) remaining.",
        )

    # Mark challenge consumed atomically under row lock (single-use OTP)
    challenge.consumed_at = now

    # Upsert user in PostgreSQL by normalized unique E.164 phone number
    user = db.query(User).filter(User.phone_e164 == phone_e164).first()
    is_new_user = user is None
    clean_name = (payload.display_name or "").strip()
    clean_lang = payload.preferred_language or "en"

    if user is None:
        try:
            with db.begin_nested():
                user = User(
                    phone_e164=phone_e164,
                    country_iso=detected_country,
                    display_name=clean_name or "PaySaathi Member",
                    preferred_language=clean_lang,
                    is_phone_verified=True,
                    last_login_at=now,
                )
                db.add(user)
                db.flush()
        except IntegrityError:
            user = db.query(User).filter(User.phone_e164 == phone_e164).first()
            if user is None:
                raise
            is_new_user = False
            user.last_login_at = now
    else:
        user.country_iso = detected_country
        user.is_phone_verified = True
        user.last_login_at = now
        if clean_name:
            user.display_name = clean_name
        if payload.preferred_language:
            user.preferred_language = clean_lang

    access_token, expires_in_seconds = create_access_token(user.id, user.phone_e164)
    raw_refresh_token = generate_refresh_token()
    session = RefreshSession(
        user_id=user.id,
        token_hash=hash_refresh_token(raw_refresh_token),
        device_label=(payload.device_label or "Android Device")[:120],
        expires_at=now + timedelta(days=get_refresh_token_ttl_days()),
    )
    db.add(session)
    db.commit()
    db.refresh(user)

    return {
        "access_token": access_token,
        "refresh_token": raw_refresh_token,
        "token_type": "Bearer",
        "expires_in_seconds": expires_in_seconds,
        "is_new_user": is_new_user,
        "user": _user_to_dict(user),
    }


@app.post("/api/v1/auth/refresh")
def refresh_session(payload: RefreshTokenPayload, db: Session = Depends(get_db)):
    token_hash = hash_refresh_token(payload.refresh_token.strip())
    existing = (
        db.query(RefreshSession)
        .filter(RefreshSession.token_hash == token_hash)
        .with_for_update()
        .first()
    )
    now = utcnow()
    if existing is None:
        raise HTTPException(
            status_code=status.HTTP_401_UNAUTHORIZED,
            detail="Refresh session expired or revoked. Please sign in again.",
        )

    # Reuse detection: if an already-revoked refresh token is replayed, revoke all active sessions for that user
    if existing.revoked_at is not None:
        (
            db.query(RefreshSession)
            .filter(
                RefreshSession.user_id == existing.user_id,
                RefreshSession.revoked_at.is_(None),
            )
            .update({RefreshSession.revoked_at: now}, synchronize_session=False)
        )
        db.commit()
        raise HTTPException(
            status_code=status.HTTP_401_UNAUTHORIZED,
            detail="Refresh token reuse detected. All sessions were revoked for safety. Please sign in again.",
        )

    if _ensure_utc(existing.expires_at) <= now:
        raise HTTPException(
            status_code=status.HTTP_401_UNAUTHORIZED,
            detail="Refresh session expired. Please sign in again.",
        )

    user = db.query(User).filter(User.id == existing.user_id).first()
    if user is None:
        raise HTTPException(
            status_code=status.HTTP_401_UNAUTHORIZED,
            detail="Account no longer exists.",
        )

    # Rotate refresh token (revoke old, issue new)
    existing.revoked_at = now
    new_raw_refresh = generate_refresh_token()
    new_session = RefreshSession(
        user_id=user.id,
        token_hash=hash_refresh_token(new_raw_refresh),
        device_label=(payload.device_label or existing.device_label)[:120],
        expires_at=now + timedelta(days=get_refresh_token_ttl_days()),
    )
    db.add(new_session)
    user.last_login_at = now
    db.commit()

    access_token, expires_in_seconds = create_access_token(user.id, user.phone_e164)
    return {
        "access_token": access_token,
        "refresh_token": new_raw_refresh,
        "token_type": "Bearer",
        "expires_in_seconds": expires_in_seconds,
        "is_new_user": False,
        "user": _user_to_dict(user),
    }


@app.post("/api/v1/auth/logout")
def logout_session(payload: LogoutPayload, db: Session = Depends(get_db)):
    token_hash = hash_refresh_token(payload.refresh_token.strip())
    existing = (
        db.query(RefreshSession)
        .filter(RefreshSession.token_hash == token_hash)
        .with_for_update()
        .first()
    )
    if existing is not None and existing.revoked_at is None:
        existing.revoked_at = utcnow()
        db.commit()
    return {"status": "logged_out"}


@app.get("/api/v1/auth/me")
def get_me(current_user: User = Depends(get_current_user)):
    return _user_to_dict(current_user)


@app.patch("/api/v1/users/me")
def update_me(
    payload: UserProfileUpdatePayload,
    current_user: User = Depends(get_current_user),
    db: Session = Depends(get_db),
):
    if payload.display_name is not None:
        current_user.display_name = payload.display_name.strip()
    if payload.preferred_language is not None:
        current_user.preferred_language = payload.preferred_language
    db.commit()
    db.refresh(current_user)
    return _user_to_dict(current_user)


# --- Pay Guard Risk Evaluation & Checks ---

@app.post("/api/v1/risk/evaluate")
def evaluate_payment_risk(
    payload: RiskEvaluateRequest,
    current_user: User = Depends(get_current_user),
    db: Session = Depends(get_db),
):
    key = normalize_identifier_key(payload.upi_id)
    reputation = db.query(ScamReputation).filter(ScamReputation.identifier_key == key).first()
    community_reports = reputation.report_count if reputation else 0

    result = fraud_ensemble.predict(
        upi_id=payload.upi_id,
        payee_name=payload.payee_name,
        amount_inr=payload.amount_inr,
        pressure_flags=payload.pressure_flags,
        community_reports=community_reports,
    )
    return result


@app.get("/api/v1/risk/checks")
def list_payment_checks(
    current_user: User = Depends(get_current_user),
    db: Session = Depends(get_db),
):
    rows = (
        db.query(PaymentCheck)
        .filter(PaymentCheck.user_id == current_user.id)
        .order_by(desc(PaymentCheck.created_at))
        .limit(50)
        .all()
    )
    return [
        {
            "id": row.id,
            "user_id": row.user_id,
            "upi_id": row.upi_id,
            "payee_name": row.payee_name,
            "amount_inr": row.amount_inr,
            "input_mode": row.input_mode,
            "pressure_flags": json.loads(row.pressure_flags_json or "[]"),
            "risk_level": row.risk_level,
            "risk_score": row.risk_score,
            "reasons": json.loads(row.reasons_json or "[]"),
            "created_at": row.created_at.isoformat() if row.created_at else None,
        }
        for row in rows
    ]


@app.post("/api/v1/risk/checks")
def save_payment_check(
    payload: PaymentCheckSaveRequest,
    current_user: User = Depends(get_current_user),
    db: Session = Depends(get_db),
):
    record = PaymentCheck(
        user_id=current_user.id,
        upi_id=payload.upi_id.strip().lower(),
        payee_name=payload.payee_name.strip(),
        amount_inr=payload.amount_inr,
        input_mode=payload.input_mode,
        pressure_flags_json=json.dumps(payload.pressure_flags[:10]),
        risk_level=payload.risk_level,
        risk_score=payload.risk_score,
        reasons_json=json.dumps(payload.reasons[:10]),
    )
    db.add(record)
    db.commit()
    db.refresh(record)
    return {"id": record.id}


# --- Message Analyses History ---

@app.get("/api/v1/messages")
def list_message_analyses(
    current_user: User = Depends(get_current_user),
    db: Session = Depends(get_db),
):
    rows = (
        db.query(MessageAnalysis)
        .filter(MessageAnalysis.user_id == current_user.id)
        .order_by(desc(MessageAnalysis.created_at))
        .limit(50)
        .all()
    )
    return [
        {
            "id": row.id,
            "user_id": row.user_id,
            "masked_excerpt": row.masked_excerpt,
            "source_type": row.source_type,
            "risk_level": row.risk_level,
            "fraud_pattern": row.fraud_pattern,
            "summary": row.summary,
            "red_flags": json.loads(row.red_flags_json or "[]"),
            "recommended_action": row.recommended_action,
            "masked_count": row.masked_count,
            "created_at": row.created_at.isoformat() if row.created_at else None,
        }
        for row in rows
    ]


@app.post("/api/v1/messages")
def save_message_analysis(
    payload: MessageAnalysisCreateRequest,
    current_user: User = Depends(get_current_user),
    db: Session = Depends(get_db),
):
    record = MessageAnalysis(
        user_id=current_user.id,
        masked_excerpt=mask_sensitive_text(payload.masked_excerpt),
        source_type=payload.source_type,
        risk_level=payload.risk_level,
        fraud_pattern=payload.fraud_pattern,
        summary=payload.summary.strip(),
        red_flags_json=json.dumps(payload.red_flags[:8]),
        recommended_action=payload.recommended_action.strip(),
        masked_count=payload.masked_count,
    )
    db.add(record)
    db.commit()
    db.refresh(record)
    return {"id": record.id}


# --- Scam Gym Isolated Synthetic Practice Progress ---

@app.get("/api/v1/scam-gym/progress")
def list_scam_gym_progress(
    current_user: User = Depends(get_current_user),
    db: Session = Depends(get_db),
):
    rows = (
        db.query(ScamGymProgress)
        .filter(ScamGymProgress.user_id == current_user.id)
        .order_by(desc(ScamGymProgress.completed_at))
        .all()
    )
    return [
        {
            "id": row.id,
            "user_id": row.user_id,
            "scenario_id": row.scenario_id,
            "selected_choice": row.selected_choice,
            "correct": row.correct,
            "completed_at": row.completed_at.isoformat() if row.completed_at else None,
        }
        for row in rows
    ]


@app.post("/api/v1/scam-gym/progress")
def save_scam_gym_progress(
    payload: ScamGymProgressCreateRequest,
    current_user: User = Depends(get_current_user),
    db: Session = Depends(get_db),
):
    existing = (
        db.query(ScamGymProgress)
        .filter(
            ScamGymProgress.user_id == current_user.id,
            ScamGymProgress.scenario_id == payload.scenario_id,
        )
        .first()
    )
    if existing is not None:
        existing.selected_choice = payload.selected_choice
        existing.correct = payload.correct
        existing.completed_at = utcnow()
        db.commit()
        return {"id": existing.id}

    record = ScamGymProgress(
        user_id=current_user.id,
        scenario_id=payload.scenario_id,
        selected_choice=payload.selected_choice,
        correct=payload.correct,
        is_synthetic_practice=True,
    )
    db.add(record)
    db.commit()
    db.refresh(record)
    return {"id": record.id}


# --- Scam Reputation Database ---

@app.get("/api/v1/reputation")
def list_reputation(
    current_user: User = Depends(get_current_user),
    db: Session = Depends(get_db),
):
    rows = (
        db.query(ScamReputation)
        .order_by(desc(ScamReputation.report_count), desc(ScamReputation.updated_at))
        .limit(50)
        .all()
    )
    return [
        {
            "identifier_key": row.identifier_key,
            "identifier_display": row.identifier_display,
            "identifier_type": row.identifier_type,
            "primary_category": row.primary_category,
            "report_count": row.report_count,
            "found": True,
        }
        for row in rows
    ]


@app.get("/api/v1/reputation/{identifier_key}")
def get_reputation(
    identifier_key: str,
    current_user: User = Depends(get_current_user),
    db: Session = Depends(get_db),
):
    lookup_key = (
        identifier_key
        if identifier_key.startswith("id_") and len(identifier_key) == 35
        else normalize_identifier_key(identifier_key)
    )
    record = db.query(ScamReputation).filter(ScamReputation.identifier_key == lookup_key).first()
    if not record:
        return {
            "identifier_key": lookup_key,
            "identifier_display": "",
            "identifier_type": "UPI",
            "primary_category": "UNREPORTED",
            "report_count": 0,
            "found": False,
        }
    return {
        "identifier_key": record.identifier_key,
        "identifier_display": record.identifier_display,
        "identifier_type": record.identifier_type,
        "primary_category": record.primary_category,
        "report_count": record.report_count,
        "found": True,
    }


# --- After Kit Incident Reports ---

@app.get("/api/v1/incidents")
def list_incidents(
    current_user: User = Depends(get_current_user),
    db: Session = Depends(get_db),
):
    rows = (
        db.query(IncidentReport)
        .filter(IncidentReport.user_id == current_user.id)
        .order_by(desc(IncidentReport.created_at))
        .limit(50)
        .all()
    )
    return [
        {
            "id": row.id,
            "user_id": row.user_id,
            "suspect_identifier": row.suspect_identifier,
            "identifier_type": row.identifier_type,
            "scam_category": row.scam_category,
            "masked_description": row.masked_description,
            "amount_lost_inr": row.amount_lost_inr,
            "status": row.status,
            "shared_to_reputation": row.shared_to_reputation,
            "created_at": row.created_at.isoformat() if row.created_at else None,
        }
        for row in rows
    ]


@app.post("/api/v1/incidents")
def submit_incident(
    payload: IncidentCreateRequest,
    current_user: User = Depends(get_current_user),
    db: Session = Depends(get_db),
):
    clean_description = mask_sensitive_text(payload.masked_description)
    key = normalize_identifier_key(payload.suspect_identifier)

    reputation_key = None
    if payload.share_to_reputation:
        existing = db.query(ScamReputation).filter(ScamReputation.identifier_key == key).first()
        if existing:
            existing.report_count += 1
            existing.primary_category = payload.scam_category
        else:
            db.add(
                ScamReputation(
                    identifier_key=key,
                    identifier_display=payload.suspect_identifier.strip().lower(),
                    identifier_type=payload.identifier_type,
                    primary_category=payload.scam_category,
                    report_count=1,
                )
            )
        reputation_key = key

    report = IncidentReport(
        user_id=current_user.id,
        reputation_key=reputation_key,
        suspect_identifier=payload.suspect_identifier.strip(),
        identifier_type=payload.identifier_type,
        scam_category=payload.scam_category,
        masked_description=clean_description,
        amount_lost_inr=payload.amount_lost_inr,
        shared_to_reputation=payload.share_to_reputation,
    )
    db.add(report)
    db.commit()
    db.refresh(report)
    return {"id": report.id, "status": report.status}


@app.patch("/api/v1/incidents/{incident_id}/resolve")
def resolve_incident(
    incident_id: str,
    current_user: User = Depends(get_current_user),
    db: Session = Depends(get_db),
):
    report = (
        db.query(IncidentReport)
        .filter(
            IncidentReport.id == incident_id,
            IncidentReport.user_id == current_user.id,
        )
        .first()
    )
    if report is None:
        raise HTTPException(status_code=status.HTTP_404_NOT_FOUND, detail="Incident report not found.")
    report.status = "RESOLVED"
    db.commit()
    return {"id": report.id, "status": report.status}


# --- Real Fraud Pattern Analytics (Strictly Excludes Scam Gym Synthetic Data) ---

@app.get("/api/v1/patterns")
def get_fraud_patterns(
    current_user: User = Depends(get_current_user),
    db: Session = Depends(get_db),
):
    counts: dict[str, int] = {}
    for row in db.query(MessageAnalysis).filter(MessageAnalysis.user_id == current_user.id).all():
        if row.fraud_pattern and row.fraud_pattern != "NONE":
            counts[row.fraud_pattern] = counts.get(row.fraud_pattern, 0) + 1
    for row in db.query(IncidentReport).filter(IncidentReport.user_id == current_user.id).all():
        if row.scam_category:
            counts[row.scam_category] = counts.get(row.scam_category, 0) + 1
    for row in db.query(ScamReputation).all():
        if row.primary_category:
            counts[row.primary_category] = counts.get(row.primary_category, 0) + max(1, row.report_count)

    ordered = sorted(counts.items(), key=lambda kv: kv[1], reverse=True)
    return [{"category_code": code, "count": count} for code, count in ordered]
