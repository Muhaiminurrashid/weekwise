package com.weekwise.app.data.preferences

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Build
import android.provider.OpenableColumns
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class CustomBackgroundStorage @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private val mutex = Mutex()

    private val backgroundsDir: File
        get() = File(context.filesDir, "backgrounds")

    fun resolveFile(fileName: String?): File? {
        if (fileName.isNullOrBlank()) return null
        val file = File(backgroundsDir, fileName)
        return file.takeIf { it.exists() && it.isFile }
    }

    suspend fun replaceFromUri(
        uri: Uri,
        onCommit: suspend (String) -> Unit
    ): Result<String> = mutex.withLock {
        withContext(Dispatchers.IO) {
            var targetFile: File? = null
            try {
                val resolver = context.contentResolver
                val mimeType = resolver.getType(uri)?.lowercase()
                val displayName = resolver.queryDisplayName(uri) ?: uri.lastPathSegment
                val extension = resolveExtension(mimeType, displayName)
                    ?: error("Unsupported image format. Please choose a PNG, GIF, JPG, or WebP file.")

                val dir = backgroundsDir.apply { if (!exists()) mkdirs() }
                val candidate = File(dir, "bg_${System.currentTimeMillis()}_${System.nanoTime()}.$extension")
                targetFile = candidate

                val input = resolver.openInputStream(uri)
                    ?: error("Could not read the selected file.")

                var totalBytes = 0L
                input.use { src ->
                    FileOutputStream(candidate).use { dst ->
                        val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
                        while (true) {
                            val read = src.read(buffer)
                            if (read <= 0) break
                            totalBytes += read
                            if (totalBytes > MAX_BACKGROUND_BYTES) {
                                error("File is too large. Please choose an image or GIF under 20 MB.")
                            }
                            dst.write(buffer, 0, read)
                        }
                        dst.flush()
                    }
                }

                if (totalBytes == 0L) {
                    error("Selected file is empty.")
                }

                validateImageFile(candidate, extension)
                if (extension != "gif") {
                    downscaleIfNeeded(candidate, extension)
                }

                // Commit preference first so the app never points to an already-deleted old file
                // if commit fails, and only delete old files after commit succeeds.
                onCommit(candidate.name)

                dir.listFiles()?.forEach { existing ->
                    if (existing.name != candidate.name) {
                        existing.delete()
                    }
                }

                Result.success(candidate.name)
            } catch (ce: CancellationException) {
                targetFile?.delete()
                throw ce
            } catch (t: Throwable) {
                targetFile?.delete()
                Result.failure(t)
            }
        }
    }

    suspend fun clearAll() = mutex.withLock {
        withContext(Dispatchers.IO) {
            val dir = backgroundsDir
            if (dir.exists()) {
                dir.listFiles()?.forEach { it.delete() }
            }
        }
    }

    private fun validateImageFile(file: File, extension: String) {
        if (extension == "gif" && !hasValidGifHeader(file)) {
            error("Selected GIF file appears to be invalid or corrupted.")
        }
        val options = BitmapFactory.Options().apply {
            inJustDecodeBounds = true
        }
        BitmapFactory.decodeFile(file.absolutePath, options)
        val width = options.outWidth
        val height = options.outHeight
        if (width <= 0 || height <= 0) {
            error("Selected file could not be decoded as a valid image.")
        }
        if (width > MAX_IMAGE_DIMENSION || height > MAX_IMAGE_DIMENSION) {
            error("Image dimensions are too large (max ${MAX_IMAGE_DIMENSION}x${MAX_IMAGE_DIMENSION}px).")
        }
    }

    private fun hasValidGifHeader(file: File): Boolean {
        val header = ByteArray(6)
        val read = FileInputStream(file).use { it.read(header) }
        if (read < 6) return false
        val signature = String(header, Charsets.US_ASCII)
        return signature == "GIF87a" || signature == "GIF89a"
    }

    internal fun resolveExtension(mimeType: String?, displayName: String?): String? {
        return when (mimeType) {
            "image/png" -> "png"
            "image/gif" -> "gif"
            "image/jpeg", "image/jpg" -> "jpg"
            "image/webp" -> "webp"
            else -> {
                val ext = displayName?.substringAfterLast('.', "")?.lowercase()
                ext?.takeIf { it in SUPPORTED_EXTENSIONS }
            }
        }
    }

    private fun android.content.ContentResolver.queryDisplayName(uri: Uri): String? {
        return runCatching {
            query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (idx >= 0) cursor.getString(idx) else null
                } else {
                    null
                }
            }
        }.getOrNull()
    }

    private fun downscaleIfNeeded(file: File, extension: String) {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.absolutePath, bounds)
        val maxDim = maxOf(bounds.outWidth, bounds.outHeight)
        if (maxDim <= TARGET_MAX_DIMENSION) return

        var inSampleSize = 1
        while ((maxDim / inSampleSize) > TARGET_MAX_DIMENSION * 2) {
            inSampleSize *= 2
        }
        val decodeOpts = BitmapFactory.Options().apply { this.inSampleSize = inSampleSize }
        val decoded = BitmapFactory.decodeFile(file.absolutePath, decodeOpts) ?: return
        val scale = TARGET_MAX_DIMENSION.toFloat() / maxOf(decoded.width, decoded.height).toFloat()
        val finalBitmap = if (scale < 1f) {
            val w = (decoded.width * scale).toInt().coerceAtLeast(1)
            val h = (decoded.height * scale).toInt().coerceAtLeast(1)
            Bitmap.createScaledBitmap(decoded, w, h, true).also {
                if (it !== decoded) decoded.recycle()
            }
        } else {
            decoded
        }
        val compressFormat = when (extension) {
            "png" -> Bitmap.CompressFormat.PNG
            "webp" -> if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                Bitmap.CompressFormat.WEBP_LOSSY
            } else {
                @Suppress("DEPRECATION")
                Bitmap.CompressFormat.WEBP
            }
            else -> Bitmap.CompressFormat.JPEG
        }
        FileOutputStream(file).use { out ->
            finalBitmap.compress(compressFormat, 90, out)
            out.flush()
        }
        finalBitmap.recycle()
    }

    companion object {
        const val MAX_BACKGROUND_BYTES = 20L * 1024L * 1024L
        const val MAX_IMAGE_DIMENSION = 8192
        private const val TARGET_MAX_DIMENSION = 2160
        private val SUPPORTED_EXTENSIONS = setOf("png", "gif", "jpg", "jpeg", "webp")
    }
}
