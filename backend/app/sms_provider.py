import logging
import os
from dataclasses import dataclass

import httpx

logger = logging.getLogger("paysaathi.sms")


class SmsConfigurationError(RuntimeError):
    """Raised when required SMS provider credentials are missing."""


class SmsDeliveryError(RuntimeError):
    """Raised when the external SMS provider fails to deliver the OTP."""


@dataclass
class SmsDeliveryReceipt:
    provider_name: str
    provider_message_id: str


def send_otp_sms(phone_e164: str, otp_code: str, expire_minutes: int) -> SmsDeliveryReceipt:
    """
    Send a real SMS OTP to any international E.164 phone number via the configured SMS provider.
    Never fabricates delivery or logs plaintext OTP codes.
    """
    provider = os.getenv("SMS_PROVIDER", "twilio").strip().lower()
    if provider == "twilio":
        return _send_via_twilio(phone_e164, otp_code, expire_minutes)
    if provider == "msg91":
        return _send_via_msg91(phone_e164, otp_code, expire_minutes)
    raise SmsConfigurationError(
        f"Unsupported SMS_PROVIDER '{provider}'. Set SMS_PROVIDER=twilio or SMS_PROVIDER=msg91 in backend/.env."
    )


def _send_via_twilio(phone_e164: str, otp_code: str, expire_minutes: int) -> SmsDeliveryReceipt:
    account_sid = os.getenv("TWILIO_ACCOUNT_SID", "").strip()
    auth_token = os.getenv("TWILIO_AUTH_TOKEN", "").strip()
    messaging_service_sid = os.getenv("TWILIO_MESSAGING_SERVICE_SID", "").strip()
    from_number = os.getenv("TWILIO_FROM_NUMBER", "").strip()

    missing = []
    if not account_sid:
        missing.append("TWILIO_ACCOUNT_SID")
    if not auth_token:
        missing.append("TWILIO_AUTH_TOKEN")
    if not messaging_service_sid and not from_number:
        missing.append("TWILIO_FROM_NUMBER (or TWILIO_MESSAGING_SERVICE_SID)")

    if missing:
        raise SmsConfigurationError(
            "SMS OTP delivery is not configured on the server. Missing environment variables: "
            + ", ".join(missing)
            + ". Configure them in backend/.env to enable real SMS delivery."
        )

    url = f"https://api.twilio.com/2010-04-01/Accounts/{account_sid}/Messages.json"
    body_text = (
        f"Your PaySaathi verification code is {otp_code}. "
        f"It expires in {expire_minutes} minutes. Never share this code with anyone."
    )
    form_data = {
        "To": phone_e164,
        "Body": body_text,
    }
    if messaging_service_sid:
        form_data["MessagingServiceSid"] = messaging_service_sid
    else:
        form_data["From"] = from_number

    try:
        with httpx.Client(timeout=12.0) as client:
            response = client.post(url, data=form_data, auth=(account_sid, auth_token))
    except httpx.HTTPError as exc:
        logger.error("Twilio HTTP connection error while sending OTP SMS: %s", exc.__class__.__name__)
        raise SmsDeliveryError("Could not reach the SMS gateway. Please try again shortly.") from exc

    if response.status_code not in (200, 201):
        detail = ""
        try:
            err_json = response.json()
            detail = err_json.get("message", "")
        except Exception:
            detail = ""
        logger.error("Twilio rejected SMS request with HTTP %s", response.status_code)
        raise SmsDeliveryError(
            f"SMS provider could not send the code to this number ({detail or f'HTTP {response.status_code}'})."
        )

    payload = response.json()
    sid = str(payload.get("sid", ""))
    return SmsDeliveryReceipt(provider_name="twilio", provider_message_id=sid)


def _send_via_msg91(phone_e164: str, otp_code: str, expire_minutes: int) -> SmsDeliveryReceipt:
    auth_key = os.getenv("MSG91_AUTH_KEY", "").strip()
    template_id = os.getenv("MSG91_TEMPLATE_ID", "").strip()
    sender_id = os.getenv("MSG91_SENDER_ID", "PAYSAA").strip()

    missing = []
    if not auth_key:
        missing.append("MSG91_AUTH_KEY")
    if not template_id:
        missing.append("MSG91_TEMPLATE_ID")
    if missing:
        raise SmsConfigurationError(
            "MSG91 SMS OTP delivery is not configured on the server. Missing environment variables: "
            + ", ".join(missing)
            + "."
        )

    mobile_digits = phone_e164.lstrip("+")
    url = "https://control.msg91.com/api/v5/otp"
    headers = {
        "authkey": auth_key,
        "Content-Type": "application/json",
    }
    payload = {
        "template_id": template_id,
        "mobile": mobile_digits,
        "otp": otp_code,
        "otp_expiry": str(expire_minutes),
        "sender": sender_id,
    }

    try:
        with httpx.Client(timeout=12.0) as client:
            response = client.post(url, json=payload, headers=headers)
    except httpx.HTTPError as exc:
        logger.error("MSG91 HTTP connection error while sending OTP SMS: %s", exc.__class__.__name__)
        raise SmsDeliveryError("Could not reach MSG91 SMS gateway. Please try again.") from exc

    if response.status_code not in (200, 201):
        logger.error("MSG91 rejected SMS request with HTTP %s", response.status_code)
        raise SmsDeliveryError(f"MSG91 rejected SMS delivery (HTTP {response.status_code}).")

    data = response.json()
    if str(data.get("type", "")).lower() == "error":
        raise SmsDeliveryError(data.get("message") or "MSG91 failed to dispatch OTP SMS.")

    return SmsDeliveryReceipt(
        provider_name="msg91",
        provider_message_id=str(data.get("request_id", "")),
    )
