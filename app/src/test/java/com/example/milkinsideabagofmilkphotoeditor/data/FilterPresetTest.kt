package com.example.milkinsideabagofmilkphotoeditor.data

import com.example.milkinsideabagofmilkphotoeditor.data.preset.FilterPreset
import com.example.milkinsideabagofmilkphotoeditor.filters.library.MilkInsideFilter
import com.example.milkinsideabagofmilkphotoeditor.filters.library.MilkOutsideFilter
import com.example.milkinsideabagofmilkphotoeditor.filters.library.MilkPipeline.Ids
import com.example.milkinsideabagofmilkphotoeditor.filters.model.EditState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class FilterPresetTest {

    @Test
    fun cleanNameTrimsCollapsesAndLimits() {
        assertEquals("Mi foto", FilterPreset.cleanName("  Mi   foto  "))
        assertNull(FilterPreset.cleanName("   "))
        assertEquals(FilterPreset.MAX_NAME_LENGTH, FilterPreset.cleanName("x".repeat(100))!!.length)
    }

    @Test
    fun presetIsIndependentFromItsBaseFilter() {
        // Milk Outside rotated, saved as a preset, then Milk Outside set back to normal.
        val saved = mapOf(Ids.HUE_SHIFT to -180f)
        var edit = EditState(MilkOutsideFilter.id).withValue(MilkOutsideFilter, Ids.HUE_SHIFT, -180f)
        edit = edit.withValue(MilkOutsideFilter, Ids.HUE_SHIFT, 0f)

        // Selecting the preset shows its values but leaves Milk Outside alone.
        edit = edit.withPreset(MilkOutsideFilter, "p1", saved)
        assertEquals(-180f, edit.activeValues(MilkOutsideFilter)[Ids.HUE_SHIFT])
        assertEquals(0f, edit.valuesFor(MilkOutsideFilter)[Ids.HUE_SHIFT])

        // Sliders moved on the preset only change the preset.
        edit = edit.withValue(MilkOutsideFilter, Ids.NOISE, 0.1f)
        assertEquals(MilkOutsideFilter.defaults()[Ids.NOISE], edit.valuesFor(MilkOutsideFilter)[Ids.NOISE])

        // Back to Milk Outside: its own values; back to the preset: its tweaks are kept.
        edit = edit.withFilter(MilkOutsideFilter.id)
        assertEquals(0f, edit.activeValues(MilkOutsideFilter)[Ids.HUE_SHIFT])
        edit = edit.withPreset(MilkOutsideFilter, "p1", saved)
        assertEquals(0.1f, edit.activeValues(MilkOutsideFilter)[Ids.NOISE])
        assertEquals(-180f, edit.activeValues(MilkOutsideFilter)[Ids.HUE_SHIFT])
    }

    @Test
    fun resetOnPresetGoesBackToItsSavedValues() {
        val saved = MilkInsideFilter.resolve(mapOf(Ids.NOISE to 0.9f))
        var edit = EditState(MilkInsideFilter.id).withPreset(MilkInsideFilter, "p1", saved)
        edit = edit.withValue(MilkInsideFilter, Ids.NOISE, 0.2f).reset(saved)
        assertEquals(saved, edit.activeValues(MilkInsideFilter))
        assertEquals(MilkInsideFilter.defaults(), edit.valuesFor(MilkInsideFilter))
    }
}
