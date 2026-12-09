package com.example.core.evidence

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import com.example.domain.model.EvidenceKind
import com.example.domain.model.SelectedEvidenceItem
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.io.InputStream
import java.util.UUID

data class DetectedImageFormat(
    val extension: String,
    val mimeType: String
)

data class PreparedEvidenceUpload(
    val file: File,
    val mimeType: String,
    val kind: EvidenceKind,
    val sizeBytes: Long
)

/**
 * Secure private-cache image helper for Phase 10 evidence uploads.
 * - Reads content:// URIs safely via ContentResolver
 * - Validates magic bytes (JPEG, PNG, WebP) and image header bounds
 * - Enforces per-file (5 MB), total (15 MB), and count (5) limits before upload
 * - Writes temporary files ONLY inside private context.cacheDir with random UUID names
 * - Never logs image contents, URIs, or sensitive identifiers
 */
object EvidenceFileHelper {

    const val MAX_EVIDENCE_FILES = 5
    const val MAX_FILE_SIZE_BYTES = 5L * 1024L * 1024L
    const val MAX_TOTAL_SIZE_BYTES = 15L * 1024L * 1024L

    private const val UPLOAD_CACHE_DIR = "evidence_uploads"
    private const val CAPTURE_CACHE_DIR = "evidence_captures"

    fun detectSupportedImageFormat(bytes: ByteArray): DetectedImageFormat? {
        if (bytes.size < 12) return null
        val isJpeg = bytes[0] == 0xFF.toByte() &&
            bytes[1] == 0xD8.toByte() &&
            bytes[2] == 0xFF.toByte()
        if (isJpeg) return DetectedImageFormat(extension = "jpg", mimeType = "image/jpeg")

        val isPng = bytes[0] == 0x89.toByte() &&
            bytes[1] == 0x50.toByte() &&
            bytes[2] == 0x4E.toByte() &&
            bytes[3] == 0x47.toByte() &&
            bytes[4] == 0x0D.toByte() &&
            bytes[5] == 0x0A.toByte() &&
            bytes[6] == 0x1A.toByte() &&
            bytes[7] == 0x0A.toByte()
        if (isPng) return DetectedImageFormat(extension = "png", mimeType = "image/png")

        val isWebp = bytes[0] == 'R'.code.toByte() &&
            bytes[1] == 'I'.code.toByte() &&
            bytes[2] == 'F'.code.toByte() &&
            bytes[3] == 'F'.code.toByte() &&
            bytes[8] == 'W'.code.toByte() &&
            bytes[9] == 'E'.code.toByte() &&
            bytes[10] == 'B'.code.toByte() &&
            bytes[11] == 'P'.code.toByte()
        if (isWebp) return DetectedImageFormat(extension = "webp", mimeType = "image/webp")

        return null
    }

    fun validateImageBytes(bytes: ByteArray): Result<DetectedImageFormat> {
        if (bytes.isEmpty()) {
            return Result.failure(IllegalArgumentException("Selected image file is empty (0 bytes)."))
        }
        if (bytes.size.toLong() > MAX_FILE_SIZE_BYTES) {
            return Result.failure(
                IllegalArgumentException("Selected image exceeds the 5 MB per-file size limit.")
            )
        }
        val format = detectSupportedImageFormat(bytes)
            ?: return Result.failure(
                IllegalArgumentException("Unsupported image format. Please choose a JPEG, PNG, or WebP image.")
            )
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
        if (bounds.outWidth < 16 || bounds.outHeight < 16) {
            return Result.failure(
                IllegalArgumentException("Image file appears corrupted or too small to read.")
            )
        }
        return Result.success(format)
    }

