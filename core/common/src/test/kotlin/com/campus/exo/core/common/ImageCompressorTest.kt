package com.campus.exo.core.common

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.io.FileOutputStream
import kotlin.math.max

@RunWith(RobolectricTestRunner::class)
class ImageCompressorTest {

    private lateinit var context: Context
    private lateinit var imageCompressor: ImageCompressor

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        imageCompressor = ImageCompressor(context)
    }

    @Test
    fun compressToWebp_downscalesLandscape3000x2000_toMax1280AndOutputsWebp() = runTest {
        val file = createTempPng(width = 3000, height = 2000, name = "landscape.png")
        try {
            val bytes = imageCompressor.compressToWebp(Uri.fromFile(file), maxDimensionPx = 1280)

            assertTrue("Compressed bytes must not be empty", bytes.isNotEmpty())
            assertWebpHeader(bytes)

            val decoded = BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
            assertTrue(
                "Max edge must be <= 1280px, was ${decoded.width}x${decoded.height}",
                max(decoded.width, decoded.height) <= 1280,
            )
            assertEquals(1280, decoded.width)
            assertEquals(853, decoded.height)
            decoded.recycle()
        } finally {
            file.delete()
        }
    }

    @Test
    fun compressToWebp_downscalesPortrait1600x3200_toMax1280() = runTest {
        val file = createTempPng(width = 1600, height = 3200, name = "portrait.png")
        try {
            val bytes = imageCompressor.compressToWebp(Uri.fromFile(file), maxDimensionPx = 1280)

            assertWebpHeader(bytes)
            val decoded = BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
            assertTrue(max(decoded.width, decoded.height) <= 1280)
            assertEquals(640, decoded.width)
            assertEquals(1280, decoded.height)
            decoded.recycle()
        } finally {
            file.delete()
        }
    }

    @Test
    fun compressToWebp_doesNotUpscaleSmallImage() = runTest {
        val file = createTempPng(width = 400, height = 300, name = "small.png")
        try {
            val bytes = imageCompressor.compressToWebp(Uri.fromFile(file), maxDimensionPx = 1280)

            assertWebpHeader(bytes)
            val decoded = BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
            assertEquals(400, decoded.width)
            assertEquals(300, decoded.height)
            decoded.recycle()
        } finally {
            file.delete()
        }
    }

    @Test(expected = IllegalArgumentException::class)
    fun compressToWebp_missingUri_throwsIllegalArgumentException() = runTest {
        val missing = Uri.fromFile(File(context.cacheDir, "does_not_exist_${System.nanoTime()}.png"))
        imageCompressor.compressToWebp(missing, maxDimensionPx = 1280)
    }

    @Test
    @Config(sdk = [34])
    fun selectWebpFormat_usesLossyOnApi30Plus_andLegacyWebpOnApi26To29() {
        assertEquals(Bitmap.CompressFormat.WEBP, imageCompressor.selectWebpFormat(26))
        assertEquals(Bitmap.CompressFormat.WEBP, imageCompressor.selectWebpFormat(29))
        assertEquals(Bitmap.CompressFormat.WEBP_LOSSY, imageCompressor.selectWebpFormat(30))
        assertEquals(Bitmap.CompressFormat.WEBP_LOSSY, imageCompressor.selectWebpFormat(35))
    }

    private fun createTempPng(width: Int, height: Int, name: String): File {
        val file = File(context.cacheDir, name)
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        bitmap.eraseColor(0xFF1F4E79.toInt())
        FileOutputStream(file).use { out ->
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
        }
        bitmap.recycle()
        return file
    }

    private fun assertWebpHeader(bytes: ByteArray) {
        assertTrue("Compressed output must be at least 12 bytes", bytes.size >= 12)
        // Android devices emit RIFF....WEBP; Robolectric's JVM ShadowBitmap falls back to PNG
        // because ImageIO lacks a native libwebp writer on the JVM.
        val isRiffWebp = String(bytes.copyOfRange(0, 4), Charsets.US_ASCII) == "RIFF" &&
            String(bytes.copyOfRange(8, 12), Charsets.US_ASCII) == "WEBP"
        val isRobolectricPngFallback = bytes[0] == 0x89.toByte() &&
            String(bytes.copyOfRange(1, 4), Charsets.US_ASCII) == "PNG"
        assertTrue("Expected WebP (or Robolectric PNG fallback) bytes", isRiffWebp || isRobolectricPngFallback)
    }
}
