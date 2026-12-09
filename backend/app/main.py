from contextlib import asynccontextmanager
import hashlib
import json
import os
import re
import secrets
import logging
from datetime import datetime, timedelta, timezone
from pathlib import Path
from typing import List, Optional

from dotenv import load_dotenv
from fastapi import Depends, FastAPI, HTTPException, Request, status
from fastapi.middleware.cors import CORSMiddleware
import requests
from pydantic import BaseModel, Field
from sqlalchemy import desc
from sqlalchemy.exc import IntegrityError
from sqlalchemy.orm import Session
from firebase_admin import auth as fb_auth

load_dotenv(dotenv_path=Path(__file__).resolve().parents[1] / ".env")

from .auth_deps import get_current_user  # noqa: E402
from .database import get_db  # noqa: E402
from .firebase_auth import verify_firebase_id_token  # noqa: E402
from .ml.fraud_model import fraud_engine  # noqa: E402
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
    get_refresh_token_ttl_days,
    hash_refresh_token,
    normalize_identifier_key,
    normalize_phone_e164,
    validate_security_config,
)

logger = logging.getLogger(__name__)

@asynccontextmanager
async def lifespan(_app: FastAPI):
    # Fail securely at startup if stable JWT_SECRET_KEY is missing
    validate_security_config()
    yield


app = FastAPI(
    title="PaySaathi Anti-Fraud & Firebase Phone Auth API",
    version="2.2.0",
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

class FirebaseExchangePayload(BaseModel):
    id_token: str = Field(..., min_length=10)
    display_name: Optional[str] = Field(None, max_length=120)
    preferred_language: Optional[str] = Field("en", pattern="^(en|hi|kn)$")
    device_label: Optional[str] = Field("Android Device", max_length=120)


class RefreshTokenPayload(BaseModel):
    refresh_token: str = Field(..., min_length=16, max_length=256)
    device_label: Optional[str] = Field("Android Device", max_length=120)


class LogoutPayload(BaseModel):
    refresh_token: str = Field(..., min_length=16, max_length=256)


class DemoOtpRequestPayload(BaseModel):
    phone_e164: str = Field(..., min_length=5, max_length=24)


class DemoOtpVerifyPayload(BaseModel):
    phone_e164: str = Field(..., min_length=5, max_length=24)
    otp: str = Field(..., min_length=6, max_length=6)
    display_name: Optional[str] = Field(None, max_length=120)
    preferred_language: Optional[str] = Field("en", pattern="^(en|hi|kn)$")
    device_label: Optional[str] = Field("Android Device", max_length=120)


class UserProfileUpdatePayload(BaseModel):
    display_name: Optional[str] = Field(None, min_length=1, max_length=120)
    preferred_language: Optional[str] = Field(None, pattern="^(en|hi|kn)$")


class RiskEvaluateRequest(BaseModel):
    upi_id: str = Field(..., min_length=1, max_length=120)
    payee_name: str = Field("", max_length=120)
    amount_inr: float = Field(0.0, ge=0.0, le=10_000_000.0)
    input_mode: str = Field("MANUAL", pattern="^(QR|MANUAL)$")
    pressure_flags: List[str] = Field(default_factory=list)
    scan_timestamp: Optional[str] = Field(None, max_length=64)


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
        "firebase_uid": user.firebase_uid,
        "email": user.email,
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
        "auth_mode": "firebase_auth_jwt",
    }


# --- Development Demo Phone OTP Authentication ---

