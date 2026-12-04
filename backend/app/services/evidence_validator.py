"""
PaySaathi Automated Evidence Validation Service.
Performs server-side image integrity verification, EXIF metadata stripping,
OpenCV/pyzbar QR decoding, local RapidOCR/Tesseract text extraction,
category-aware cross-field consistency checks, and private evidence storage.

STRICT PRODUCT & PRIVACY GUARANTEES:
- No manual PENDING/REVIEWED/DISPUTED review workflow for Phase 9 validated reports.
- Only reports passing automated validation increase unique reporter counts.
- Passing validation does NOT prove legal guilt or bank authenticity of a screenshot.
- Never sends financial evidence to external AI services.
- Never logs uploaded image bytes, raw banking credentials, or unmasked private text.
"""

from collections import defaultdict, deque
from datetime import date, datetime, timezone
import hashlib
import io
import logging
import os
import re
import shutil
import threading
import time
import uuid
from pathlib import Path
from typing import Any, Dict, List, Optional, Tuple
from urllib.parse import parse_qs, unquote, urlparse

import cv2
import dateutil.parser
import numpy as np
from PIL import Image

from ..security import mask_sensitive_text, normalize_phone_e164

logger = logging.getLogger("paysaathi.evidence_validator")

BACKEND_ROOT = Path(__file__).resolve().parents[2]
STORAGE_DIR = BACKEND_ROOT / "storage" / "evidence"

MAGIC_JPEG = b"\xFF\xD8\xFF"
MAGIC_PNG = b"\x89PNG\r\n\x1a\n"
MAGIC_WEBP_RIFF = b"RIFF"
MAGIC_WEBP_WEBP = b"WEBP"

MAX_IMAGE_PIXELS = 25_000_000
MIN_IMAGE_DIMENSION = 16

ALLOWED_EVIDENCE_KINDS = {
    "UPI_QR",
    "PAYMENT_RECEIPT",
    "CHAT_SCREENSHOT",
    "SMS_SCREENSHOT",
    "CALL_LOG_SCREENSHOT",
    "OTHER",
}

ALLOWED_SCAM_CATEGORIES = {
    # Android ScamCategories.all
    "UPI_COLLECT_TRAP",
    "KYC_EXPIRED",
    "ELECTRICITY_DISCONNECT",
    "DIGITAL_ARREST",
    "FAKE_REFUND_PIN",
    "LOTTERY_REWARD",
    "IMPERSONATION_FAMILY",
    "REMOTE_ACCESS_SCAM",
    "PHISHING_LINK",
    "OTHER",
    # Existing backend / pressure / pattern categories
    "RECEIVE_PIN_TRAP",
    "ELECTRICITY_BILL_SCAM",
    "PART_TIME_JOB_SCAM",
    "APK_MALWARE_INSTALL",
    "FAKE_REFUND_COLLECT_REQUEST",
    "DIGITAL_ARREST_TRAFFICKING",
    "FAKE_CUSTOMER_CARE",
    "FAKE_KYC",
    "FAKE_REFUND",
    "AUTHORITY_IMPERSONATION",
    "QR_SCAM",
}

QR_REQUIRED_CATEGORIES = {"QR_SCAM"}
PAYMENT_EVIDENCE_KINDS = {"PAYMENT_RECEIPT", "UPI_QR"}
SCREENSHOT_EVIDENCE_KINDS = {
    "PAYMENT_RECEIPT",
    "CHAT_SCREENSHOT",
    "SMS_SCREENSHOT",
    "CALL_LOG_SCREENSHOT",
    "OTHER",
}

