package com.example.core.payment

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageFormat
import com.example.domain.model.UpiQrPayload
import com.example.domain.risk.FraudRiskEngine
import com.google.mlkit.vision.barcode.BarcodeScannerOptions
import com.google.mlkit.vision.barcode.BarcodeScanning
import com.google.mlkit.vision.barcode.common.Barcode
import com.google.mlkit.vision.common.InputImage
import java.nio.ByteBuffer

/**
 * Reusable QR Image Buffer Decoding Helper for PaySaathi.
 * Supports encoded image byte arrays (JPEG/PNG), ByteBuffer payloads,
 * and raw pixel YUV/NV21 image buffers via Google ML Kit Barcode Scanning.
 */
object QrImageDecoderHelper {

    private val barcodeOptions = BarcodeScannerOptions.Builder()
        .setBarcodeFormats(Barcode.FORMAT_QR_CODE)
        .build()

    /**
     * Decodes QR code from encoded image bytes (JPEG / JPG / PNG ByteArray or compressed ByteBuffer).
     */
    fun decodeQrFromImageBytes(
        bytes: ByteArray,
        onSuccess: (UpiQrPayload) -> Unit,
        onError: (String) -> Unit
    ) {
        if (bytes.isEmpty()) {
            onError("Image byte buffer is empty (0 bytes).")
            return
        }

        val bitmap = try {
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
        } catch (_: Exception) {
            null
        }

        if (bitmap == null) {
            onError("Failed to decode image buffer into a valid Bitmap. Unsupported format or corrupted file.")
            return
        }

        val normalizedBitmap = if (bitmap.width > 2048 || bitmap.height > 2048) {
            val scale = 2048f / maxOf(bitmap.width, bitmap.height)
            val w = (bitmap.width * scale).toInt()
            val h = (bitmap.height * scale).toInt()
            try {
                Bitmap.createScaledBitmap(bitmap, w, h, true).also {
                    if (it != bitmap) bitmap.recycle()
                }
            } catch (_: Exception) {
                bitmap
            }
        } else {
            bitmap
        }

        try {
            val inputImage = InputImage.fromBitmap(normalizedBitmap, 0)
            val scanner = BarcodeScanning.getClient(barcodeOptions)

            scanner.process(inputImage)
                .addOnSuccessListener { barcodes ->
                    val rawValues = barcodes.mapNotNull { it.rawValue }
                    val validPayload = rawValues
                        .mapNotNull { FraudRiskEngine.parseUpiQr(it) }
                        .firstOrNull()

                    if (validPayload != null) {
                        onSuccess(validPayload)
                    } else if (rawValues.isNotEmpty()) {
                        onError("QR_UNSUPPORTED_TYPE: QR code detected, but it is not a valid UPI payment QR code.")
                    } else {
                        onError("No QR code found in the provided image.")
                    }
                }
                .addOnFailureListener { e ->
                    onError(e.localizedMessage ?: "ML Kit failed to process the image QR code.")
                }
                .addOnCompleteListener {
                    scanner.close()
                    normalizedBitmap.recycle()
                }
        } catch (e: Exception) {
            normalizedBitmap.recycle()
            onError(e.localizedMessage ?: "Unexpected error during QR image decoding.")
        }
    }

    /**
     * Decodes QR code from raw YUV/NV21 pixel ByteBuffer or encoded ByteBuffer.
     */
    fun decodeQrFromByteBuffer(
        buffer: ByteBuffer,
        width: Int,
        height: Int,
        imageFormat: Int = ImageFormat.NV21,
        rotationDegrees: Int = 0,
        onSuccess: (UpiQrPayload) -> Unit,
        onError: (String) -> Unit
    ) {
        if (buffer.remaining() <= 0) {
            onError("ByteBuffer is empty.")
            return
        }

        if (width <= 0 || height <= 0) {
            onError("Invalid image dimensions ($width x $height).")
            return
        }

        // Handle encoded compressed Jpeg/Png ByteBuffer vs Raw YUV/NV21 ByteBuffer
        val bytes = ByteArray(buffer.remaining())
        val duplicate = buffer.duplicate()
        duplicate.get(bytes)

        // Try decoding as compressed Jpeg/Png first
        val bitmap = try {
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
        } catch (_: Exception) {
            null
        }

        if (bitmap != null) {
            decodeQrFromImageBytes(bytes, onSuccess, onError)
            return
        }

        // Validate buffer size for raw pixel formats (e.g., NV21 requires width * height * 1.5 bytes)
        val expectedMinBytes = (width * height * 1.5).toInt()
        if (imageFormat == ImageFormat.NV21 && bytes.size < expectedMinBytes) {
            onError("Raw NV21 buffer size (${bytes.size} bytes) is less than required minimum ($expectedMinBytes bytes) for $width x $height.")
            return
        }

        try {
            val inputImage = InputImage.fromByteBuffer(
                buffer,
                width,
                height,
                rotationDegrees,
                imageFormat
            )
            val scanner = BarcodeScanning.getClient(barcodeOptions)

            scanner.process(inputImage)
                .addOnSuccessListener { barcodes ->
                    val validPayload = barcodes
                        .mapNotNull { it.rawValue }
                        .mapNotNull { FraudRiskEngine.parseUpiQr(it) }
                        .firstOrNull()

                    if (validPayload != null) {
                        onSuccess(validPayload)
                    } else if (barcodes.isNotEmpty()) {
                        onError("QR code detected, but it is not a valid UPI payment QR code.")
                    } else {
                        onError("No QR code found in the provided image buffer.")
                    }
                }
                .addOnFailureListener { e ->
                    onError(e.localizedMessage ?: "ML Kit failed to process raw image buffer.")
                }
                .addOnCompleteListener {
                    scanner.close()
                }
        } catch (e: Exception) {
            onError(e.localizedMessage ?: "Unexpected error processing raw image buffer.")
        }
    }
}