    fun decodeAndNormalizeBitmap(context: Context, uri: Uri): Bitmap? {
        val bytes = readCappedBytes(context, uri, MAX_FILE_SIZE_BYTES + 1L) ?: return null
        val bitmap = BitmapFactory.decodeByteArray(bytes, 0, bytes.size) ?: return null

        val orientation = try {
            val input = if (uri.scheme == "file") {
                val path = resolveFileUriPath(uri) ?: return bitmap
                File(path).inputStream()
            } else {
                context.contentResolver.openInputStream(uri) ?: return bitmap
            }
            input.use {
                val exif = ExifInterface(it)
                exif.getAttributeInt(
                    ExifInterface.TAG_ORIENTATION,
                    ExifInterface.ORIENTATION_NORMAL
                )
            }
        } catch (_: Exception) {
            ExifInterface.ORIENTATION_NORMAL
        }

        val matrix = Matrix()
        when (orientation) {
            ExifInterface.ORIENTATION_ROTATE_90 -> matrix.postRotate(90f)
            ExifInterface.ORIENTATION_ROTATE_180 -> matrix.postRotate(180f)
            ExifInterface.ORIENTATION_ROTATE_270 -> matrix.postRotate(270f)
            ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> matrix.postScale(-1f, 1f)
            ExifInterface.ORIENTATION_FLIP_VERTICAL -> matrix.postScale(1f, -1f)
        }

        val orientedBitmap = try {
            if (orientation != ExifInterface.ORIENTATION_NORMAL) {
                Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true).also {
                    if (it != bitmap) bitmap.recycle()
                }
            } else {
                bitmap
            }
        } catch (_: Exception) {
            bitmap
        }