UPI_ID_REGEX = re.compile(r"\b[a-zA-Z0-9._\-]{2,256}@[a-zA-Z]{2,64}\b")
UPI_EXACT_REGEX = re.compile(r"^[a-zA-Z0-9._\-]{2,256}@[a-zA-Z]{2,64}$")
LABELED_UTR_REGEX = re.compile(
    r"(?i)(?:utr|txn(?:\s*id)?|transaction\s*(?:id|ref(?:erence)?)|ref(?:\s*no)?|upi\s*ref)\s*[:#\-]?\s*([A-Z0-9]{8,24})\b"
)
RAW_12_DIGIT_UTR_REGEX = re.compile(r"\b\d{12}\b")
AMOUNT_REGEX = re.compile(
    r"(?i)(?:₹|rs\.?|inr|(?:amount|paid|sent|total)\s*[:\-]?\s*(?:₹|rs\.?|inr)?)\s*([\d,]+(?:\.\d{1,2})?)"
)
PHONE_CANDIDATE_REGEX = re.compile(r"(?:\+\d{1,3}[\s\-]?)?(?:\d[\s\-]?){10,13}")
DATE_REGEXES = [
    re.compile(r"\b\d{4}-\d{2}-\d{2}\b"),
    re.compile(r"\b\d{1,2}[/-]\d{1,2}[/-]\d{2,4}\b"),
    re.compile(
        r"(?i)\b\d{1,2}\s+(?:jan|feb|mar|apr|may|jun|jul|aug|sep|sept|oct|nov|dec)[a-z]*\s+\d{2,4}\b"
    ),
    re.compile(
        r"(?i)\b(?:jan|feb|mar|apr|may|jun|jul|aug|sep|sept|oct|nov|dec)[a-z]*\s+\d{1,2},?\s+\d{4}\b"
    ),
]


def get_max_evidence_files() -> int:
    return max(1, int(os.getenv("EVIDENCE_MAX_FILES", "5")))


def get_max_file_size_bytes() -> int:
    return max(1024, int(os.getenv("EVIDENCE_MAX_FILE_BYTES", str(5 * 1024 * 1024))))


def get_max_total_size_bytes() -> int:
    return max(1024, int(os.getenv("EVIDENCE_MAX_TOTAL_BYTES", str(15 * 1024 * 1024))))


def get_ocr_min_confidence() -> float:
    return max(0.0, min(1.0, float(os.getenv("OCR_MIN_CONFIDENCE", "0.50"))))


def get_upload_rate_limit_per_minute() -> int:
    return max(1, int(os.getenv("EVIDENCE_UPLOAD_RATE_LIMIT_PER_MINUTE", "30")))


class UploadRateLimiter:
    """Thread-safe sliding-window rate limiter keyed by user ID."""

    def __init__(self):
        self._lock = threading.Lock()
        self._hits: Dict[str, deque] = defaultdict(deque)

    def check_and_record(self, key: str, limit_per_minute: Optional[int] = None) -> bool:
        limit = limit_per_minute if limit_per_minute is not None else get_upload_rate_limit_per_minute()
        now = time.monotonic()
        cutoff = now - 60.0
        with self._lock:
            bucket = self._hits[key]
            while bucket and bucket[0] < cutoff:
                bucket.popleft()
            if len(bucket) >= limit:
                return False
            bucket.append(now)
            return True


upload_rate_limiter = UploadRateLimiter()


