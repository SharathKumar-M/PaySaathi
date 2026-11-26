# PaySaathi FastAPI + PostgreSQL Backend

Authoritative backend for PaySaathi providing international Phone Number + SMS OTP authentication, JWT access & refresh session management, Scikit-learn fraud scoring, and PostgreSQL persistence.

## 1. Setup & Database Migration
```bash
cd backend
python3 -m venv .venv
source .venv/bin/activate
pip install -r requirements.txt
cp .env.example .env
# Edit backend/.env with PostgreSQL URL, JWT_SECRET_KEY, OTP_HASH_PEPPER, and Twilio/MSG91 credentials
alembic upgrade head
uvicorn app.main:app --host 0.0.0.0 --port 8000 --reload
```

## 2. SMS OTP Provider Configuration
Set `SMS_PROVIDER=twilio` (recommended for international SMS delivery) or `SMS_PROVIDER=msg91` in `backend/.env`:
- **Twilio:** `TWILIO_ACCOUNT_SID`, `TWILIO_AUTH_TOKEN`, and `TWILIO_FROM_NUMBER` (or `TWILIO_MESSAGING_SERVICE_SID`). Enable target international countries under Twilio Console -> Messaging -> Settings -> Geo Permissions.
- **MSG91:** `MSG91_AUTH_KEY`, `MSG91_TEMPLATE_ID`, `MSG91_SENDER_ID`.

If SMS credentials are missing, `/api/v1/auth/otp/request` returns HTTP `503` instead of fabricating OTP delivery.

## 3. Connecting from Android
- **Android Emulator:** `http://10.0.2.2:8000/` (pre-configured default).
- **Physical Device:** Expose FastAPI over HTTPS (e.g., Cloudflare Tunnel, ngrok, or cloud host) and enter the HTTPS URL in the Phone Login screen or Settings -> Backend Server URL.
