package com.example.milkinsideabagofmilkphotoeditor.filters

import com.example.milkinsideabagofmilkphotoeditor.data.project.EditProject
import com.example.milkinsideabagofmilkphotoeditor.data.project.FileProjectRepository
import com.example.milkinsideabagofmilkphotoeditor.filters.library.MilkInsideFilter
import com.example.milkinsideabagofmilkphotoeditor.filters.library.MilkOutsideFilter
import com.example.milkinsideabagofmilkphotoeditor.filters.library.MilkPipeline.Ids
import com.example.milkinsideabagofmilkphotoeditor.filters.model.EditHistory
import com.example.milkinsideabagofmilkphotoeditor.filters.model.EditState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class EditStateTest {

    @Test
    fun resolveFillsMissingDropsUnknownAndClamps() {
        val values = MilkInsideFilter.resolve(mapOf(Ids.CONTRAST to 5f, "removedParam" to 1f))
        assertEquals(MilkInsideFilter.params.size, values.size)
        assertEquals(1f, values[Ids.CONTRAST]) // clamped to max
        assertEquals(MilkInsideFilter.param(Ids.MID_HUE)!!.default, values[Ids.MID_HUE])
        assertFalse("removedParam" in values)
    }

    @Test
    fun eachFilterKeepsItsOwnValues() {
        var edit = EditState(MilkInsideFilter.id)
        edit = edit.withValue(MilkInsideFilter, Ids.NOISE, 0.9f)
        edit = edit.withFilter(MilkOutsideFilter.id).withValue(MilkOutsideFilter, Ids.NOISE, 0.1f)
        assertEquals(0.9f, edit.valuesFor(MilkInsideFilter)[Ids.NOISE])
        assertEquals(0.1f, edit.valuesFor(MilkOutsideFilter)[Ids.NOISE])
    }

    @Test
    fun stepsAreSnapped() {
        val edit = EditState(MilkInsideFilter.id).withValue(MilkInsideFilter, Ids.PIXEL_SIZE, 7.4f)
        assertEquals(7.5f, edit.valuesFor(MilkInsideFilter)[Ids.PIXEL_SIZE])
    }

    @Test
    fun projectJsonRoundTrip() {
        val project = EditProject(
            id = "abc-123", createdAt = 1, updatedAt = 2, width = 3840, height = 2160,
            edit = EditState(MilkOutsideFilter.id).withValue(MilkOutsideFilter, Ids.THRESHOLD_DARK, 0.2f),
            filterVersions = mapOf(MilkOutsideFilter.id to 1),
        )
        val json = FileProjectRepository.DefaultJson
        val decoded = json.decodeFromString(EditProject.serializer(), json.encodeToString(EditProject.serializer(), project))
        assertEquals(project, decoded)
    }

    @Test
    fun oldProjectJsonWithUnknownFieldsStillLoads() {
        val text = """{"id":"x","createdAt":1,"updatedAt":1,"width":10,"height":10,
            "edit":{"filterId":"milk_inside"},"futureField":true}"""
        val p = FileProjectRepository.DefaultJson.decodeFromString(EditProject.serializer(), text)
        assertEquals(MilkInsideFilter.defaults(), p.edit.valuesFor(MilkInsideFilter))
    }

    @Test
    fun historyUndoRedo() {
        val a = EditState(MilkInsideFilter.id)
        val b = a.withValue(MilkInsideFilter, Ids.NOISE, 0.5f)
        val c = b.withValue(MilkInsideFilter, Ids.NOISE, 0.7f)
        val h = EditHistory(a)
        h.push(b); h.push(c); h.push(c) // duplicate ignored
        assertEquals(b, h.undo())
        assertEquals(a, h.undo())
        assertFalse(h.canUndo)
        assertEquals(b, h.redo())
        h.push(a) // new branch clears redo
        assertFalse(h.canRedo)
        assertTrue(h.canUndo)
    }
}