class EvidenceValidatorService:

    def __init__(self):
        STORAGE_DIR.mkdir(parents=True, exist_ok=True)
        self._rapid_ocr = None
        self._rapid_ocr_init_attempted = False

    def _get_rapid_ocr(self):
        if not self._rapid_ocr_init_attempted:
            self._rapid_ocr_init_attempted = True
            try:
                from rapidocr_onnxruntime import RapidOCR

                self._rapid_ocr = RapidOCR()
            except Exception as exc:
                logger.warning("RapidOCR initialization failed: %s", exc)
                self._rapid_ocr = None
        return self._rapid_ocr

    def _has_tesseract(self) -> bool:
        try:
            import pytesseract

            cmd = pytesseract.pytesseract.tesseract_cmd
            if shutil.which(cmd) or (os.path.isabs(cmd) and os.path.exists(cmd)):
                return True
        except Exception:
            pass
        return False

    def validate_file_format_and_clean(self, file_bytes: bytes) -> Tuple[bytes, str, str, str]:
        """
        Validates JPEG/PNG/WebP magic bytes and image integrity,
        re-encodes image pixels to strip EXIF/XMP/ICC metadata,
        and returns (cleaned_bytes, extension, mime_type, sha256_hash).
        """
        if not file_bytes:
            raise ValueError("File is empty (0 bytes).")

        max_bytes = get_max_file_size_bytes()
        if len(file_bytes) > max_bytes:
            raise ValueError(f"File size exceeds {max_bytes // (1024 * 1024)} MB limit.")

        is_jpeg = file_bytes.startswith(MAGIC_JPEG)
        is_png = file_bytes.startswith(MAGIC_PNG)
        is_webp = len(file_bytes) >= 12 and file_bytes.startswith(MAGIC_WEBP_RIFF) and file_bytes[8:12] == MAGIC_WEBP_WEBP

        if not (is_jpeg or is_png or is_webp):
            raise ValueError("Unsupported or corrupted file format. Upload a JPEG, PNG, or WebP image.")

        try:
            img = Image.open(io.BytesIO(file_bytes))
            img.verify()

            img = Image.open(io.BytesIO(file_bytes))
            img.load()

            width, height = img.size
            if width < MIN_IMAGE_DIMENSION or height < MIN_IMAGE_DIMENSION:
                raise ValueError("Image dimensions are too small to be valid evidence.")
            if width * height > MAX_IMAGE_PIXELS:
                raise ValueError("Image resolution exceeds safe processing limits.")

            fmt = img.format
            if fmt not in ("JPEG", "PNG", "WEBP"):
                raise ValueError("Unsupported decoded image format.")

            if fmt == "JPEG":
                ext = ".jpg"
                mime = "image/jpeg"
                clean_img = img.convert("RGB")
            elif fmt == "PNG":
                ext = ".png"
                mime = "image/png"
                clean_img = img.convert("RGBA") if img.mode in ("RGBA", "LA") else img.convert("RGB")
            else:
                ext = ".webp"
                mime = "image/webp"
                clean_img = img.convert("RGBA") if img.mode in ("RGBA", "LA") else img.convert("RGB")

            # Recreate from raw pixel array to guarantee zero EXIF/XMP/ICC/comment chunks
            stripped = Image.fromarray(np.array(clean_img))
            buffer = io.BytesIO()
            stripped.save(buffer, format=fmt)
            cleaned_bytes = buffer.getvalue()
        except ValueError:
            raise
        except Exception as exc:
            raise ValueError(f"Image integrity check failed: {exc}") from exc

        sha256_hash = hashlib.sha256(cleaned_bytes).hexdigest()
        return cleaned_bytes, ext, mime, sha256_hash

    def save_private_evidence(self, cleaned_bytes: bytes, ext: str) -> str:
        """
        Persists cleaned evidence bytes using a random UUID filename inside private storage.
        Returns relative path under backend/ (e.g., 'storage/evidence/<uuid>.jpg').
        """
        safe_ext = ext if ext in (".jpg", ".png", ".webp") else ".jpg"
        filename = f"{uuid.uuid4().hex}{safe_ext}"
        target_path = (STORAGE_DIR / filename).resolve()
        storage_root = STORAGE_DIR.resolve()
        if target_path.parent != storage_root:
            raise ValueError("Invalid private storage target path.")

        with open(target_path, "wb") as f:
            f.write(cleaned_bytes)
        return f"storage/evidence/{filename}"

    def delete_private_evidence(self, rel_path: str) -> None:
        try:
            candidate = (BACKEND_ROOT / rel_path).resolve()
            if candidate.parent == STORAGE_DIR.resolve() and candidate.exists():
                candidate.unlink()
        except Exception:
            pass

    def resolve_private_evidence_path(
        self,
        rel_path: str,
        owner_user_id: str,
        requester_user_id: str,
    ) -> Path:
        if owner_user_id != requester_user_id:
            raise PermissionError("Access denied: you do not own this evidence file.")
        candidate = (BACKEND_ROOT / rel_path).resolve()
        if candidate.parent != STORAGE_DIR.resolve():
            raise ValueError("Path traversal blocked.")
        if not candidate.exists():
            raise FileNotFoundError("Evidence file not found.")
        return candidate

    def _decode_qr_raw(self, image_bytes: bytes) -> Optional[str]:
        nparr = np.frombuffer(image_bytes, np.uint8)
        img = cv2.imdecode(nparr, cv2.IMREAD_COLOR)
        if img is None:
            return None

        detector = cv2.QRCodeDetector()
        raw_data, _, _ = detector.detectAndDecode(img)
        if raw_data and raw_data.strip():
            return raw_data.strip()

        # Fallback 1: grayscale + Otsu threshold for low-contrast screenshots
        gray = cv2.cvtColor(img, cv2.COLOR_BGR2GRAY)
        raw_data, _, _ = detector.detectAndDecode(gray)
        if raw_data and raw_data.strip():
            return raw_data.strip()

        # Fallback 2: pyzbar
        try:
            from pyzbar.pyzbar import decode as zbar_decode

            decoded = zbar_decode(gray)
            for symbol in decoded:
                text = symbol.data.decode("utf-8", errors="ignore").strip()
                if text:
                    return text
        except Exception:
            pass

        return None

    def extract_qr_upi_info(self, image_bytes: bytes) -> Dict[str, Any]:
        """Decodes QR code from image bytes and parses UPI payment URI parameters."""
        info: Dict[str, Any] = {
            "decoded": False,
            "is_upi_qr": False,
            "upi_id": None,
            "amount": None,
            "txn_ref": None,
        }
        try:
            raw_data = self._decode_qr_raw(image_bytes)
            if not raw_data:
                return info

            info["decoded"] = True
            if raw_data.lower().startswith("upi://"):
                parsed = urlparse(raw_data)
                params = parse_qs(parsed.query)
                pa_vals = params.get("pa") or params.get("PA")
                if pa_vals and pa_vals[0].strip():
                    info["is_upi_qr"] = True
                    info["upi_id"] = unquote(pa_vals[0]).strip().lower()
                am_vals = params.get("am") or params.get("AM")
                if am_vals:
                    try:
                        info["amount"] = float(am_vals[0])
                    except ValueError:
                        pass
                tr_vals = params.get("tr") or params.get("tid")
                if tr_vals and tr_vals[0].strip():
                    info["txn_ref"] = unquote(tr_vals[0]).strip()
            return info
        except Exception as exc:
            logger.warning("Backend QR decoding failed: %s", exc)
            return info

    def extract_qr_upi_id(self, image_bytes: bytes) -> Optional[str]:
        return self.extract_qr_upi_info(image_bytes).get("upi_id")

    def _run_local_ocr(self, image_bytes: bytes) -> Tuple[bool, Optional[str], str, float]:
        """
        Runs local backend OCR (RapidOCR primary, Tesseract fallback).
        Returns (ocr_available, engine_name, text, average_confidence).
        """
        rapid = self._get_rapid_ocr()
        if rapid is not None:
            nparr = np.frombuffer(image_bytes, np.uint8)
            img = cv2.imdecode(nparr, cv2.IMREAD_COLOR)
            if img is None:
                return True, "rapidocr", "", 0.0

            res, _ = rapid(img)
            # Retry with white border + upscaling for tightly cropped or small single-line screenshots
            if not res:
                padded = cv2.copyMakeBorder(img, 60, 60, 60, 60, cv2.BORDER_CONSTANT, value=(255, 255, 255))
                if min(padded.shape[:2]) < 500:
                    padded = cv2.resize(padded, None, fx=2.0, fy=2.0, interpolation=cv2.INTER_CUBIC)
                res, _ = rapid(padded)

            if not res:
                return True, "rapidocr", "", 0.0

            min_conf = get_ocr_min_confidence()
            accepted_lines: List[str] = []
            all_confs: List[float] = []
            for item in res:
                if len(item) >= 3:
                    text_val = str(item[1]).strip()
                    conf_val = float(item[2])
                    if text_val:
                        all_confs.append(conf_val)
                        if conf_val >= min_conf:
                            accepted_lines.append(text_val)

            avg_conf = sum(all_confs) / len(all_confs) if all_confs else 0.0
            return True, "rapidocr", "\n".join(accepted_lines), avg_conf

        if self._has_tesseract():
            import pytesseract

            img = Image.open(io.BytesIO(image_bytes))
            data = pytesseract.image_to_data(img, output_type=pytesseract.Output.DICT)
            min_conf_pct = get_ocr_min_confidence() * 100.0
            words: List[str] = []
            confs: List[float] = []
            for txt, conf in zip(data.get("text", []), data.get("conf", [])):
                clean_w = (txt or "").strip()
                try:
                    c = float(conf)
                except (TypeError, ValueError):
                    c = -1.0
                if clean_w and c >= 0:
                    confs.append(c / 100.0)
                    if c >= min_conf_pct:
                        words.append(clean_w)
            avg_conf = sum(confs) / len(confs) if confs else 0.0
            return True, "tesseract", " ".join(words), avg_conf

        return False, None, "", 0.0

    def _parse_dates_from_text(self, text: str) -> List[date]:
        found: List[date] = []
        for pattern in DATE_REGEXES:
            for match in pattern.findall(text):
                try:
                    parsed = dateutil.parser.parse(match, dayfirst="/" in match or "-" in match and not re.match(r"^\d{4}-", match))
                    found.append(parsed.date())
                except Exception:
                    continue
        return found

    def extract_ocr_fields(self, image_bytes: bytes) -> Dict[str, Any]:
        """
        Local backend OCR field extractor for payment receipts and screenshots.
        Extracts visible UPI IDs, phone numbers, transaction references, amounts, and dates.
        """
        extracted: Dict[str, Any] = {
            "ocr_available": False,
            "ocr_engine": None,
            "confidence": 0.0,
            "readable": False,
            "upi_ids": [],
            "upi_id": None,
            "phones": [],
            "amounts": [],
            "amount": None,
            "txn_refs": [],
            "txn_ref": None,
            "dates": [],
            "extracted_date": None,
            "masked_excerpt": "",
        }

        ocr_available, engine_name, ocr_text, avg_conf = self._run_local_ocr(image_bytes)
        extracted["ocr_available"] = ocr_available
        extracted["ocr_engine"] = engine_name
        extracted["confidence"] = round(avg_conf, 4)

        if not ocr_available or not ocr_text or not ocr_text.strip():
            return extracted

        if avg_conf < get_ocr_min_confidence():
            return extracted

        extracted["readable"] = True
        extracted["masked_excerpt"] = mask_sensitive_text(ocr_text)[:250]

        # UPI IDs
        upi_matches = [m.lower() for m in UPI_ID_REGEX.findall(ocr_text)]
        extracted["upi_ids"] = list(dict.fromkeys(upi_matches))
        if extracted["upi_ids"]:
            extracted["upi_id"] = extracted["upi_ids"][0]

        # Phone numbers normalized to E.164
        phones: List[str] = []
        for raw_phone in PHONE_CANDIDATE_REGEX.findall(ocr_text):
            try:
                norm_p, _ = normalize_phone_e164(raw_phone, "IN")
                if norm_p not in phones:
                    phones.append(norm_p)
            except ValueError:
                continue
        extracted["phones"] = phones

        # Amounts
        amounts: List[float] = []
        for amt_str in AMOUNT_REGEX.findall(ocr_text):
            try:
                val = float(amt_str.replace(",", ""))
                if val > 0:
                    amounts.append(val)
            except ValueError:
                continue
        extracted["amounts"] = amounts
        if amounts:
            extracted["amount"] = amounts[0]

        # Transaction References
        refs: List[str] = []
        for ref in LABELED_UTR_REGEX.findall(ocr_text):
            upper_ref = ref.strip().upper()
            if upper_ref not in refs:
                refs.append(upper_ref)
        for utr in RAW_12_DIGIT_UTR_REGEX.findall(ocr_text):
            if utr not in refs and not any(utr in p for p in phones):
                refs.append(utr)
        extracted["txn_refs"] = refs
        if refs:
            extracted["txn_ref"] = refs[0]

        # Dates
        dates = self._parse_dates_from_text(ocr_text)
        extracted["dates"] = dates
        if dates:
            extracted["extracted_date"] = dates[0].isoformat()

        return extracted

    def validate_report_and_evidence(
        self,
        suspect_identifier: str,
        identifier_type: str,
        scam_category: str,
        payment_made: bool,
        amount_lost_inr: Optional[float],
        transaction_reference: Optional[str],
        evidence_kind: str,
        image_bytes: Optional[bytes] = None,
        incident_datetime: Optional[datetime] = None,
        evidence_items: Optional[List[Dict[str, Any]]] = None,
    ) -> Dict[str, Any]:
        """
        Executes Category-Aware Automated Evidence Validation across one or more evidence items.
        Only includes checks in `checks` that actually executed and yielded a result.
        """
        errors: List[Dict[str, str]] = []
        checks: Dict[str, Any] = {"identifier_valid": True}

        if evidence_items is None:
            evidence_items = []
            if image_bytes:
                evidence_items.append({"bytes": image_bytes, "evidence_kind": evidence_kind})

        clean_id = suspect_identifier.strip().lower()

        # 1. Identifier Validation
        if identifier_type == "UPI":
            if not UPI_EXACT_REGEX.match(clean_id):
                checks["identifier_valid"] = False
                errors.append({
                    "field": "suspect_identifier",
                    "code": "INVALID_UPI_FORMAT",
                    "message": f"'{suspect_identifier}' is not a valid UPI ID format (name@bank).",
                })
        elif identifier_type == "PHONE":
            try:
                norm_phone, _ = normalize_phone_e164(suspect_identifier.strip())
                clean_id = norm_phone
            except ValueError as exc:
                checks["identifier_valid"] = False
                errors.append({
                    "field": "suspect_identifier",
                    "code": "INVALID_PHONE_FORMAT",
                    "message": str(exc),
                })
        else:
            checks["identifier_valid"] = False
            errors.append({
                "field": "identifier_type",
                "code": "INVALID_IDENTIFIER_TYPE",
                "message": "identifier_type must be UPI or PHONE.",
            })

        # 2. Category & Evidence Kind Validation
        if scam_category not in ALLOWED_SCAM_CATEGORIES:
            errors.append({
                "field": "scam_category",
                "code": "INVALID_SCAM_CATEGORY",
                "message": f"Unsupported scam_category '{scam_category}'.",
            })

        for idx, item in enumerate(evidence_items):
            kind = item.get("evidence_kind", evidence_kind)
            if kind not in ALLOWED_EVIDENCE_KINDS:
                errors.append({
                    "field": "evidence_kind",
                    "code": "INVALID_EVIDENCE_KIND",
                    "message": f"Unsupported evidence_kind '{kind}' on item {idx + 1}.",
                })

        if not evidence_items:
            errors.append({
                "field": "evidence_file",
                "code": "MISSING_EVIDENCE_FILE",
                "message": "Supporting evidence image upload is required.",
            })

        if scam_category in QR_REQUIRED_CATEGORIES:
            if not any(it.get("evidence_kind") == "UPI_QR" for it in evidence_items):
                errors.append({
                    "field": "evidence_kind",
                    "code": "MISSING_QR_EVIDENCE",
                    "message": f"Category '{scam_category}' requires a UPI QR image (evidence_kind='UPI_QR').",
                })

        # 3. Payment vs Attempted Scam Rules
        if payment_made:
            if amount_lost_inr is None or amount_lost_inr <= 0.0:
                errors.append({
                    "field": "amount_lost_inr",
                    "code": "INVALID_AMOUNT",
                    "message": "A completed payment report requires a positive amount_lost_inr.",
                })
            if evidence_items and not any(it.get("evidence_kind") in PAYMENT_EVIDENCE_KINDS for it in evidence_items):
                errors.append({
                    "field": "evidence_kind",
                    "code": "MISSING_PAYMENT_EVIDENCE",
                    "message": "A completed payment report requires a PAYMENT_RECEIPT or UPI_QR evidence image.",
                })

        # 4. Per-item QR & Local OCR Verification
        item_results: List[Dict[str, Any]] = []
        any_qr_checked = False
        all_qr_matched = True
        any_readable_checked = False
        all_readable = True

        for item in evidence_items:
            raw_bytes: bytes = item["bytes"]
            kind: str = item.get("evidence_kind", evidence_kind)
            item_meta: Dict[str, Any] = {
                "extracted_upi_id": None,
                "extracted_amount": None,
                "extracted_txn_ref": None,
                "extracted_date": None,
                "ocr_confidence": None,
                "ocr_engine": None,
                "ocr_text_excerpt": None,
            }

            if kind == "UPI_QR":
                qr_info = self.extract_qr_upi_info(raw_bytes)
                any_qr_checked = True
                any_readable_checked = True
                if not qr_info["decoded"] or not qr_info["is_upi_qr"] or not qr_info["upi_id"]:
                    all_qr_matched = False
                    all_readable = False
                    errors.append({
                        "field": "evidence_file",
                        "code": "QR_UNREADABLE",
                        "message": "Could not decode a valid UPI payment QR code from the uploaded image.",
                    })
                else:
                    item_meta["extracted_upi_id"] = qr_info["upi_id"]
                    item_meta["extracted_amount"] = qr_info.get("amount")
                    item_meta["extracted_txn_ref"] = qr_info.get("txn_ref")
                    if identifier_type != "UPI" or qr_info["upi_id"] != clean_id:
                        all_qr_matched = False
                        errors.append({
                            "field": "suspect_identifier",
                            "code": "IDENTIFIER_MISMATCH",
                            "message": (
                                f"The UPI ID extracted from the QR image ('{qr_info['upi_id']}') "
                                f"does not match the reported identifier ('{clean_id}')."
                            ),
                        })
                    if payment_made and amount_lost_inr and qr_info.get("amount") is not None:
                        if abs(amount_lost_inr - qr_info["amount"]) > 1.0:
                            checks["amount_match"] = False
                            errors.append({
                                "field": "amount_lost_inr",
                                "code": "AMOUNT_MISMATCH",
                                "message": (
                                    f"The amount in the QR payload (₹{qr_info['amount']:.2f}) "
                                    f"does not match the reported amount (₹{amount_lost_inr:.2f})."
                                ),
                            })
                        elif "amount_match" not in checks:
                            checks["amount_match"] = True
            else:
                ocr_res = self.extract_ocr_fields(raw_bytes)
                any_readable_checked = True
                item_meta["ocr_engine"] = ocr_res["ocr_engine"]
                item_meta["ocr_confidence"] = ocr_res["confidence"]
                item_meta["ocr_text_excerpt"] = ocr_res["masked_excerpt"] or None

                if not ocr_res["ocr_available"]:
                    all_readable = False
                    errors.append({
                        "field": "evidence_file",
                        "code": "OCR_ENGINE_UNAVAILABLE",
                        "message": (
                            "No local OCR engine is installed on the backend (install rapidocr-onnxruntime "
                            "or Tesseract OCR) to verify screenshot content."
                        ),
                    })
                elif not ocr_res["readable"]:
                    all_readable = False
                    errors.append({
                        "field": "evidence_file",
                        "code": "EVIDENCE_UNREADABLE",
                        "message": "Could not extract readable text from the uploaded screenshot with sufficient OCR confidence.",
                    })
                else:
                    item_meta["extracted_upi_id"] = ocr_res["upi_id"]
                    item_meta["extracted_amount"] = ocr_res["amount"]
                    item_meta["extracted_txn_ref"] = ocr_res["txn_ref"]
                    item_meta["extracted_date"] = ocr_res["extracted_date"]

                    # Recipient identifier cross-check (only when OCR actually extracted an identifier)
                    if identifier_type == "UPI" and ocr_res["upi_ids"]:
                        if clean_id in ocr_res["upi_ids"]:
                            checks["recipient_identifier_match"] = checks.get("recipient_identifier_match", True)
                            item_meta["extracted_upi_id"] = clean_id
                        else:
                            checks["recipient_identifier_match"] = False
                            errors.append({
                                "field": "suspect_identifier",
                                "code": "IDENTIFIER_MISMATCH",
                                "message": (
                                    f"The recipient UPI ID in the screenshot ('{ocr_res['upi_ids'][0]}') "
                                    f"does not match the reported identifier ('{clean_id}')."
                                ),
                            })
                    elif identifier_type == "PHONE" and ocr_res["phones"]:
                        if clean_id in ocr_res["phones"]:
                            checks["recipient_identifier_match"] = checks.get("recipient_identifier_match", True)
                        else:
                            checks["recipient_identifier_match"] = False
                            errors.append({
                                "field": "suspect_identifier",
                                "code": "IDENTIFIER_MISMATCH",
                                "message": (
                                    f"The phone number in the screenshot ('{ocr_res['phones'][0]}') "
                                    f"does not match the reported phone number ('{clean_id}')."
                                ),
                            })

                    # Amount cross-check
                    if amount_lost_inr and amount_lost_inr > 0 and ocr_res["amounts"]:
                        matched_amt = any(abs(amount_lost_inr - a) <= 1.0 for a in ocr_res["amounts"])
                        if matched_amt:
                            checks["amount_match"] = checks.get("amount_match", True)
                        else:
                            checks["amount_match"] = False
                            errors.append({
                                "field": "amount_lost_inr",
                                "code": "AMOUNT_MISMATCH",
                                "message": (
                                    f"The amount in the screenshot (₹{ocr_res['amounts'][0]:.2f}) "
                                    f"does not match the reported amount (₹{amount_lost_inr:.2f})."
                                ),
                            })

                    # Transaction reference cross-check
                    if transaction_reference and transaction_reference.strip() and ocr_res["txn_refs"]:
                        clean_ref = transaction_reference.strip().upper()
                        if clean_ref in ocr_res["txn_refs"]:
                            checks["transaction_reference_match"] = checks.get("transaction_reference_match", True)
                        else:
                            checks["transaction_reference_match"] = False
                            errors.append({
                                "field": "transaction_reference",
                                "code": "TRANSACTION_REFERENCE_MISMATCH",
                                "message": (
                                    f"The transaction reference in the screenshot ('{ocr_res['txn_refs'][0]}') "
                                    f"does not match the reported reference ('{clean_ref}')."
                                ),
                            })

                    # Date cross-check (±1 day tolerance for UTC/IST timezone boundaries)
                    if incident_datetime is not None and ocr_res["dates"]:
                        reported_date = incident_datetime.date()
                        matched_date = any(abs((d - reported_date).days) <= 1 for d in ocr_res["dates"])
                        if matched_date:
                            checks["date_match"] = checks.get("date_match", True)
                        else:
                            checks["date_match"] = False
                            errors.append({
                                "field": "incident_datetime",
                                "code": "DATE_MISMATCH",
                                "message": (
                                    f"The date in the screenshot ('{ocr_res['dates'][0].isoformat()}') "
                                    f"does not match the reported incident date ('{reported_date.isoformat()}')."
                                ),
                            })

            item_results.append(item_meta)

        if any_readable_checked:
            checks["evidence_readable"] = all_readable
        if any_qr_checked:
            checks["qr_identifier_match"] = all_qr_matched

        first_meta = item_results[0] if item_results else {}

        return {
            "validation_passed": len(errors) == 0,
            "errors": errors,
            "checks": checks,
            "item_results": item_results,
            "extracted_upi_id": first_meta.get("extracted_upi_id"),
            "extracted_amount": first_meta.get("extracted_amount"),
            "extracted_txn_ref": first_meta.get("extracted_txn_ref"),
            "extracted_date": first_meta.get("extracted_date"),
            "ocr_confidence": first_meta.get("ocr_confidence"),
            "ocr_engine": first_meta.get("ocr_engine"),
            "ocr_text_excerpt": first_meta.get("ocr_text_excerpt") or "",
        }


evidence_validator = EvidenceValidatorService()
