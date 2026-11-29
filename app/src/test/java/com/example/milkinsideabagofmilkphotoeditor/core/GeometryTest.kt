package com.example.milkinsideabagofmilkphotoeditor.core

import com.example.milkinsideabagofmilkphotoeditor.core.image.ImageLoader
import com.example.milkinsideabagofmilkphotoeditor.core.render.FitRect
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
