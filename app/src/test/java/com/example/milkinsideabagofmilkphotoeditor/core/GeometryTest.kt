package com.example.milkinsideabagofmilkphotoeditor.core

import com.example.milkinsideabagofmilkphotoeditor.core.image.ImageLoader
import com.example.milkinsideabagofmilkphotoeditor.core.render.FitRect
import com.example.milkinsideabagofmilkphotoeditor.core.render.ZoomTransform
import com.example.milkinsideabagofmilkphotoeditor.filters.library.MilkPipeline
import com.example.milkinsideabagofmilkphotoeditor.filters.library.MilkInsideFilter
import org.junit.Assert.assertEquals
import org.junit.Test

class GeometryTest {

    @Test
    fun containLandscapeInPortraitBox() {
        val r = FitRect.contain(4000, 3000, 1000, 2000)
        assertEquals(FitRect(0, 625, 1000, 750), r)
    }

    @Test
    fun containEmptyInputs() {
        assertEquals(FitRect.Empty, FitRect.contain(0, 10, 100, 100))
    }

    @Test
    fun zoomKeepsFocusPointUnderFingers() {
        val fit = FitRect.contain(4000, 3000, 1000, 2000) // (0, 625, 1000, 750)
        val z = ZoomTransform.Identity.transformed(fit, 1000, 2000, 2f, 250f, 1000f)
        assertEquals(2f, z.scale, 1e-4f)
        val r = z.apply(fit)
        // The photo point at screen (250, 1000) is still there after zooming.
        val u = (250f - fit.left) / fit.width
        assertEquals(250f, r.left + u * r.width, 1f)
        assertEquals(1000f, r.top + 0.5f * r.height, 1f)
    }

    @Test
    fun zoomClampsToEdgesAndLimits() {
        val fit = FitRect.contain(4000, 3000, 1000, 2000)
        val z = ZoomTransform(2f, 5000f, 5000f).clamped(fit, 1000, 2000)
        val r = z.apply(fit)
        // Wider than the box: left edge pinned at 0. Shorter than the box: centred.
        assertEquals(0, r.left)
        assertEquals(0f, z.offsetY, 1e-4f)
        assertEquals(ZoomTransform.Identity, ZoomTransform(0.5f).clamped(fit, 1000, 2000))
        val max = ZoomTransform.Identity.transformed(fit, 1000, 2000, 100f, 500f, 1000f)
        assertEquals(ZoomTransform.MAX_SCALE, max.scale, 1e-4f)
    }

    @Test
    fun sampleSizeKeepsLongSideAboveTarget() {
        assertEquals(1, ImageLoader.sampleSize(4000, 4096))
        assertEquals(2, ImageLoader.sampleSize(8192, 4096))
        assertEquals(2, ImageLoader.sampleSize(12000, 4096))
        assertEquals(4, ImageLoader.sampleSize(4096, 1024))
    }

    @Test
    fun paramFormatting() {
        val pixel = MilkInsideFilter.param(MilkPipeline.Ids.PIXEL_SIZE)!!
        assertEquals("Off", pixel.format(0f))
        val contrast = MilkInsideFilter.param(MilkPipeline.Ids.CONTRAST)!!
        assertEquals("+35", contrast.format(0.35f))
    }
}