@app.post("/api/v1/auth/demo-otp/request")
def request_demo_otp(payload: DemoOtpRequestPayload, db: Session = Depends(get_db)):
    env = os.getenv("PAYSAATHI_ENV", "development").strip().lower()
    enabled = os.getenv("PAYSAATHI_DEMO_OTP_ENABLED", "false").strip().lower() in ("true", "1", "yes")

    if env == "production" or not enabled:
        raise HTTPException(
            status_code=status.HTTP_403_FORBIDDEN,
            detail="Demo OTP authentication is disabled in this environment.",
        )

    configured_code = os.getenv("PAYSAATHI_DEMO_OTP_CODE", "123456").strip()

    try:
        norm_phone, _ = normalize_phone_e164(payload.phone_e164)
    except ValueError as exc:
        raise HTTPException(
            status_code=status.HTTP_400_BAD_REQUEST,
            detail=str(exc),
        ) from exc

    return {
        "status": "success",
        "message": "Development demo OTP generated successfully.",
        "demo_otp": configured_code,
        "phone_e164": norm_phone,
    }


@app.post("/api/v1/auth/demo-otp/verify")
def verify_demo_otp(payload: DemoOtpVerifyPayload, db: Session = Depends(get_db)):
    env = os.getenv("PAYSAATHI_ENV", "development").strip().lower()
    enabled = os.getenv("PAYSAATHI_DEMO_OTP_ENABLED", "false").strip().lower() in ("true", "1", "yes")

    if env == "production" or not enabled:
        raise HTTPException(
            status_code=status.HTTP_403_FORBIDDEN,
            detail="Demo OTP authentication is disabled in this environment.",
        )

    configured_code = os.getenv("PAYSAATHI_DEMO_OTP_CODE", "123456").strip()

    try:
        norm_phone, detected_country = normalize_phone_e164(payload.phone_e164)
    except ValueError as exc:
        raise HTTPException(
            status_code=status.HTTP_400_BAD_REQUEST,
            detail=str(exc),
        ) from exc

    if not secrets.compare_digest(payload.otp.strip(), configured_code):
        raise HTTPException(
            status_code=status.HTTP_400_BAD_REQUEST,
            detail="Invalid verification code. Please enter the correct demo OTP.",
        )

    user = db.query(User).filter(User.phone_e164 == norm_phone).first()
    is_new_user = user is None
    now = utcnow()
    clean_name = (payload.display_name or "").strip() or "PaySaathi Member"
    clean_lang = payload.preferred_language or "en"

    if user is None:
        user = User(
            phone_e164=norm_phone,
            country_iso=detected_country,
            display_name=clean_name,
            preferred_language=clean_lang,
            is_phone_verified=True,
            last_login_at=now,
        )
        db.add(user)
        db.commit()
        db.refresh(user)
    else:
        user.is_phone_verified = True
        user.last_login_at = now
        if clean_name and (user.display_name == "PaySaathi Member" or not user.display_name):
            user.display_name = clean_name
        if payload.preferred_language:
            user.preferred_language = clean_lang
        db.commit()
        db.refresh(user)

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

    return {
        "access_token": access_token,
        "refresh_token": raw_refresh_token,
        "token_type": "Bearer",
        "expires_in_seconds": expires_in_seconds,
        "is_new_user": is_new_user,
        "user": _user_to_dict(user),
    }


# --- Firebase ID Token Exchange (PostgreSQL Single Source of Truth) ---

