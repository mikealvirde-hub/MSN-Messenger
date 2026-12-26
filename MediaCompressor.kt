package com.msnmessenger.app

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Build
import android.provider.OpenableColumns
import android.util.Base64
import java.io.ByteArrayOutputStream
import java.io.File
import kotlin.math.max
import kotlin.math.roundToInt

data class ProcessedMediaResult(
    val payload: String,
    val sizeKb: Int,
    val exceededCellularLimit: Boolean = false
)

object MediaCompressor {

    fun compressAvatar(context: Context, uri: Uri): String? {
        return try {
            val bitmap = decodeSampledBitmap(context, uri, 256) ?: return null
            val bytes = encodeToWebP(bitmap, 72)
            bitmap.recycle()
            Base64.encodeToString(bytes, Base64.NO_WRAP)
        } catch (_: Exception) {
            null
        }
    }

    fun compressChatImage(
        context: Context,
        uri: Uri,
        networkMode: NetworkMode
    ): ProcessedMediaResult? {
        val profile = NetworkMonitor.profileFor(networkMode)
        return try {
            val bitmap = decodeSampledBitmap(context, uri, profile.maxImageDimension) ?: return null
            val bytes = encodeToWebP(bitmap, profile.webpQuality)
            bitmap.recycle()

            val cacheFile = File(context.cacheDir, "img_${System.currentTimeMillis()}.webp")
            cacheFile.writeBytes(bytes)

            val sizeKb = max(1, (bytes.size / 1024.0).roundToInt())
            ProcessedMediaResult(
                payload = cacheFile.absolutePath,
                sizeKb = sizeKb
            )
        } catch (_: Exception) {
            null
        }
    }

    fun prepareChatVideo(
        context: Context,
        uri: Uri,
        networkMode: NetworkMode
    ): ProcessedMediaResult? {
        val profile = NetworkMonitor.profileFor(networkMode)
        return try {
            val rawSize = queryFileSize(context, uri)
            val cacheFile = File(context.cacheDir, "vid_${System.currentTimeMillis()}.mp4")
            context.contentResolver.openInputStream(uri)?.use { input ->
                cacheFile.outputStream().use { output ->
                    input.copyTo(output)
                }
            } ?: return null

            val finalBytes = if (rawSize > 0L) rawSize else cacheFile.length()
            val sizeKb = max(1, (finalBytes / 1024.0).roundToInt())
            val exceeded = (networkMode == NetworkMode.CELLULAR && finalBytes > profile.maxVideoBytes)

            ProcessedMediaResult(
                payload = cacheFile.absolutePath,
                sizeKb = sizeKb,
                exceededCellularLimit = exceeded
            )
        } catch (_: Exception) {
            null
        }
    }

    fun decodeBase64Bitmap(base64: String): Bitmap? {
        if (base64.isBlank()) return null
        return try {
            val bytes = Base64.decode(base64, Base64.DEFAULT)
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
        } catch (_: Exception) {
            null
        }
    }

    private fun decodeSampledBitmap(context: Context, uri: Uri, maxDim: Int): Bitmap? {
        val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.contentResolver.openInputStream(uri)?.use {
            BitmapFactory.decodeStream(it, null, boundsOpts)
        }
        val origW = boundsOpts.outWidth
        val origH = boundsOpts.outHeight
        if (origW <= 0 || origH <= 0) return null

        var inSampleSize = 1
        while (origW / inSampleSize > maxDim * 2 || origH / inSampleSize > maxDim * 2) {
            inSampleSize *= 2
        }

        val decodeOpts = BitmapFactory.Options().apply { this.inSampleSize = inSampleSize }
        val sampled = context.contentResolver.openInputStream(uri)?.use {
            BitmapFactory.decodeStream(it, null, decodeOpts)
        } ?: return null

        val largest = max(sampled.width, sampled.height)
        if (largest <= maxDim) return sampled

        val scale = maxDim.toFloat() / largest.toFloat()
        val targetW = max(1, (sampled.width * scale).roundToInt())
        val targetH = max(1, (sampled.height * scale).roundToInt())
        val scaled = Bitmap.createScaledBitmap(sampled, targetW, targetH, true)
        if (scaled != sampled) {
            sampled.recycle()
        }
        return scaled
    }

    private fun encodeToWebP(bitmap: Bitmap, quality: Int): ByteArray {
        val stream = ByteArrayOutputStream()
        val format = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            Bitmap.CompressFormat.WEBP_LOSSY
        } else {
            @Suppress("DEPRECATION")
            Bitmap.CompressFormat.WEBP
        }
        bitmap.compress(format, quality, stream)
        return stream.toByteArray()
    }

    private fun queryFileSize(context: Context, uri: Uri): Long {
        return try {
            context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
                val sizeIdx = cursor.getColumnIndex(OpenableColumns.SIZE)
                if (sizeIdx >= 0 && cursor.moveToFirst()) cursor.getLong(sizeIdx) else 0L
            } ?: 0L
        } catch (_: Exception) {
            0L
        }
    }
}