        return if (orientedBitmap.width > 2048 || orientedBitmap.height > 2048) {
            val scale = 2048f / maxOf(orientedBitmap.width, orientedBitmap.height)
            val w = (orientedBitmap.width * scale).toInt()
            val h = (orientedBitmap.height * scale).toInt()
            try {
                Bitmap.createScaledBitmap(orientedBitmap, w, h, true).also {
                    if (it != orientedBitmap) orientedBitmap.recycle()
                }
            } catch (_: Exception) {
                orientedBitmap
            }
        } else {
            orientedBitmap
        }
    }

    fun inspectSelectedUri(
        context: Context,
        uri: Uri,
        kind: EvidenceKind,
        isFromCamera: Boolean = false
    ): Result<SelectedEvidenceItem> {
        return runCatching {
            val normalizedBitmap = decodeAndNormalizeBitmap(context, uri)
            val bytes = if (normalizedBitmap != null) {
                val baos = ByteArrayOutputStream()
                normalizedBitmap.compress(Bitmap.CompressFormat.JPEG, 92, baos)
                normalizedBitmap.recycle()
                baos.toByteArray()
            } else {
                readCappedBytes(context, uri, MAX_FILE_SIZE_BYTES + 1L)
                    ?: throw IllegalArgumentException("Could not open the selected image.")
            }
            val format = validateImageBytes(bytes).getOrThrow()
            SelectedEvidenceItem(
                id = UUID.randomUUID().toString(),
                uriString = uri.toString(),
                kind = kind,
                mimeType = format.mimeType,
                sizeBytes = bytes.size.toLong(),
                isFromCamera = isFromCamera
            )
        }
    }

    fun saveCapturedBitmapToPrivateCache(
        context: Context,
        bitmap: Bitmap,
        kind: EvidenceKind
    ): Result<SelectedEvidenceItem> {
        return runCatching {
            val captureDir = File(context.cacheDir, CAPTURE_CACHE_DIR).apply { mkdirs() }
            val outFile = File(captureDir, "cap_${UUID.randomUUID()}.jpg")
            val baos = ByteArrayOutputStream()
            val ok = bitmap.compress(Bitmap.CompressFormat.JPEG, 92, baos)
            if (!ok) {
                throw IllegalStateException("Could not encode captured photo.")
            }
            val bytes = baos.toByteArray()
            val format = validateImageBytes(bytes).getOrThrow()
            FileOutputStream(outFile).use { fos ->
                fos.write(bytes)
                fos.flush()
            }
            SelectedEvidenceItem(
                id = UUID.randomUUID().toString(),
                uriString = Uri.fromFile(outFile).toString(),
                kind = kind,
                mimeType = format.mimeType,
                sizeBytes = bytes.size.toLong(),
                isFromCamera = true
            )
        }
    }

    fun createCameraCaptureTempFile(context: Context): File {
        val captureDir = File(context.cacheDir, CAPTURE_CACHE_DIR).apply { mkdirs() }
        return File(captureDir, "cam_${UUID.randomUUID()}.jpg")
    }

    fun prepareUploadFiles(
        context: Context,
        items: List<SelectedEvidenceItem>
    ): Result<List<PreparedEvidenceUpload>> {
        if (items.isEmpty()) {
            return Result.failure(IllegalArgumentException("Please attach at least one supporting evidence image."))
        }
        if (items.size > MAX_EVIDENCE_FILES) {
            return Result.failure(IllegalArgumentException("Maximum $MAX_EVIDENCE_FILES evidence files allowed per report."))
        }

        val uploadDir = File(context.cacheDir, UPLOAD_CACHE_DIR).apply { mkdirs() }
        val stagedFiles = mutableListOf<PreparedEvidenceUpload>()
        var totalSize = 0L

        return try {
            for (item in items) {
                val uri = Uri.parse(item.uriString)
                val normalizedBitmap = decodeAndNormalizeBitmap(context, uri)
                val bytes = if (normalizedBitmap != null) {
                    val baos = ByteArrayOutputStream()
                    normalizedBitmap.compress(Bitmap.CompressFormat.JPEG, 92, baos)
                    normalizedBitmap.recycle()
                    baos.toByteArray()
                } else {
                    readCappedBytes(context, uri, MAX_FILE_SIZE_BYTES + 1L)
                        ?: throw IllegalArgumentException("Could not read one of the selected evidence images.")
                }
                val format = validateImageBytes(bytes).getOrThrow()

                totalSize += bytes.size.toLong()
                if (totalSize > MAX_TOTAL_SIZE_BYTES) {
                    throw IllegalArgumentException("Total evidence upload size exceeds the 15 MB limit.")
                }

                val tempFile = File(uploadDir, "ev_${UUID.randomUUID()}.${format.extension}")
                FileOutputStream(tempFile).use { fos ->
                    fos.write(bytes)
                    fos.flush()
                }
                stagedFiles += PreparedEvidenceUpload(
                    file = tempFile,
                    mimeType = format.mimeType,
                    kind = item.kind,
                    sizeBytes = bytes.size.toLong()
                )
            }
            Result.success(stagedFiles)
        } catch (e: Exception) {
            cleanupTempFiles(stagedFiles.map { it.file })
            Result.failure(e)
        }
    }

    fun cleanupTempFiles(files: List<File>) {
        files.forEach { file ->
            runCatching {
                if (file.exists()) {
                    file.delete()
                }
            }
        }
    }

    fun deleteCaptureUriIfPrivateCache(context: Context, uriString: String) {
        runCatching {
            val uri = Uri.parse(uriString)
            if (uri.scheme == "file") {
                val path = resolveFileUriPath(uri) ?: return
                val target = File(path)
                val captureRoot = File(context.cacheDir, CAPTURE_CACHE_DIR).canonicalPath
                if (target.canonicalPath.startsWith(captureRoot) && target.exists()) {
                    target.delete()
                }
            }
        }
    }

    fun clearAllEvidenceCaches(context: Context) {
        runCatching {
            File(context.cacheDir, UPLOAD_CACHE_DIR).deleteRecursively()
            File(context.cacheDir, CAPTURE_CACHE_DIR).deleteRecursively()
        }
    }

    fun formatReadableSize(bytes: Long): String {
        return when {
            bytes >= 1024L * 1024L -> String.format(java.util.Locale.US, "%.1f MB", bytes / (1024.0 * 1024.0))
            bytes >= 1024L -> "${(bytes / 1024L).coerceAtLeast(1L)} KB"
            else -> "$bytes B"
        }
    }

    private fun resolveFileUriPath(uri: Uri): String? {
        uri.path?.takeIf { it.isNotBlank() }?.let { return it }
        val specific = uri.schemeSpecificPart?.removePrefix("//") ?: return null
        return Uri.decode(specific).takeIf { it.isNotBlank() }
    }

    private fun readCappedBytes(context: Context, uri: Uri, maxBytes: Long): ByteArray? {
        val stream: InputStream = if (uri.scheme == "file") {
            val path = resolveFileUriPath(uri) ?: return null
            File(path).inputStream()
        } else {
            context.contentResolver.openInputStream(uri) ?: return null
        }

        return stream.use { input ->
            val buffer = ByteArray(16 * 1024)
            val out = ByteArrayOutputStream()
            var total = 0L
            while (true) {
                val read = input.read(buffer)
                if (read <= 0) break
                total += read
                out.write(buffer, 0, read)
                if (total > maxBytes) {
                    break
                }
            }
            out.toByteArray()
        }
    }
}
