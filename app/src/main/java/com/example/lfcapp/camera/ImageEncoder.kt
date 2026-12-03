package com.example.lfcapp.camera

import android.graphics.Bitmap
import android.graphics.Matrix
import android.util.Base64
import androidx.core.graphics.scale
import java.io.ByteArrayOutputStream
import java.io.IOException
import javax.inject.Inject
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * Turns a captured camera frame into the Base64 JPEG string sent to the
 * image-processing API. CPU-heavy: call it off the main thread.
 */
class ImageEncoder @Inject constructor() {

    /**
     * Returns an upright, size-capped copy of the part of a raw camera frame inside the
     * [LabelGuide] frame, ready to show and upload. Cropping, rotation and scaling happen in a
     * single bitmap allocation, so no intermediate full-resolution copy is created.
     *
     * @param sensorCrop the ImageProxy crop rect, in [frame] pixel coordinates.
     */
    fun prepare(frame: Bitmap, rotationDegrees: Int, sensorCrop: PixelRect): Bitmap {
        val crop = LabelGuide.cropInBuffer(frame.width, frame.height, sensorCrop, rotationDegrees)
        val factor = minOf(1f, MAX_DIMENSION_PX.toFloat() / max(crop.width, crop.height))
        // CameraX delivers frames in sensor orientation; rotating makes the uploaded image match
        // what the user saw in the preview.
        val matrix = Matrix().apply {
            postScale(factor, factor)
            postRotate(rotationDegrees.toFloat())
        }
        return Bitmap.createBitmap(frame, crop.left, crop.top, crop.width, crop.height, matrix, true)
    }

    /**
     * Keeps the color crop at its prepared resolution if a moderate JPEG fits the upload budget.
     * Never upscales a small capture or silently sacrifices more detail to squeeze in a busy scene.
     */
    fun toBase64Jpeg(photo: Bitmap): String {
        var target = max(photo.width, photo.height)
        while (true) {
            // Always resample the original crop, not a previously downsampled bitmap.
            val bitmap = photo.scaleDown(target)
            try {
                for (quality in JPEG_QUALITIES) {
                    val jpeg = bitmap.toJpeg(quality)
                    if (base64Length(jpeg.size) <= MAX_UPLOAD_CHARS) {
                        return Base64.encodeToString(jpeg, Base64.NO_WRAP)
                    }
                }
            } finally {
                if (bitmap !== photo) bitmap.recycle()
            }
            if (target <= MIN_DIMENSION_PX) {
                throw IOException("Retake closer to the label to fit the upload size limit.")
            }
            target = max(MIN_DIMENSION_PX, (target * SCALE_STEP).toInt())
        }
    }

    private fun Bitmap.toJpeg(quality: Int): ByteArray =
        ByteArrayOutputStream().use { stream ->
            if (!compress(Bitmap.CompressFormat.JPEG, quality, stream)) {
                throw IOException("JPEG encoding failed. Please retake the photo.")
            }
            stream.toByteArray()
        }

    // Base64 turns every 3 bytes into 4 characters (with padding).
    private fun base64Length(byteCount: Int): Int = (byteCount + 2) / 3 * 4

    // Full-resolution photos are several MB once Base64-encoded; capping the longest side keeps
    // uploads reasonable while leaving small label text large enough for Azure Vision OCR.
    private fun Bitmap.scaleDown(maxDimension: Int): Bitmap {
        val longestSide = max(width, height)
        if (longestSide <= maxDimension) return this
        val factor = maxDimension.toFloat() / longestSide
        return scale(
            (width * factor).roundToInt().coerceAtLeast(1),
            (height * factor).roundToInt().coerceAtLeast(1),
        )
    }

    private companion object {
        const val MAX_DIMENSION_PX = 3072
        const val MAX_UPLOAD_CHARS = 1536 * 1024
        val JPEG_QUALITIES = intArrayOf(88, 82)
        const val MIN_DIMENSION_PX = 2048
        const val SCALE_STEP = 0.9f
    }
}
