package com.example.lfcapp.camera

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.util.Base64
import androidx.test.ext.junit.runners.AndroidJUnit4
import java.io.IOException
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ImageEncoderTest {
    private val encoder = ImageEncoder()

    @Test
    fun smallColorCaptureIsNotUpscaledOrConvertedToGrayscale() {
        val source = Bitmap.createBitmap(640, 480, Bitmap.Config.ARGB_8888)
        source.eraseColor(Color.MAGENTA)
        val crop = encoder.prepare(source, 90, PixelRect(0, 0, 640, 480))
        val decoded = uploadedJpeg(crop)
        assertEquals(crop.width, decoded.width)
        assertEquals(crop.height, decoded.height)
        val pixel = decoded.getPixel(decoded.width / 2, decoded.height / 2)
        assertTrue(Color.red(pixel) > 200 && Color.blue(pixel) > 200 && Color.green(pixel) < 40)
    }

    @Test
    fun busyCropIsReducedOnlyWithinResolutionAndSizeLimits() {
        val crop = noiseBitmap(3000, 700)
        val decoded = uploadedJpeg(crop)
        assertTrue(decoded.width in 2048 until crop.width)
        assertEquals(crop.height * decoded.width.toDouble() / crop.width, decoded.height.toDouble(), 1.0)
        assertFalse(crop.isRecycled)
    }

    @Test(expected = IOException::class)
    fun oversizedCropAtResolutionFloorIsNotUploaded() {
        encoder.toBase64Jpeg(noiseBitmap(2048, 2048))
    }

    private fun uploadedJpeg(crop: Bitmap): Bitmap {
        val encoded = encoder.toBase64Jpeg(crop)
        assertTrue(encoded.length <= 1536 * 1024)
        val bytes = Base64.decode(encoded, Base64.NO_WRAP)
        assertEquals(0xff.toByte(), bytes[0])
        assertEquals(0xd8.toByte(), bytes[1])
        return BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
    }

    private fun noiseBitmap(width: Int, height: Int): Bitmap {
        val source = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val random = Random(21)
        val row = IntArray(width)
        repeat(height) { y ->
            for (x in row.indices) row[x] = random.nextInt() or Color.BLACK
            source.setPixels(row, 0, width, 0, y, width, 1)
        }
        return source
    }
}
