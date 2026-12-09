package com.example.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Build
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import kotlin.math.max
import kotlin.math.min

class ProfileAvatarStore(private val appContext: Context) {

    private fun avatarFileFor(userId: String): File {
        val dir = File(appContext.filesDir, "avatars")
        if (!dir.exists()) {
            dir.mkdirs()
        }
        val safeId = userId.replace(Regex("[^a-zA-Z0-9_\\-]"), "_")
        return File(dir, "avatar_$safeId.jpg")
    }

    suspend fun loadAvatar(userId: String): ImageBitmap? = withContext(Dispatchers.IO) {
        val file = avatarFileFor(userId)
        if (!file.exists()) return@withContext null
        runCatching {
            BitmapFactory.decodeFile(file.absolutePath)?.asImageBitmap()
        }.getOrNull()
    }

    suspend fun saveAvatarFromUri(uri: Uri, userId: String): Result<ImageBitmap> =
        withContext(Dispatchers.IO) {
            runCatching {
                val decoded = decodeDownsampledBitmap(uri)
                    ?: error("Could not read selected image.")
                val cropped = centerCropSquare(decoded)
                val scaled = if (cropped.width != TARGET_SIZE_PX || cropped.height != TARGET_SIZE_PX) {
                    Bitmap.createScaledBitmap(cropped, TARGET_SIZE_PX, TARGET_SIZE_PX, true)
                } else {
                    cropped
                }
                val file = avatarFileFor(userId)
                FileOutputStream(file).use { out ->
                    scaled.compress(Bitmap.CompressFormat.JPEG, 90, out)
                }
                if (scaled !== cropped && !cropped.isRecycled) cropped.recycle()
                if (cropped !== decoded && !decoded.isRecycled) decoded.recycle()
                scaled.asImageBitmap()
            }
        }

    suspend fun clearAvatar(userId: String): Boolean = withContext(Dispatchers.IO) {
        val file = avatarFileFor(userId)
        if (file.exists()) file.delete() else false
    }

    private fun micThemeFileFor(roomId: String): File {
        val dir = File(appContext.filesDir, "mic_themes")
        if (!dir.exists()) {
            dir.mkdirs()
        }
        val safeId = roomId.ifBlank { "default" }.replace(Regex("[^a-zA-Z0-9_\\-]"), "_")
        return File(dir, "theme_$safeId.jpg")
    }

    suspend fun loadMicThemeBackground(roomId: String): ImageBitmap? = withContext(Dispatchers.IO) {
        val file = micThemeFileFor(roomId)
        if (!file.exists()) return@withContext null
        runCatching {
            BitmapFactory.decodeFile(file.absolutePath)?.asImageBitmap()
        }.getOrNull()
    }

    suspend fun saveMicThemeFromUri(uri: Uri, roomId: String): Result<ImageBitmap> =
        withContext(Dispatchers.IO) {
            runCatching {
                val decoded = decodeDownsampledBitmap(uri)
                    ?: error("Could not read selected theme image.")
                val file = micThemeFileFor(roomId)
                FileOutputStream(file).use { out ->
                    decoded.compress(Bitmap.CompressFormat.JPEG, 88, out)
                }
                decoded.asImageBitmap()
            }
        }

    suspend fun clearMicThemeBackground(roomId: String): Boolean = withContext(Dispatchers.IO) {
        val file = micThemeFileFor(roomId)
        if (file.exists()) file.delete() else false
    }

    private fun decodeDownsampledBitmap(uri: Uri): Bitmap? {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val source = ImageDecoder.createSource(appContext.contentResolver, uri)
            return ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
                decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                val width = info.size.width
                val height = info.size.height
                val minDim = min(width, height).coerceAtLeast(1)
                if (minDim > MAX_DECODE_PX) {
                    val scale = MAX_DECODE_PX.toFloat() / minDim.toFloat()
                    decoder.setTargetSize(
                        (width * scale).toInt().coerceAtLeast(1),
                        (height * scale).toInt().coerceAtLeast(1)
                    )
                }
            }
        }
        val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        appContext.contentResolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, boundsOpts)
        }
        val sampleSize = calculateInSampleSize(boundsOpts.outWidth, boundsOpts.outHeight, MAX_DECODE_PX)
        val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
        return appContext.contentResolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, decodeOpts)
        }
    }

    private fun centerCropSquare(bitmap: Bitmap): Bitmap {
        val size = min(bitmap.width, bitmap.height)
        val xOffset = max(0, (bitmap.width - size) / 2)
        val yOffset = max(0, (bitmap.height - size) / 2)
        return if (xOffset == 0 && yOffset == 0 && bitmap.width == bitmap.height) {
            bitmap
        } else {
            Bitmap.createBitmap(bitmap, xOffset, yOffset, size, size)
        }
    }

    private fun calculateInSampleSize(width: Int, height: Int, reqMinSize: Int): Int {
        var inSampleSize = 1
        if (width > reqMinSize && height > reqMinSize) {
            val halfW = width / 2
            val halfH = height / 2
            while ((halfW / inSampleSize) >= reqMinSize && (halfH / inSampleSize) >= reqMinSize) {
                inSampleSize *= 2
            }
        }
        return inSampleSize
    }

    private companion object {
        const val MAX_DECODE_PX = 512
        const val TARGET_SIZE_PX = 320
    }
}
