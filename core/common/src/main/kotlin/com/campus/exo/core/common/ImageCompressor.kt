package com.campus.exo.core.common

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Build
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.InputStream
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * Downscales local image URIs so their longest edge is at most [DEFAULT_MAX_DIMENSION_PX]
 * and compresses them to WebP bytes prior to Supabase Storage upload.
 */
@Singleton
class ImageCompressor private constructor(
    private val context: Context,
    private val ioDispatcher: CoroutineDispatcher,
) {
    @Inject
    constructor(@ApplicationContext context: Context) : this(context, Dispatchers.IO)

    suspend fun compressToWebp(
        uriString: String,
        maxDimensionPx: Int = DEFAULT_MAX_DIMENSION_PX,
        quality: Int = DEFAULT_QUALITY,
    ): ByteArray = compressToWebp(
        uri = Uri.parse(uriString),
        maxDimensionPx = maxDimensionPx,
        quality = quality,
    )

    suspend fun compressToWebp(
        uri: Uri,
        maxDimensionPx: Int = DEFAULT_MAX_DIMENSION_PX,
        quality: Int = DEFAULT_QUALITY,
    ): ByteArray = withContext(ioDispatcher) {
        require(maxDimensionPx > 0) { "maxDimensionPx must be positive" }
        require(quality in 1..100) { "quality must be in 1..100" }

        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        openStream(uri).use { stream ->
            BitmapFactory.decodeStream(stream, null, bounds)
        }
        val srcWidth = bounds.outWidth
        val srcHeight = bounds.outHeight
        if (srcWidth <= 0 || srcHeight <= 0) {
            throw IllegalArgumentException("Unable to decode image bounds for $uri")
        }

        val sampleSize = calculateInSampleSize(srcWidth, srcHeight, maxDimensionPx)
        val decodeOptions = BitmapFactory.Options().apply {
            inSampleSize = sampleSize
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        val decoded = openStream(uri).use { stream ->
            BitmapFactory.decodeStream(stream, null, decodeOptions)
        } ?: throw IllegalArgumentException("Unable to decode image bitmap for $uri")

        var scaled: Bitmap? = null
        try {
            val maxEdge = max(decoded.width, decoded.height)
            val targetBitmap = if (maxEdge > maxDimensionPx) {
                val scale = maxDimensionPx.toFloat() / maxEdge.toFloat()
                val targetWidth = (decoded.width * scale).roundToInt().coerceAtLeast(1)
                val targetHeight = (decoded.height * scale).roundToInt().coerceAtLeast(1)
                Bitmap.createScaledBitmap(decoded, targetWidth, targetHeight, true).also {
                    scaled = it
                }
            } else {
                decoded
            }

            val format = selectWebpFormat(Build.VERSION.SDK_INT)

            val output = ByteArrayOutputStream()
            val ok = targetBitmap.compress(format, quality, output)
            check(ok) { "Failed to compress bitmap to WebP for $uri" }
            output.toByteArray()
        } finally {
            if (scaled != null && scaled !== decoded && !scaled!!.isRecycled) {
                scaled!!.recycle()
            }
            if (!decoded.isRecycled) {
                decoded.recycle()
            }
        }
    }

    private fun openStream(uri: Uri): InputStream {
        val stream = when (uri.scheme) {
            "file" -> uri.path?.let { path ->
                val file = File(path)
                if (file.exists()) FileInputStream(file) else null
            }
            else -> context.contentResolver.openInputStream(uri)
        } ?: runCatching { context.contentResolver.openInputStream(uri) }.getOrNull()

        return stream ?: throw IllegalArgumentException("Cannot open input stream for $uri")
    }

    private fun calculateInSampleSize(width: Int, height: Int, maxDimensionPx: Int): Int {
        var inSampleSize = 1
        var longestEdge = max(width, height)
        while (longestEdge / 2 >= maxDimensionPx) {
            inSampleSize *= 2
            longestEdge /= 2
        }
        return inSampleSize
    }

    internal fun selectWebpFormat(sdkInt: Int): Bitmap.CompressFormat =
        if (sdkInt >= Build.VERSION_CODES.R) {
            Bitmap.CompressFormat.WEBP_LOSSY
        } else {
            @Suppress("DEPRECATION")
            Bitmap.CompressFormat.WEBP
        }

    companion object {
        const val DEFAULT_MAX_DIMENSION_PX = 1280
        const val DEFAULT_QUALITY = 82
    }
}
