package com.example.milkinsideabagofmilkphotoeditor.filters

import com.example.milkinsideabagofmilkphotoeditor.filters.model.AspectRatio
import com.example.milkinsideabagofmilkphotoeditor.filters.model.CropRect
import com.example.milkinsideabagofmilkphotoeditor.filters.model.EditState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AspectRatioTest {

    @Test
    fun originalKeepsTheWholeImage() {
        assertEquals(CropRect(0, 0, 4000, 3000), AspectRatio.ORIGINAL.crop(4000, 3000))
    }

    @Test
    fun wideImageIsTrimmedAtTheSides() {
        assertEquals(CropRect(500, 0, 3000, 3000), AspectRatio.SQUARE.crop(4000, 3000))
    }

    @Test
    fun tallImageIsTrimmedTopAndBottom() {
        // 3000 x 4000 to 16:9 -> 3000 x 1688, centred.
        assertEquals(CropRect(0, 1156, 3000, 1688), AspectRatio.WIDE.crop(3000, 4000))
    }

    @Test
    fun cropAlwaysFitsInsideTheImage() {
        for (ratio in AspectRatio.entries) for ((w, h) in listOf(1 to 1, 7 to 3000, 3000 to 7, 1920 to 1080)) {
            val c = ratio.crop(w, h)
            assertTrue("$ratio $w x $h -> $c", c.left >= 0 && c.top >= 0 && c.width >= 1 && c.height >= 1)
            assertTrue("$ratio $w x $h -> $c", c.left + c.width <= w && c.top + c.height <= h)
        }
    }

    @Test
    fun unknownIdFallsBackToOriginal() {
        assertEquals(AspectRatio.ORIGINAL, EditState("f", aspect = "7:3").aspectRatio)
        assertEquals(AspectRatio.STORY, EditState("f").withAspect(AspectRatio.STORY).aspectRatio)
    }
}