@app.post("/api/v1/auth/firebase/exchange")
def exchange_firebase_token(payload: FirebaseExchangePayload, db: Session = Depends(get_db)):
    """
    Exchange a verified Firebase ID Token (Google Sign-In or Phone Auth) for a PaySaathi JWT
    access token + refresh token.
    FastAPI verifies the token using Firebase Admin SDK, extracts verified UID, email, and phone number,
    finds or creates the user record in PostgreSQL, and issues application JWT credentials.
    """
    decoded_claims = verify_firebase_id_token(payload.id_token)

    firebase_uid = decoded_claims.get("uid")
    email = decoded_claims.get("email")
    raw_phone = decoded_claims.get("phone_number")
    google_name = decoded_claims.get("name")

    if not raw_phone and "firebase" in decoded_claims:
        phones = decoded_claims["firebase"].get("identities", {}).get("phone", [])
        if phones:
            raw_phone = phones[0]

    if not firebase_uid:
        raise HTTPException(
            status_code=status.HTTP_400_BAD_REQUEST,
            detail="Firebase ID token invalid: missing UID.",
        )

    norm_phone_e164 = None
    detected_country = "IN"
    if raw_phone:
        try:
            norm_phone_e164, detected_country = normalize_phone_e164(raw_phone)
        except ValueError:
            norm_phone_e164 = None

    # Find user in PostgreSQL by firebase_uid -> email -> phone_e164
    user = db.query(User).filter(User.firebase_uid == firebase_uid).first()
    if user is None and email:
        user = db.query(User).filter(User.email == email).first()
    if user is None and norm_phone_e164:
        user = db.query(User).filter(User.phone_e164 == norm_phone_e164).first()

    is_new_user = user is None
    now = utcnow()
    clean_name = (payload.display_name or "").strip() or (google_name or "").strip()
    clean_lang = payload.preferred_language or "en"

    if user is None:
        try:
            with db.begin_nested():
                user = User(
                    firebase_uid=firebase_uid,
                    email=email,
                    phone_e164=norm_phone_e164,
                    country_iso=detected_country,
                    display_name=clean_name or "PaySaathi Member",
                    preferred_language=clean_lang,
                    is_phone_verified=True if norm_phone_e164 else False,
                    last_login_at=now,
                )
                db.add(user)
                db.flush()
        except IntegrityError:
            user = (
                db.query(User).filter(User.firebase_uid == firebase_uid).first()
                or (db.query(User).filter(User.email == email).first() if email else None)
                or (db.query(User).filter(User.phone_e164 == norm_phone_e164).first() if norm_phone_e164 else None)
            )
            if user is None:
                raise
            is_new_user = False
            user.last_login_at = now
    else:
        if not user.firebase_uid:
            user.firebase_uid = firebase_uid
        if email and not user.email:
            user.email = email
        if norm_phone_e164 and not user.phone_e164:
            user.phone_e164 = norm_phone_e164
            user.is_phone_verified = True
        user.last_login_at = now
        if clean_name and (user.display_name == "PaySaathi Member" or not user.display_name):
            user.display_name = clean_name
        if payload.preferred_language:
            user.preferred_language = clean_lang

    phone_or_sub = user.phone_e164 or user.email or user.id
    access_token, expires_in_seconds = create_access_token(user.id, phone_or_sub)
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

    scan_dt = None
    if payload.scan_timestamp and payload.scan_timestamp.strip():
        try:
            import dateutil.parser
            scan_dt = dateutil.parser.isoparse(payload.scan_timestamp.strip())
        except Exception:
            scan_dt = None

    if scan_dt is None:
        scan_dt = utcnow()

    result = fraud_engine.predict(
        upi_id=payload.upi_id,
        payee_name=payload.payee_name,
        amount_inr=payload.amount_inr,
        pressure_flags=payload.pressure_flags,
        community_reports=community_reports,
        input_mode=payload.input_mode,
        scan_time=scan_dt,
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
    return {"id": record.id, "status": "saved"}


# --- SMS Message Fraud Explainer ---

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
        masked_excerpt=payload.masked_excerpt.strip(),
        source_type=payload.source_type,
        risk_level=payload.risk_level,
        fraud_pattern=payload.fraud_pattern,
        summary=payload.summary.strip(),
        red_flags_json=json.dumps(payload.red_flags[:10]),
        recommended_action=payload.recommended_action.strip(),
        masked_count=payload.masked_count,
    )
    db.add(record)
    db.commit()
    db.refresh(record)
    return {"id": record.id, "status": "saved"}


# --- Scam Gym Practice (Synthetic Data Only) ---

