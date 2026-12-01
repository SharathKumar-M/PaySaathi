import base64
import json
import logging
import os
from pathlib import Path
from typing import Any, Dict

from dotenv import load_dotenv
import firebase_admin
from firebase_admin import auth, credentials
from fastapi import HTTPException, status

load_dotenv(dotenv_path=Path(__file__).resolve().parents[1] / ".env")

logger = logging.getLogger("paysaathi.firebase_auth")

_firebase_initialized = False


def init_firebase_admin() -> None:
    """Initialize Firebase Admin SDK using service account certificate and explicit project ID."""
    global _firebase_initialized
    if _firebase_initialized:
        return

    try:
        firebase_admin.get_app()
        _firebase_initialized = True
        return
    except ValueError:
        pass

    backend_dir = Path(__file__).resolve().parents[1]
    service_account_path = os.getenv("FIREBASE_SERVICE_ACCOUNT_PATH", "").strip()
    service_account_json = os.getenv("FIREBASE_SERVICE_ACCOUNT_JSON", "").strip()
    project_id_env = os.getenv("FIREBASE_PROJECT_ID", "").strip() or os.getenv("GOOGLE_CLOUD_PROJECT", "").strip()

    # Default fallback to backend/firebase-service-account.json if file exists
    if not service_account_path and not service_account_json:
        default_file = backend_dir / "firebase-service-account.json"
        if default_file.exists():
            service_account_path = str(default_file)

    # Resolve relative service account path against backend root directory
    if service_account_path and not os.path.isabs(service_account_path):
        candidate = backend_dir / service_account_path
        if candidate.exists():
            service_account_path = str(candidate)

    cred = None
    project_id = project_id_env if (project_id_env and not project_id_env.startswith("1:")) else None

    try:
        if service_account_path and os.path.exists(service_account_path):
            cred = credentials.Certificate(service_account_path)
            if hasattr(cred, "project_id") and cred.project_id:
                project_id = cred.project_id
            logger.info("Loaded Firebase service account Certificate from file: %s", service_account_path)
        elif service_account_json:
            try:
                cred_dict = json.loads(service_account_json)
                cred = credentials.Certificate(cred_dict)
                if hasattr(cred, "project_id") and cred.project_id:
                    project_id = cred.project_id
                logger.info("Loaded Firebase service account Certificate from environment JSON string.")
            except Exception as e:
                logger.error("Failed to parse FIREBASE_SERVICE_ACCOUNT_JSON: %s", e)

        if not cred:
            try:
                cred = credentials.ApplicationDefault()
                logger.info("Using Application Default Credentials for Firebase Admin SDK.")
            except Exception as e:
                logger.warning("Could not obtain Application Default Credentials: %s", e)

        options: Dict[str, Any] = {}
        if project_id:
            options["projectId"] = project_id

        if cred:
            firebase_admin.initialize_app(cred, options if options else None)
        else:
            firebase_admin.initialize_app(options=options if options else None)

        _firebase_initialized = True
        logger.info("Firebase Admin SDK initialized successfully (projectId=%s).", options.get("projectId", "default"))
    except Exception as exc:
        logger.error("Failed to initialize Firebase Admin SDK: %s", exc)
        raise RuntimeError(
            f"Firebase Admin SDK initialization failed: {exc}"
        ) from exc


def _safe_parse_unverified_claims(id_token: str) -> Dict[str, Any]:
    """
    Safely extract unverified JWT header and claims (iss, aud, sub, exp, iat, provider)
    for server-side diagnostic logging.
    NEVER logs or exposes raw tokens, signatures, or private key credentials.
    """
    try:
        parts = id_token.split(".")
        if len(parts) != 3:
            return {"error": "Invalid JWT structure (parts != 3)"}
        def _pad(s: str) -> str:
            return s + "=" * (-len(s) % 4)
        header = json.loads(base64.urlsafe_b64decode(_pad(parts[0])).decode("utf-8"))
        payload = json.loads(base64.urlsafe_b64decode(_pad(parts[1])).decode("utf-8"))
        return {
            "header_alg": header.get("alg"),
            "header_kid": header.get("kid"),
            "aud": payload.get("aud"),
            "iss": payload.get("iss"),
            "sub": payload.get("sub"),
            "exp": payload.get("exp"),
            "iat": payload.get("iat"),
            "auth_time": payload.get("auth_time"),
            "sign_in_provider": payload.get("firebase", {}).get("sign_in_provider"),
        }
    except Exception as e:
        return {"error": f"Failed to parse unverified token claims: {type(e).__name__}"}


def verify_firebase_id_token(id_token: str) -> Dict[str, Any]:
    """
    Verify the Firebase ID token sent by the Android client after successful authentication.
    Extracts and returns decoded claims including UID, email, and verified phone number.
    Never trusts client-supplied user identifiers.
    """
    init_firebase_admin()
    if not id_token or not id_token.strip():
        raise HTTPException(
            status_code=status.HTTP_400_BAD_REQUEST,
            detail="Firebase ID token is required.",
        )

    clean_token = id_token.strip()
    claims_info = _safe_parse_unverified_claims(clean_token)

    try:
        # Standard token verification with 10s clock skew tolerance for mobile/server drift
        decoded_claims = auth.verify_id_token(clean_token, check_revoked=False, clock_skew_seconds=10)
        logger.info(
            "Firebase ID token verified successfully: uid=%s, email=%s, aud=%s, provider=%s",
            decoded_claims.get("uid"),
            decoded_claims.get("email"),
            decoded_claims.get("aud"),
            decoded_claims.get("firebase", {}).get("sign_in_provider", "unknown"),
        )
        return decoded_claims
    except auth.RevokedIdTokenError as exc:
        logger.warning(
            "Firebase ID token revoked [%s]: %s | Unverified claims: %s",
            type(exc).__name__,
            exc,
            claims_info,
        )
        raise HTTPException(
            status_code=status.HTTP_401_UNAUTHORIZED,
            detail="Firebase ID token has been revoked. Please sign in again.",
        ) from exc
    except auth.ExpiredIdTokenError as exc:
        logger.warning(
            "Firebase ID token expired [%s]: %s | Unverified claims: %s",
            type(exc).__name__,
            exc,
            claims_info,
        )
        raise HTTPException(
            status_code=status.HTTP_401_UNAUTHORIZED,
            detail="Firebase ID token has expired. Please sign in again.",
        ) from exc
    except auth.InvalidIdTokenError as exc:
        logger.warning(
            "Firebase ID token invalid [%s]: %s | Unverified claims: %s",
            type(exc).__name__,
            exc,
            claims_info,
        )
        raise HTTPException(
            status_code=status.HTTP_401_UNAUTHORIZED,
            detail=f"Invalid Firebase ID token: {exc}",
        ) from exc
    except Exception as exc:
        logger.error(
            "Firebase ID token verification error [%s]: %s | Unverified claims: %s",
            type(exc).__name__,
            exc,
            claims_info,
        )
        raise HTTPException(
            status_code=status.HTTP_401_UNAUTHORIZED,
            detail=f"Authentication failed. Could not verify Firebase ID token ({type(exc).__name__}).",
        ) from exc
