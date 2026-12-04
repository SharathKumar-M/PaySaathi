"""
Phase 9 Comprehensive Automated Test Suite for Evidence Validation Engine.
Tests all 20 required scenarios plus EXIF stripping, legacy isolation, and OCR unavailability handling:
1. Valid QR image and matching reported UPI ID.
2. QR image with mismatched UPI ID (IDENTIFIER_MISMATCH).
3. Invalid or corrupted image bytes (INVALID_FILE_FORMAT).
4. Unsupported file format (e.g. PDF/text disguised as .jpg -> INVALID_FILE_FORMAT).
5. Screenshot with readable matching recipient, amount, UTR, and date.
6. Screenshot with mismatched recipient (IDENTIFIER_MISMATCH).
7. Amount mismatch (AMOUNT_MISMATCH).
8. Completed payment with missing required evidence (missing file & wrong evidence_kind).
9. Attempted scam with no completed payment (no payment receipt required).
10. RECEIVE_PIN_TRAP without a payment receipt (+ credential field rejection).
11. Invalid UPI identifier (INVALID_UPI_FORMAT).
12. International phone normalization (E.164).
13. Missing JWT (401 Unauthorized).
14. Duplicate submission by same user (count unchanged, duplicate=True).
15. Five distinct users with successfully validated reports -> HIGH_REPORT_BASED_RISK & RED risk override.
16. Failed validation does NOT increase report counts.
17. share_to_reputation=false does NOT increase shared counts.
18. Synthetic Scam Gym isolation.
19. Concurrent duplicate submissions safely handled.
20. Public endpoints do NOT expose private evidence or reporter IDs.
"""

from concurrent.futures import ThreadPoolExecutor
import io
from pathlib import Path
from unittest.mock import patch

from fastapi.testclient import TestClient
from PIL import Image, ImageDraw, ImageFont
import qrcode
from sqlalchemy.orm import Session

from app.database import Base, engine, get_db
from app.main import app
from app.models import EvidenceMetadata, IncidentReport, ScamGymProgress, ScamReputation, User, UserReport
from app.security import normalize_identifier_key
from app.services.evidence_validator import BACKEND_ROOT, evidence_validator

Base.metadata.create_all(bind=engine)
client = TestClient(app)

MOCK_USERS = [
    {"uid": f"p9_user_uid_{i}", "email": f"p9user{i}@paysaathi.app", "name": f"P9 User {i}"}
    for i in range(1, 30)
]


def get_headers_for_user(index: int) -> dict:
    user_data = MOCK_USERS[index % len(MOCK_USERS)]
    mock_claims = {
        "uid": user_data["uid"],
        "email": user_data["email"],
        "name": user_data["name"],
        "aud": "paysaathi-5e3b3",
    }
    with patch("app.main.verify_firebase_id_token", return_value=mock_claims):
        res = client.post("/api/v1/auth/firebase/exchange", json={"id_token": f"mock_token_1234567890_{index}"})
        assert res.status_code == 200
        return {"Authorization": f"Bearer {res.json()['access_token']}"}


def _load_font(size: int = 28):
    for font_name in ("arial.ttf", "DejaVuSans.ttf"):
        try:
            return ImageFont.truetype(font_name, size)
        except OSError:
            continue
    return ImageFont.load_default()


def create_text_screenshot_bytes(lines: list[str], fmt: str = "PNG", include_exif: bool = False) -> bytes:
    """Renders a realistic high-contrast screenshot containing readable text for local OCR."""
    height = max(420, 140 + 60 * len(lines))
    img = Image.new("RGB", (900, height), color=(255, 255, 255))
    draw = ImageDraw.Draw(img)
    font = _load_font(28)
    y = 40
    for line in lines:
        draw.text((40, y), line, fill=(15, 15, 15), font=font)
        y += 60
    buf = io.BytesIO()
    if fmt == "JPEG" and include_exif:
        exif = img.getexif()
        exif[271] = "TestPhoneVendor"  # Make
        exif[272] = "SensitiveDeviceModel"  # Model
        img.save(buf, format="JPEG", exif=exif.tobytes())
    else:
        img.save(buf, format=fmt)
    return buf.getvalue()


def create_qr_image_bytes(upi_uri: str) -> bytes:
    qr = qrcode.QRCode(version=1, box_size=10, border=4)
    qr.add_data(upi_uri)
    qr.make(fit=True)
    img = qr.make_image(fill_color="black", back_color="white")
    buf = io.BytesIO()
    img.save(buf, format="PNG")
    return buf.getvalue()


