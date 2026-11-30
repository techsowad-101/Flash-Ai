package com.flash.assistant.core.attachments

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.provider.OpenableColumns
import androidx.compose.runtime.Immutable
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.UUID

@Immutable
data class ChatAttachment(
    val id: String = UUID.randomUUID().toString(),
    val name: String,
    val mimeType: String,
    val localPath: String,
    val isImage: Boolean,
    val sizeBytes: Long
)

object AttachmentHelper {
    const val MAX_ATTACHMENT_BYTES = 18L * 1024L * 1024L // Keep safely under 20MB inline AI limit
    private const val MAX_IMAGE_DIMENSION = 2048
    private const val ATTACHMENTS_DIR = "attachments"
    private const val CAMERA_DIR = "camera"

    fun createCameraOutputUri(context: Context): Pair<Uri, File> {
        val dir = File(context.cacheDir, CAMERA_DIR).apply { mkdirs() }
        val file = File(dir, "flash_photo_${System.currentTimeMillis()}.jpg")
        val authority = "${context.packageName}.fileprovider"
        val uri = FileProvider.getUriForFile(context, authority, file)
        return uri to file
    }

    suspend fun importFromUri(context: Context, uri: Uri): Result<ChatAttachment> = withContext(Dispatchers.IO) {
        try {
            val resolver = context.contentResolver
            var displayName = "attachment"
            var reportedSize = -1L

            resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE), null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    val sizeIdx = cursor.getColumnIndex(OpenableColumns.SIZE)
                    if (nameIdx >= 0) {
                        cursor.getString(nameIdx)?.takeIf { it.isNotBlank() }?.let { displayName = it }
                    }
                    if (sizeIdx >= 0 && !cursor.isNull(sizeIdx)) {
                        reportedSize = cursor.getLong(sizeIdx)
                    }
                }
            }

            val detectedMime = resolver.getType(uri) ?: inferMimeType(displayName)
            val isImg = detectedMime.startsWith("image/", ignoreCase = true)

            if (!isImg && reportedSize > MAX_ATTACHMENT_BYTES) {
                return@withContext Result.failure(
                    IllegalArgumentException("File exceeds 18 MB limit (${formatFileSize(reportedSize)}).")
                )
            }

            val outDir = File(context.filesDir, ATTACHMENTS_DIR).apply { mkdirs() }
            val safeName = displayName.replace(Regex("[^a-zA-Z0-9._-]"), "_")
            val id = UUID.randomUUID().toString()

            if (isImg) {
                val rawBytes = resolver.openInputStream(uri)?.use { it.readBytes() }
                    ?: return@withContext Result.failure(IllegalStateException("Could not read selected image."))

                val compressed = compressImageBytes(rawBytes)
                    ?: return@withContext Result.failure(IllegalStateException("Unsupported or corrupted image file."))

                if (compressed.size > MAX_ATTACHMENT_BYTES) {
                    return@withContext Result.failure(IllegalArgumentException("Image exceeds 18 MB limit."))
                }

                val targetFile = File(outDir, "${id}_${safeName.substringBeforeLast('.')}.jpg")
                targetFile.writeBytes(compressed)

                Result.success(
                    ChatAttachment(
                        id = id,
                        name = displayName,
                        mimeType = "image/jpeg",
                        localPath = targetFile.absolutePath,
                        isImage = true,
                        sizeBytes = targetFile.length()
                    )
                )
            } else {
                if (!isSupportedDocument(detectedMime, displayName)) {
                    return@withContext Result.failure(
                        IllegalArgumentException("Unsupported file type ($detectedMime). Use PDF, TXT, Markdown, CSV, JSON, or code files.")
                    )
                }

                val bytes = resolver.openInputStream(uri)?.use { stream ->
                    val buffer = ByteArrayOutputStream()
                    val chunk = ByteArray(16 * 1024)
                    var total = 0L
                    while (true) {
                        val read = stream.read(chunk)
                        if (read <= 0) break
                        total += read
                        if (total > MAX_ATTACHMENT_BYTES) {
                            return@withContext Result.failure(
                                IllegalArgumentException("Document exceeds the 18 MB attachment limit.")
                            )
                        }
                        buffer.write(chunk, 0, read)
                    }
                    buffer.toByteArray()
                } ?: return@withContext Result.failure(IllegalStateException("Could not read document."))

                val targetFile = File(outDir, "${id}_$safeName")
                targetFile.writeBytes(bytes)

                Result.success(
                    ChatAttachment(
                        id = id,
                        name = displayName,
                        mimeType = detectedMime,
                        localPath = targetFile.absolutePath,
                        isImage = false,
                        sizeBytes = targetFile.length()
                    )
                )
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun importCameraFile(context: Context, tempFile: File): Result<ChatAttachment> = withContext(Dispatchers.IO) {
        try {
            if (!tempFile.exists() || tempFile.length() == 0L) {
                return@withContext Result.failure(IllegalStateException("Camera photo was empty or cancelled."))
            }
            val rawBytes = tempFile.readBytes()
            val compressed = compressImageBytes(rawBytes) ?: rawBytes
            val outDir = File(context.filesDir, ATTACHMENTS_DIR).apply { mkdirs() }
            val id = UUID.randomUUID().toString()
            val targetFile = File(outDir, "${id}_camera.jpg")
            targetFile.writeBytes(compressed)
            tempFile.delete()

            Result.success(
                ChatAttachment(
                    id = id,
                    name = "Camera Photo.jpg",
                    mimeType = "image/jpeg",
                    localPath = targetFile.absolutePath,
                    isImage = true,
                    sizeBytes = targetFile.length()
                )
            )
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun decodeBitmapForAi(localPath: String): Bitmap? {
        val file = File(localPath)
        if (!file.exists()) return null
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(localPath, bounds)
        val sample = computeInSampleSize(bounds.outWidth, bounds.outHeight, MAX_IMAGE_DIMENSION, MAX_IMAGE_DIMENSION)
        val opts = BitmapFactory.Options().apply { inSampleSize = sample }
        return BitmapFactory.decodeFile(localPath, opts)
    }

    fun readBytes(localPath: String): ByteArray? {
        val file = File(localPath)
        return if (file.exists() && file.length() <= MAX_ATTACHMENT_BYTES) file.readBytes() else null
    }

    fun readTextContent(localPath: String, maxChars: Int = 120_000): String? {
        val file = File(localPath)
        if (!file.exists()) return null
        val text = file.readText(Charsets.UTF_8)
        return if (text.length > maxChars) {
            text.take(maxChars) + "\n\n[Truncated due to length]"
        } else {
            text
        }
    }

    fun isTextLikeDocument(mimeType: String, fileName: String): Boolean {
        val lowerMime = mimeType.lowercase()
        val lowerName = fileName.lowercase()
        return lowerMime.startsWith("text/") ||
            lowerMime == "application/json" ||
            lowerMime == "application/xml" ||
            lowerName.endsWith(".txt") ||
            lowerName.endsWith(".md") ||
            lowerName.endsWith(".csv") ||
            lowerName.endsWith(".json") ||
            lowerName.endsWith(".xml") ||
            lowerName.endsWith(".kt") ||
            lowerName.endsWith(".java") ||
            lowerName.endsWith(".py") ||
            lowerName.endsWith(".js") ||
            lowerName.endsWith(".ts") ||
            lowerName.endsWith(".html") ||
            lowerName.endsWith(".css") ||
            lowerName.endsWith(".yaml") ||
            lowerName.endsWith(".yml")
    }

    fun isSupportedDocument(mimeType: String, fileName: String): Boolean {
        val lowerMime = mimeType.lowercase()
        return lowerMime == "application/pdf" ||
            lowerMime.endsWith("+xml") ||
            isTextLikeDocument(lowerMime, fileName)
    }

    fun inferMimeType(fileName: String): String {
        val lower = fileName.lowercase()
        return when {
            lower.endsWith(".pdf") -> "application/pdf"
            lower.endsWith(".jpg") || lower.endsWith(".jpeg") -> "image/jpeg"
            lower.endsWith(".png") -> "image/png"
            lower.endsWith(".webp") -> "image/webp"
            lower.endsWith(".json") -> "application/json"
            lower.endsWith(".csv") -> "text/csv"
            lower.endsWith(".md") -> "text/markdown"
            lower.endsWith(".xml") -> "application/xml"
            else -> "text/plain"
        }
    }

    fun formatFileSize(bytes: Long): String {
        if (bytes < 1024L) return "$bytes B"
        val kb = bytes / 1024.0
        if (kb < 1024.0) return String.format(java.util.Locale.US, "%.1f KB", kb)
        val mb = kb / 1024.0
        return String.format(java.util.Locale.US, "%.1f MB", mb)
    }

    private fun compressImageBytes(rawBytes: ByteArray): ByteArray? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(rawBytes, 0, rawBytes.size, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null

        val sample = computeInSampleSize(bounds.outWidth, bounds.outHeight, MAX_IMAGE_DIMENSION, MAX_IMAGE_DIMENSION)
        val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sample }
        val decoded = BitmapFactory.decodeByteArray(rawBytes, 0, rawBytes.size, decodeOpts) ?: return null

        val scaled = scaleDownIfNeeded(decoded, MAX_IMAGE_DIMENSION)
        val out = ByteArrayOutputStream()
        scaled.compress(Bitmap.CompressFormat.JPEG, 88, out)
        if (scaled !== decoded) scaled.recycle()
        decoded.recycle()
        return out.toByteArray()
    }

    private fun computeInSampleSize(width: Int, height: Int, reqWidth: Int, reqHeight: Int): Int {
        var inSampleSize = 1
        if (height > reqHeight || width > reqWidth) {
            val halfHeight = height / 2
            val halfWidth = width / 2
            while ((halfHeight / inSampleSize) >= reqHeight && (halfWidth / inSampleSize) >= reqWidth) {
                inSampleSize *= 2
            }
        }
        return inSampleSize
    }

    private fun scaleDownIfNeeded(bitmap: Bitmap, maxDim: Int): Bitmap {
        val w = bitmap.width
        val h = bitmap.height
        if (w <= maxDim && h <= maxDim) return bitmap
        val ratio = minOf(maxDim.toFloat() / w, maxDim.toFloat() / h)
        return Bitmap.createScaledBitmap(bitmap, (w * ratio).toInt().coerceAtLeast(1), (h * ratio).toInt().coerceAtLeast(1), true)
    }
}
