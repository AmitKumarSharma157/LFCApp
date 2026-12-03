package com.example.lfcapp.camera

import kotlin.math.roundToInt

/** Rectangle in normalised coordinates: 0..1 on each axis, origin top-left. */
data class NormalizedRect(val left: Float, val top: Float, val right: Float, val bottom: Float)

/** Rectangle in pixel coordinates; [right] and [bottom] are exclusive. */
data class PixelRect(val left: Int, val top: Int, val right: Int, val bottom: Int) {
    val width: Int get() = right - left
    val height: Int get() = bottom - top
}

/**
 * The on-screen frame the user fits the label into. Only the photo area inside this frame is
 * uploaded, so surrounding text (screens, other stickers, signs) can't be picked up by OCR.
 */
object LabelGuide {
    /** Width / height of the camera preview and photo area on screen. */
    const val PREVIEW_ASPECT_RATIO = 3f / 4f

    /** Guide frame, relative to the visible preview. */
    val frame = NormalizedRect(left = 0.08f, top = 0.15f, right = 0.92f, bottom = 0.85f)

    /**
     * Maps [guide] (relative to the upright, on-screen preview) to a pixel rectangle in the raw,
     * unrotated camera buffer.
     *
     * 1. Clamps [sensorCrop] (the ImageProxy crop rect) to the buffer.
     * 2. Centre-crops that to [previewAspectRatio], mirroring PreviewView's FILL_CENTER, so the
     *    region matches what the user actually saw (a no-op if CameraX already applied a viewport).
     * 3. Rotates [guide] back into buffer orientation and scales it to that visible region.
     */
    fun cropInBuffer(
        bufferWidth: Int,
        bufferHeight: Int,
        sensorCrop: PixelRect,
        rotationDegrees: Int,
        previewAspectRatio: Float = PREVIEW_ASPECT_RATIO,
        guide: NormalizedRect = frame,
    ): PixelRect {
        val rotation = ((rotationDegrees % 360) + 360) % 360
        require(rotation % 90 == 0) { "Unsupported rotation: $rotationDegrees" }
        val sideways = rotation == 90 || rotation == 270

        val region = sensorCrop.clampTo(bufferWidth, bufferHeight)
            ?: PixelRect(0, 0, bufferWidth, bufferHeight)
        val visible = region.centerCrop(if (sideways) 1f / previewAspectRatio else previewAspectRatio)
        val inBuffer = guide.rotateBack(rotation)

        return PixelRect(
            left = visible.left + (inBuffer.left * visible.width).roundToInt(),
            top = visible.top + (inBuffer.top * visible.height).roundToInt(),
            right = visible.left + (inBuffer.right * visible.width).roundToInt(),
            bottom = visible.top + (inBuffer.bottom * visible.height).roundToInt(),
        ).clampTo(bufferWidth, bufferHeight) ?: visible
    }

    // Inverse of rotating the buffer clockwise by [rotation] to make it upright.
    private fun NormalizedRect.rotateBack(rotation: Int): NormalizedRect = when (rotation) {
        90 -> NormalizedRect(top, 1 - right, bottom, 1 - left)
        180 -> NormalizedRect(1 - right, 1 - bottom, 1 - left, 1 - top)
        270 -> NormalizedRect(1 - bottom, left, 1 - top, right)
        else -> this
    }

    private fun PixelRect.centerCrop(aspectRatio: Float): PixelRect {
        if (width <= 0 || height <= 0) return this
        return if (width.toFloat() / height > aspectRatio) {
            val newWidth = (height * aspectRatio).roundToInt().coerceIn(1, width)
            val l = left + (width - newWidth) / 2
            PixelRect(l, top, l + newWidth, bottom)
        } else {
            val newHeight = (width / aspectRatio).roundToInt().coerceIn(1, height)
            val t = top + (height - newHeight) / 2
            PixelRect(left, t, right, t + newHeight)
        }
    }

    // Returns null when nothing usable is left inside the buffer.
    private fun PixelRect.clampTo(width: Int, height: Int): PixelRect? {
        val clamped = PixelRect(
            left.coerceIn(0, width), top.coerceIn(0, height),
            right.coerceIn(0, width), bottom.coerceIn(0, height),
        )
        return clamped.takeIf { it.width > 0 && it.height > 0 }
    }
}