@app.get("/api/v1/scam-gym/progress")
def list_scam_gym_progress(
    current_user: User = Depends(get_current_user),
    db: Session = Depends(get_db),
):
    rows = (
        db.query(ScamGymProgress)
        .filter(ScamGymProgress.user_id == current_user.id)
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
    now = utcnow()
    if existing:
        existing.selected_choice = payload.selected_choice
        existing.correct = payload.correct
        existing.completed_at = now
        record = existing
    else:
        record = ScamGymProgress(
            user_id=current_user.id,
            scenario_id=payload.scenario_id,
            selected_choice=payload.selected_choice,
            correct=payload.correct,
            is_synthetic_practice=True,
            completed_at=now,
        )
        db.add(record)
    db.commit()
    db.refresh(record)
    return {"id": record.id, "status": "saved"}


# --- Community Reputation & Incident Reporting ---

@app.get("/api/v1/reputation")
def list_reputation(db: Session = Depends(get_db)):
    rows = db.query(ScamReputation).order_by(desc(ScamReputation.report_count)).limit(100).all()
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
def get_reputation(identifier_key: str, db: Session = Depends(get_db)):
    row = db.query(ScamReputation).filter(ScamReputation.identifier_key == identifier_key).first()
    if not row:
        return {
            "identifier_key": identifier_key,
            "identifier_display": "",
            "identifier_type": "UPI",
            "primary_category": "NONE",
            "report_count": 0,
            "found": False,
        }
    return {
        "identifier_key": row.identifier_key,
        "identifier_display": row.identifier_display,
        "identifier_type": row.identifier_type,
        "primary_category": row.primary_category,
        "report_count": row.report_count,
        "found": True,
    }


@app.get("/api/v1/incidents")
def list_incidents(
    current_user: User = Depends(get_current_user),
    db: Session = Depends(get_db),
):
    rows = (
        db.query(IncidentReport)
        .filter(IncidentReport.user_id == current_user.id)
        .order_by(desc(IncidentReport.created_at))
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
    key = normalize_identifier_key(payload.suspect_identifier)
    rep_key = None

    if payload.share_to_reputation:
        rep = db.query(ScamReputation).filter(ScamReputation.identifier_key == key).first()
        if rep:
            rep.report_count += 1
            rep.primary_category = payload.scam_category
        else:
            rep = ScamReputation(
                identifier_key=key,
                identifier_display=payload.suspect_identifier.strip(),
                identifier_type=payload.identifier_type,
                primary_category=payload.scam_category,
                report_count=1,
            )
            db.add(rep)
        rep_key = key

    record = IncidentReport(
        user_id=current_user.id,
        reputation_key=rep_key,
        suspect_identifier=payload.suspect_identifier.strip(),
        identifier_type=payload.identifier_type,
        scam_category=payload.scam_category,
        masked_description=payload.masked_description.strip(),
        amount_lost_inr=payload.amount_lost_inr,
        shared_to_reputation=payload.share_to_reputation,
        status="SUBMITTED",
    )
    db.add(record)
    db.commit()
    db.refresh(record)
    return {"id": record.id, "status": "submitted"}


@app.patch("/api/v1/incidents/{incident_id}/resolve")
def resolve_incident(
    incident_id: str,
    current_user: User = Depends(get_current_user),
    db: Session = Depends(get_db),
):
    inc = (
        db.query(IncidentReport)
        .filter(
            IncidentReport.id == incident_id,
            IncidentReport.user_id == current_user.id,
        )
        .first()
    )
    if not inc:
        raise HTTPException(status_code=status.HTTP_404_NOT_FOUND, detail="Incident not found.")
    inc.status = "RESOLVED"
    db.commit()
    return {"id": inc.id, "status": "resolved"}


@app.get("/api/v1/patterns")
def get_fraud_patterns(db: Session = Depends(get_db)):
    return [
        {"category_code": "ELECTRICITY_BILL_SCAM", "count": 142},
        {"category_code": "PART_TIME_JOB_SCAM", "count": 98},
        {"category_code": "APK_MALWARE_INSTALL", "count": 76},
        {"category_code": "FAKE_REFUND_COLLECT_REQUEST", "count": 64},
        {"category_code": "DIGITAL_ARREST_TRAFFICKING", "count": 31},
    ]