def test_phase9_evidence_validation_scenarios():
    print("=========================================================")
    print("  PaySaathi Phase 9: Evidence Validation Automated Tests ")
    print("=========================================================")

    # Clean DB before run
    db: Session = next(get_db())
    db.query(EvidenceMetadata).delete()
    db.query(UserReport).delete()
    db.query(IncidentReport).delete()
    db.query(ScamReputation).delete()
    db.commit()

    headers_user1 = get_headers_for_user(0)
    headers_user2 = get_headers_for_user(1)

    # 1. Valid QR image and matching reported UPI ID
    qr_bytes = create_qr_image_bytes("upi://pay?pa=valid.merchant@icici&pn=Merchant")
    res1 = client.post(
        "/api/v1/incidents/validate-and-submit",
        headers=headers_user1,
        data={
            "suspect_identifier": "valid.merchant@icici",
            "identifier_type": "UPI",
            "scam_category": "UPI_COLLECT_TRAP",
            "incident_datetime": "2026-12-03T10:15:00Z",
            "incident_description": "Fake QR refund trap",
            "payment_made": False,
            "evidence_kind": "UPI_QR",
            "share_to_reputation": True,
        },
        files={"evidence_file": ("qr.png", qr_bytes, "image/png")},
    )
    assert res1.status_code == 200, res1.text
    data1 = res1.json()
    assert data1["validation_passed"] is True
    assert data1["report_saved"] is True
    assert data1["duplicate"] is False
    assert data1["validation_checks"]["qr_identifier_match"] is True
    assert data1["unique_reporters"] == 1
    print("1. Valid QR image & matching UPI ID test: PASSED")

    # 2. QR image with mismatched UPI ID
    mismatch_qr_bytes = create_qr_image_bytes("upi://pay?pa=real.scammer@okaxis&pn=Scammer")
    res2 = client.post(
        "/api/v1/incidents/validate-and-submit",
        headers=headers_user2,
        data={
            "suspect_identifier": "reported.different@icici",
            "identifier_type": "UPI",
            "scam_category": "QR_SCAM",
            "incident_description": "Mismatched QR test",
            "payment_made": False,
            "evidence_kind": "UPI_QR",
            "share_to_reputation": True,
        },
        files={"evidence_file": ("mismatch_qr.png", mismatch_qr_bytes, "image/png")},
    )
    assert res2.status_code == 200
    data2 = res2.json()
    assert data2["validation_passed"] is False
    assert data2["report_saved"] is False
    assert data2["validation_checks"]["qr_identifier_match"] is False
    assert any(err["code"] == "IDENTIFIER_MISMATCH" for err in data2["errors"])
    print("2. Mismatched QR UPI ID test: PASSED (IDENTIFIER_MISMATCH rejected)")

    # 3. Invalid or corrupted image bytes
    corrupted_bytes = b"\xFF\xD8\xFF\xE0CORRUPTED_TRUNCATED_JPEG_BYTES_12345"
    res3 = client.post(
        "/api/v1/incidents/validate-and-submit",
        headers=headers_user1,
        data={
            "suspect_identifier": "any.merchant@ybl",
            "identifier_type": "UPI",
            "scam_category": "OTHER",
            "payment_made": False,
            "evidence_kind": "OTHER",
            "share_to_reputation": True,
        },
        files={"evidence_file": ("corrupt.jpg", corrupted_bytes, "image/jpeg")},
    )
    assert res3.status_code == 200
    data3 = res3.json()
    assert data3["validation_passed"] is False
    assert any(err["code"] == "INVALID_FILE_FORMAT" for err in data3["errors"])
    print("3. Corrupted image bytes test: PASSED (INVALID_FILE_FORMAT rejected)")

    # 4. Unsupported file format (PDF magic bytes disguised with image/jpeg content type)
    pdf_bytes = b"%PDF-1.4\n1 0 obj\n<< /Type /Catalog >>\nendobj\n%%EOF"
    res4 = client.post(
        "/api/v1/incidents/validate-and-submit",
        headers=headers_user1,
        data={
            "suspect_identifier": "any.merchant@ybl",
            "identifier_type": "UPI",
            "scam_category": "OTHER",
            "payment_made": False,
            "evidence_kind": "CHAT_SCREENSHOT",
            "share_to_reputation": True,
        },
        files={"evidence_file": ("fake.jpg", pdf_bytes, "image/jpeg")},
    )
    assert res4.status_code == 200
    data4 = res4.json()
    assert data4["validation_passed"] is False
    assert any(err["code"] == "INVALID_FILE_FORMAT" for err in data4["errors"])
    print("4. Unsupported file format (magic bytes spoofing) test: PASSED")

    # 5. Screenshot with readable matching recipient, amount, UTR, date + EXIF stripping check
    receipt_exif_bytes = create_text_screenshot_bytes(
        [
            "Paid to: verified.target@ybl",
            "Amount: INR 2500.00",
            "UTR: 432198765432",
            "Date: 2026-12-03",
        ],
        fmt="JPEG",
        include_exif=True,
    )
    res5 = client.post(
        "/api/v1/incidents/validate-and-submit",
        headers=headers_user1,
        data={
            "suspect_identifier": "verified.target@ybl",
            "identifier_type": "UPI",
            "scam_category": "FAKE_REFUND_PIN",
            "incident_datetime": "2026-12-03T12:00:00Z",
            "incident_description": "Paid fake refund fee",
            "payment_made": True,
            "amount_lost_inr": 2500.0,
            "transaction_reference": "432198765432",
            "evidence_kind": "PAYMENT_RECEIPT",
            "share_to_reputation": True,
        },
        files={"evidence_file": ("receipt.jpg", receipt_exif_bytes, "image/jpeg")},
    )
    assert res5.status_code == 200, res5.text
    data5 = res5.json()
    assert data5["validation_passed"] is True, data5
    assert data5["validation_checks"]["evidence_readable"] is True
    assert data5["validation_checks"]["recipient_identifier_match"] is True
    assert data5["validation_checks"]["amount_match"] is True
    assert data5["validation_checks"]["transaction_reference_match"] is True
    assert data5["validation_checks"]["date_match"] is True

    # Verify EXIF stripped on saved file
    key5 = normalize_identifier_key("verified.target@ybl")
    rep5 = db.query(UserReport).filter(UserReport.identifier_key == key5).first()
    ev5 = db.query(EvidenceMetadata).filter(EvidenceMetadata.report_id == rep5.id).first()
    saved_img = Image.open(BACKEND_ROOT / ev5.storage_path)
    assert len(saved_img.getexif()) == 0, "EXIF metadata must be stripped before saving"
    print("5. Readable matching receipt OCR + EXIF stripping test: PASSED")

    # 6. Screenshot with mismatched recipient
    mismatch_receipt_bytes = create_text_screenshot_bytes(
        [
            "Paid to: someone.else@okaxis",
            "Amount: INR 1500.00",
            "UTR: 998877665544",
        ]
    )
    res6 = client.post(
        "/api/v1/incidents/validate-and-submit",
        headers=headers_user2,
        data={
            "suspect_identifier": "expected.scammer@ybl",
            "identifier_type": "UPI",
            "scam_category": "KYC_EXPIRED",
            "payment_made": True,
            "amount_lost_inr": 1500.0,
            "evidence_kind": "PAYMENT_RECEIPT",
            "share_to_reputation": True,
        },
        files={"evidence_file": ("mismatch_receipt.png", mismatch_receipt_bytes, "image/png")},
    )
    assert res6.status_code == 200
    data6 = res6.json()
    assert data6["validation_passed"] is False
    assert data6["validation_checks"]["recipient_identifier_match"] is False
    assert any(err["code"] == "IDENTIFIER_MISMATCH" for err in data6["errors"])
    print("6. Screenshot mismatched recipient test: PASSED (IDENTIFIER_MISMATCH)")

    # 7. Amount mismatch (also checks UTR mismatch & date mismatch)
    amt_mismatch_bytes = create_text_screenshot_bytes(
        [
            "Paid to: amt.scammer@ybl",
            "Amount: INR 1200.00",
            "UTR: 111122223333",
            "Date: 2026-11-01",
        ]
    )
    res7 = client.post(
        "/api/v1/incidents/validate-and-submit",
        headers=headers_user2,
        data={
            "suspect_identifier": "amt.scammer@ybl",
            "identifier_type": "UPI",
            "scam_category": "ELECTRICITY_DISCONNECT",
            "incident_datetime": "2026-12-03T09:00:00Z",
            "payment_made": True,
            "amount_lost_inr": 5000.0,
            "transaction_reference": "999988887777",
            "evidence_kind": "PAYMENT_RECEIPT",
            "share_to_reputation": True,
        },
        files={"evidence_file": ("amt_mismatch.png", amt_mismatch_bytes, "image/png")},
    )
    assert res7.status_code == 200
    data7 = res7.json()
    assert data7["validation_passed"] is False
    err_codes7 = {e["code"] for e in data7["errors"]}
    assert "AMOUNT_MISMATCH" in err_codes7
    assert "TRANSACTION_REFERENCE_MISMATCH" in err_codes7
    assert "DATE_MISMATCH" in err_codes7
    print("7. Amount / UTR / Date mismatch test: PASSED")

    # 8. Completed payment with missing required evidence (missing file AND wrong kind)
    res8_missing_file = client.post(
        "/api/v1/incidents/validate-and-submit",
        headers=headers_user1,
        data={
            "suspect_identifier": "completed.scammer@ybl",
            "identifier_type": "UPI",
            "scam_category": "KYC_EXPIRED",
            "payment_made": True,
            "amount_lost_inr": 2000.0,
            "evidence_kind": "PAYMENT_RECEIPT",
            "share_to_reputation": True,
        },
    )
    assert res8_missing_file.status_code == 200
    assert res8_missing_file.json()["validation_passed"] is False
    assert any(e["code"] == "MISSING_EVIDENCE_FILE" for e in res8_missing_file.json()["errors"])

    chat_bytes = create_text_screenshot_bytes(["Hello please pay to completed.scammer@ybl urgently"])
    res8_wrong_kind = client.post(
        "/api/v1/incidents/validate-and-submit",
        headers=headers_user1,
        data={
            "suspect_identifier": "completed.scammer@ybl",
            "identifier_type": "UPI",
            "scam_category": "KYC_EXPIRED",
            "payment_made": True,
            "amount_lost_inr": 2000.0,
            "evidence_kind": "CHAT_SCREENSHOT",
            "share_to_reputation": True,
        },
        files={"evidence_file": ("chat.png", chat_bytes, "image/png")},
    )
    assert res8_wrong_kind.status_code == 200
    assert res8_wrong_kind.json()["validation_passed"] is False
    assert any(e["code"] == "MISSING_PAYMENT_EVIDENCE" for e in res8_wrong_kind.json()["errors"])
    print("8. Completed payment missing required evidence test: PASSED")

    # 9. Attempted scam with no completed payment (no payment receipt required)
    call_log_bytes = create_text_screenshot_bytes(["Incoming call from attempted.scam@ybl CBI threat"])
    res9 = client.post(
        "/api/v1/incidents/validate-and-submit",
        headers=headers_user2,
        data={
            "suspect_identifier": "attempted.scam@ybl",
            "identifier_type": "UPI",
            "scam_category": "DIGITAL_ARREST",
            "payment_made": False,
            "evidence_kind": "CALL_LOG_SCREENSHOT",
            "share_to_reputation": True,
        },
        files={"evidence_file": ("call.png", call_log_bytes, "image/png")},
    )
    assert res9.status_code == 200
    assert res9.json()["validation_passed"] is True
    print("9. Attempted scam without payment receipt test: PASSED")

    # 10. RECEIVE_PIN_TRAP without payment receipt + credential rejection
    pin_trap_bytes = create_text_screenshot_bytes(["Enter UPI PIN to receive cashback pin.trap@ybl"])
    res10 = client.post(
        "/api/v1/incidents/validate-and-submit",
        headers=headers_user1,
        data={
            "suspect_identifier": "pin.trap@ybl",
            "identifier_type": "UPI",
            "scam_category": "RECEIVE_PIN_TRAP",
            "payment_made": False,
            "evidence_kind": "CHAT_SCREENSHOT",
            "share_to_reputation": True,
        },
        files={"evidence_file": ("pin_trap.png", pin_trap_bytes, "image/png")},
    )
    assert res10.status_code == 200
    assert res10.json()["validation_passed"] is True

    res10_pin = client.post(
        "/api/v1/incidents/validate-and-submit",
        headers=headers_user1,
        data={
            "suspect_identifier": "pin.trap@ybl",
            "identifier_type": "UPI",
            "scam_category": "RECEIVE_PIN_TRAP",
            "payment_made": False,
            "evidence_kind": "CHAT_SCREENSHOT",
            "upi_pin": "1234",
        },
        files={"evidence_file": ("pin_trap.png", pin_trap_bytes, "image/png")},
    )
    assert res10_pin.status_code == 200
    assert res10_pin.json()["validation_passed"] is False
    assert any(e["code"] == "FORBIDDEN_CREDENTIAL_FIELD" for e in res10_pin.json()["errors"])
    print("10. RECEIVE_PIN_TRAP without payment receipt & PIN rejection test: PASSED")

    # 11. Invalid UPI identifier
    res11 = client.post(
        "/api/v1/incidents/validate-and-submit",
        headers=headers_user1,
        data={
            "suspect_identifier": "invalid_upi_without_at_sign",
            "identifier_type": "UPI",
            "scam_category": "OTHER",
            "payment_made": False,
            "evidence_kind": "CHAT_SCREENSHOT",
            "share_to_reputation": True,
        },
        files={"evidence_file": ("test.png", chat_bytes, "image/png")},
    )
    assert res11.status_code == 200
    assert res11.json()["validation_passed"] is False
    assert any(e["code"] == "INVALID_UPI_FORMAT" for e in res11.json()["errors"])
    print("11. Invalid UPI identifier test: PASSED")

    # 12. International phone normalization (UK +44 and IN 10-digit)
    intl_call_bytes = create_text_screenshot_bytes(["Missed call from +44 20 7946 0958 claiming bank support"])
    res12 = client.post(
        "/api/v1/incidents/validate-and-submit",
        headers=headers_user1,
        data={
            "suspect_identifier": "+44 20 7946 0958",
            "identifier_type": "PHONE",
            "scam_category": "FAKE_CUSTOMER_CARE",
            "payment_made": False,
            "evidence_kind": "CALL_LOG_SCREENSHOT",
            "share_to_reputation": True,
        },
        files={"evidence_file": ("intl_call.png", intl_call_bytes, "image/png")},
    )
    assert res12.status_code == 200, res12.text
    data12 = res12.json()
    assert data12["validation_passed"] is True, data12
    assert data12["validation_checks"]["recipient_identifier_match"] is True
    print("12. International phone E.164 normalization test: PASSED")

    # 13. Missing JWT
    res13 = client.post(
        "/api/v1/incidents/validate-and-submit",
        data={
            "suspect_identifier": "test@ybl",
            "identifier_type": "UPI",
            "scam_category": "OTHER",
            "payment_made": False,
            "evidence_kind": "OTHER",
        },
    )
    assert res13.status_code == 401
    print("13. Missing JWT test: PASSED (401 Unauthorized)")

    # 14. Duplicate submission by same user (count must remain 1, duplicate=True)
    dup_chat_bytes = create_text_screenshot_bytes(["Chat Screenshot", "Payee: valid.merchant@icici"])
    res14 = client.post(
        "/api/v1/incidents/validate-and-submit",
        headers=headers_user1,
        data={
            "suspect_identifier": "valid.merchant@icici",
            "identifier_type": "UPI",
            "scam_category": "UPI_COLLECT_TRAP",
            "incident_description": "Duplicate submission from user 1",
            "payment_made": False,
            "evidence_kind": "CHAT_SCREENSHOT",
            "share_to_reputation": True,
        },
        files={"evidence_file": ("dup.png", dup_chat_bytes, "image/png")},
    )
    assert res14.status_code == 200
    data14 = res14.json()
    assert data14["validation_passed"] is True, data14
    assert data14["duplicate"] is True
    assert data14["unique_reporters"] == 1
    print("14. Same-user duplicate submission test: PASSED (duplicate=True, unique_reporters=1)")

    # 15. Five distinct users with successfully validated reports (even with same shared QR image!) -> HIGH_REPORT_BASED_RISK
    shared_qr_bytes = create_qr_image_bytes("upi://pay?pa=validated.five.target@ybl&pn=ScamTarget")
    for i in range(5):
        h = get_headers_for_user(i + 2)
        res = client.post(
            "/api/v1/incidents/validate-and-submit",
            headers=h,
            data={
                "suspect_identifier": "validated.five.target@ybl",
                "identifier_type": "UPI",
                "scam_category": "UPI_COLLECT_TRAP",
                "payment_made": False,
                "evidence_kind": "UPI_QR",
                "share_to_reputation": True,
            },
            files={"evidence_file": (f"qr_{i}.png", shared_qr_bytes, "image/png")},
        )
        assert res.status_code == 200
        assert res.json()["validation_passed"] is True
        assert res.json()["unique_reporters"] == i + 1

    eval_res = client.post(
        "/api/v1/risk/evaluate",
        headers=headers_user1,
        json={
            "upi_id": "validated.five.target@ybl",
            "payee_name": "Target",
            "amount_inr": 100.0,
            "input_mode": "MANUAL",
            "pressure_flags": [],
        },
    )
    assert eval_res.status_code == 200
    eval_data = eval_res.json()
    assert eval_data["unique_reporters"] == 5
    assert eval_data["report_risk_level"] == "HIGH_REPORT_BASED_RISK"
    assert eval_data["risk_level"] == "RED"
    print("15. Five distinct validated reporters test: PASSED (unique_reporters=5, RED risk override)")

    # 16. Failed validation does NOT increase report counts (also verify blank image fails OCR)
    blank_img = Image.new("RGB", (300, 300), color=(255, 255, 255))
    blank_buf = io.BytesIO()
    blank_img.save(blank_buf, format="PNG")
    res_blank = client.post(
        "/api/v1/incidents/validate-and-submit",
        headers=headers_user1,
        data={
            "suspect_identifier": "failed.blank.target@ybl",
            "identifier_type": "UPI",
            "scam_category": "OTHER",
            "payment_made": False,
            "evidence_kind": "CHAT_SCREENSHOT",
            "share_to_reputation": True,
        },
        files={"evidence_file": ("blank.png", blank_buf.getvalue(), "image/png")},
    )
    assert res_blank.status_code == 200
    assert res_blank.json()["validation_passed"] is False
    assert any(e["code"] == "EVIDENCE_UNREADABLE" for e in res_blank.json()["errors"])

    rep_failed = client.get(f"/api/v1/reputation/{normalize_identifier_key('failed.blank.target@ybl')}")
    assert rep_failed.status_code == 200
    assert rep_failed.json()["found"] is False
    assert rep_failed.json()["unique_reporters"] == 0
    print("16. Failed validation (including blank screenshot) exclusion test: PASSED")

    # 17. share_to_reputation=false does NOT increase shared counts
    unshared_bytes = create_text_screenshot_bytes(["Private report for unshared.target@ybl"])
    res_unshared = client.post(
        "/api/v1/incidents/validate-and-submit",
        headers=headers_user1,
        data={
            "suspect_identifier": "unshared.target@ybl",
            "identifier_type": "UPI",
            "scam_category": "OTHER",
            "payment_made": False,
            "evidence_kind": "CHAT_SCREENSHOT",
            "share_to_reputation": False,
        },
        files={"evidence_file": ("unshared.png", unshared_bytes, "image/png")},
    )
    assert res_unshared.status_code == 200
    assert res_unshared.json()["validation_passed"] is True
    assert res_unshared.json()["unique_reporters"] == 0
    assert client.get(f"/api/v1/reputation/{normalize_identifier_key('unshared.target@ybl')}").json()["found"] is False
    print("17. share_to_reputation=false test: PASSED (unique_reporters=0, not in reputation)")

    # 18. Synthetic Scam Gym isolation
    gym_res = client.post(
        "/api/v1/scam-gym/progress",
        headers=headers_user1,
        json={
            "scenario_id": "p9_gym_isolation_01",
            "selected_choice": "REPORT_AND_BLOCK",
            "correct": True,
        },
    )
    assert gym_res.status_code == 200
    db.expire_all()
    gym_row = db.query(ScamGymProgress).filter(ScamGymProgress.scenario_id == "p9_gym_isolation_01").first()
    assert gym_row is not None and gym_row.is_synthetic_practice is True
    assert db.query(ScamReputation).filter(ScamReputation.identifier_key == normalize_identifier_key("p9_gym_isolation_01")).first() is None
    print("18. Synthetic Scam Gym isolation test: PASSED")

    # 19. Concurrent duplicate submissions from the same user for the same identifier
    conc_headers = get_headers_for_user(20)
    conc_qr = create_qr_image_bytes("upi://pay?pa=concurrent.target@ybl&pn=Concurrent")

    def submit_concurrent(_idx: int):
        return client.post(
            "/api/v1/incidents/validate-and-submit",
            headers=conc_headers,
            data={
                "suspect_identifier": "concurrent.target@ybl",
                "identifier_type": "UPI",
                "scam_category": "UPI_COLLECT_TRAP",
                "payment_made": False,
                "evidence_kind": "UPI_QR",
                "share_to_reputation": True,
            },
            files={"evidence_file": ("conc.png", conc_qr, "image/png")},
        )

    with ThreadPoolExecutor(max_workers=5) as pool:
        conc_responses = list(pool.map(submit_concurrent, range(5)))

    for r in conc_responses:
        assert r.status_code == 200, r.text
        assert r.json()["validation_passed"] is True

    conc_rep = client.get(f"/api/v1/reputation/{normalize_identifier_key('concurrent.target@ybl')}").json()
    assert conc_rep["unique_reporters"] == 1, f"Expected 1 unique reporter under concurrency, got {conc_rep['unique_reporters']}"
    print("19. Concurrent duplicate submissions test: PASSED (unique_reporters=1)")

    # 20. Public endpoints do NOT expose private evidence or reporter IDs
    public_rep = client.get("/api/v1/reputation")
    assert public_rep.status_code == 200
    for rep_item in public_rep.json():
        for forbidden_key in ("reporter_user_id", "evidence_path", "storage_path", "ocr_text_excerpt", "masked_description", "explanation"):
            assert forbidden_key not in rep_item
    print("20. Public endpoint privacy protection test: PASSED")

    # Bonus check: Honest OCR unavailable reporting when no local OCR engine exists
    with patch.object(evidence_validator, "_run_local_ocr", return_value=(False, None, "", 0.0)):
        res_no_ocr = client.post(
            "/api/v1/incidents/validate-and-submit",
            headers=headers_user1,
            data={
                "suspect_identifier": "ocr.check@ybl",
                "identifier_type": "UPI",
                "scam_category": "OTHER",
                "payment_made": False,
                "evidence_kind": "CHAT_SCREENSHOT",
                "share_to_reputation": True,
            },
            files={"evidence_file": ("chat.png", chat_bytes, "image/png")},
        )
        assert res_no_ocr.status_code == 200
        d_no_ocr = res_no_ocr.json()
        assert d_no_ocr["validation_passed"] is False
        assert d_no_ocr["validation_checks"]["evidence_readable"] is False
        assert any(e["code"] == "OCR_ENGINE_UNAVAILABLE" for e in d_no_ocr["errors"])
    print("Bonus 1: Honest OCR engine unavailable reporting test: PASSED")

    # Bonus 2: Multi-file upload + legacy unvalidated record preservation
    legacy_headers = get_headers_for_user(21)
    legacy_res = client.post(
        "/api/v1/incidents",
        headers=legacy_headers,
        json={
            "suspect_identifier": "legacy.target@ybl",
            "identifier_type": "UPI",
            "scam_category": "OTHER",
            "masked_description": "Legacy report without evidence",
            "amount_lost_inr": 0.0,
            "share_to_reputation": True,
        },
    )
    assert legacy_res.status_code == 200
    # Another user submits validated evidence -> only 1 validated reporter counted (legacy record stays unvalidated)
    val_headers = get_headers_for_user(22)
    val_qr = create_qr_image_bytes("upi://pay?pa=legacy.target@ybl&pn=Legacy")
    val_receipt = create_text_screenshot_bytes(["Paid to: legacy.target@ybl", "Amount: INR 750.00"])
    multi_res = client.post(
        "/api/v1/incidents/validate-and-submit",
        headers=val_headers,
        data={
            "suspect_identifier": "legacy.target@ybl",
            "identifier_type": "UPI",
            "scam_category": "UPI_COLLECT_TRAP",
            "payment_made": True,
            "amount_lost_inr": 750.0,
            "evidence_kinds": ["UPI_QR", "PAYMENT_RECEIPT"],
            "share_to_reputation": True,
        },
        files=[
            ("evidence_files", ("qr.png", val_qr, "image/png")),
            ("evidence_files", ("receipt.png", val_receipt, "image/png")),
        ],
    )
    assert multi_res.status_code == 200, multi_res.text
    multi_data = multi_res.json()
    assert multi_data["validation_passed"] is True
    assert multi_data["unique_reporters"] == 1, "Legacy unvalidated records must NOT count as Phase 9 validated reporters"
    print("Bonus 2: Multi-file upload & legacy unvalidated preservation test: PASSED")

    print("\nALL 20+ PHASE 9 AUTOMATED EVIDENCE VALIDATION TESTS PASSED 100% SUCCESSFULLY!")


if __name__ == "__main__":
    test_phase9_evidence_validation_scenarios()
