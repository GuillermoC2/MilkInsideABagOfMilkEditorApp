package com.example.milkinsideabagofmilkphotoeditor.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.example.milkinsideabagofmilkphotoeditor.R

/** Chunky pixel font for titles, buttons and tabs (SIL OFL, see licenses/OFL-Silkscreen.txt). */
val SilkscreenFamily = FontFamily(
    Font(R.font.silkscreen_regular, FontWeight.Normal),
    Font(R.font.silkscreen_bold, FontWeight.Bold),
)

/** Readable monospaced terminal pixel font for labels and values (SIL OFL, licenses/OFL-VT323.txt). */
val Vt323Family = FontFamily(Font(R.font.vt323_regular, FontWeight.Normal))

/**
 * Typography tokens. Two pixel fonts: [SilkscreenFamily] for "UI chrome" and [Vt323Family]
 * for text and numbers. VT323 has a small x-height, so its sizes are larger.
 */
@Immutable
data class MilkTypography(
    val display: TextStyle = TextStyle(
        fontFamily = SilkscreenFamily, fontWeight = FontWeight.Bold, fontSize = 48.sp,
        lineHeight = 48.sp, letterSpacing = 0.02.em,
    ),
    val title: TextStyle = TextStyle(
        fontFamily = SilkscreenFamily, fontWeight = FontWeight.Normal, fontSize = 15.sp,
        letterSpacing = 0.04.em,
    ),
    val body: TextStyle = TextStyle(
        fontFamily = Vt323Family, fontSize = 20.sp, lineHeight = 22.sp,
    ),
    val label: TextStyle = TextStyle(
        fontFamily = Vt323Family, fontSize = 20.sp, lineHeight = 20.sp,
    ),
    /** Chips, small captions. */
    val caption: TextStyle = TextStyle(
        fontFamily = SilkscreenFamily, fontSize = 11.sp, letterSpacing = 0.04.em,
    ),
    /** Edit-option tabs (Global, Tono, Color…). */
    val tab: TextStyle = TextStyle(
        fontFamily = SilkscreenFamily, fontSize = 14.sp, letterSpacing = 0.02.em,
    ),
    /** Numeric slider values (monospaced: the label does not jitter while dragging). */
    val value: TextStyle = TextStyle(
        fontFamily = Vt323Family, fontSize = 20.sp, lineHeight = 20.sp,
    ),
)
