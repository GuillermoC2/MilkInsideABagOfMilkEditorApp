package com.example.milkinsideabagofmilkphotoeditor.filters

import com.example.milkinsideabagofmilkphotoeditor.filters.library.MilkInsideFilter
import com.example.milkinsideabagofmilkphotoeditor.filters.library.MilkOutsideFilter
import com.example.milkinsideabagofmilkphotoeditor.filters.library.MilkPipeline.Ids
import com.example.milkinsideabagofmilkphotoeditor.filters.model.FilterDefinition
import com.example.milkinsideabagofmilkphotoeditor.filters.model.Hsv
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** The default palettes must reproduce exactly the colours measured on the reference images. */
class PaletteTest {

    private fun color(f: FilterDefinition, h: String, s: String, v: String): String {
        val d = f.defaults()
        val (r, g, b) = Hsv(d.getValue(h), d.getValue(s), d.getValue(v)).toRgb()
        return String.format("#%02X%02X%02X", r, g, b)
    }

    private fun palette(f: FilterDefinition) = listOf(
        color(f, Ids.DARK_HUE, Ids.DARK_SAT, Ids.DARK_VAL),
        color(f, Ids.MID_HUE, Ids.MID_SAT, Ids.MID_VAL),
        color(f, Ids.LIGHT_HUE, Ids.LIGHT_SAT, Ids.LIGHT_VAL),
    )

    @Test
    fun milkInsidePalette() = assertEquals(listOf("#000000", "#66001F", "#890092"), palette(MilkInsideFilter))

    @Test
    fun milkOutsidePalette() = assertEquals(listOf("#000000", "#5B233C", "#CB2B2B"), palette(MilkOutsideFilter))

    @Test
    fun thresholdsAreOrdered() {
        for (f in listOf(MilkInsideFilter, MilkOutsideFilter)) {
            val d = f.defaults()
            assertTrue(d.getValue(Ids.THRESHOLD_DARK) < d.getValue(Ids.THRESHOLD_LIGHT))
        }
    }
}
