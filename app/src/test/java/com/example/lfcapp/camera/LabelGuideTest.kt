package com.example.lfcapp.camera

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LabelGuideTest {

    private val full = NormalizedRect(0f, 0f, 1f, 1f)

    // Upright top-left quarter of the preview.
    private val topLeftQuarter = NormalizedRect(0f, 0f, 0.5f, 0.5f)

    private fun crop(
        width: Int,
        height: Int,
        rotation: Int,
        guide: NormalizedRect,
        sensorCrop: PixelRect = PixelRect(0, 0, width, height),
        aspect: Float = 3f / 4f,
    ) = LabelGuide.cropInBuffer(width, height, sensorCrop, rotation, aspect, guide)

    @Test
    fun `no rotation maps guide directly`() {
        assertEquals(PixelRect(0, 0, 150, 200), crop(300, 400, 0, topLeftQuarter))
    }

    @Test
    fun `rotation 90 maps upright top-left to buffer bottom-left`() {
        // Landscape 400x300 buffer rotated 90 deg clockwise becomes a 300x400 upright photo.
        assertEquals(PixelRect(0, 150, 200, 300), crop(400, 300, 90, topLeftQuarter))
    }

    @Test
    fun `rotation 180 maps upright top-left to buffer bottom-right`() {
        assertEquals(PixelRect(150, 200, 300, 400), crop(300, 400, 180, topLeftQuarter))
    }

    @Test
    fun `rotation 270 maps upright top-left to buffer top-right`() {
        assertEquals(PixelRect(200, 0, 400, 150), crop(400, 300, 270, topLeftQuarter))
    }

    @Test
    fun `negative rotation is normalised`() {
        assertEquals(crop(400, 300, 270, topLeftQuarter), crop(400, 300, -90, topLeftQuarter))
    }

    @Test
    fun `wider buffer is centre-cropped like FILL_CENTER`() {
        // 400x400 buffer shown in a 3:4 preview: only the middle 300 px of width are visible.
        assertEquals(PixelRect(50, 0, 350, 400), crop(400, 400, 0, full))
    }

    @Test
    fun `sideways wider buffer is centre-cropped in buffer orientation`() {
        // 600x300 buffer rotated 90 -> upright 300x600; a 3:4 preview keeps 400 of the 600 upright px.
        assertEquals(PixelRect(100, 0, 500, 300), crop(600, 300, 90, full))
    }

    @Test
    fun `sensor crop rect is respected`() {
        val sensorCrop = PixelRect(100, 100, 400, 500)
        assertEquals(PixelRect(100, 100, 250, 300), crop(1000, 1000, 0, topLeftQuarter, sensorCrop))
    }

    @Test
    fun `invalid sensor crop falls back to whole buffer`() {
        val outside = PixelRect(5000, 5000, 6000, 6000)
        assertEquals(PixelRect(0, 0, 150, 200), crop(300, 400, 0, topLeftQuarter, outside))
    }

    @Test
    fun `default guide on a typical 4000x3000 sideways frame`() {
        val result = LabelGuide.cropInBuffer(4000, 3000, PixelRect(0, 0, 4000, 3000), 90)
        assertTrue(result.left >= 0 && result.top >= 0 && result.right <= 4000 && result.bottom <= 3000)
        // Upright guide is 70% tall x 84% wide; in sideways buffer that is 70% of width x 84% of height.
        assertEquals(PixelRect(600, 240, 3400, 2760), result)
    }
}
