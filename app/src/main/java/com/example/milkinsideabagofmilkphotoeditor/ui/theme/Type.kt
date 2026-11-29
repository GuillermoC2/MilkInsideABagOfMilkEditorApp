package com.example.milkinsideabagofmilkphotoeditor.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp

/**
 * Typography tokens. To use a custom font, drop it in `res/font/` and replace [family]
 * (e.g. `FontFamily(Font(R.font.my_font))`).
 */
@Immutable
data class MilkTypography(
    val family: FontFamily = FontFamily.Default,
    val display: TextStyle = TextStyle(
        fontFamily = family, fontWeight = FontWeight.Black, fontSize = 52.sp,
        letterSpacing = (-0.04).em, lineHeight = 52.sp,
    ),
    val title: TextStyle = TextStyle(
        fontFamily = family, fontWeight = FontWeight.SemiBold, fontSize = 18.sp,
    ),
    val body: TextStyle = TextStyle(
        fontFamily = family, fontWeight = FontWeight.Normal, fontSize = 14.sp, lineHeight = 20.sp,
    ),
    val label: TextStyle = TextStyle(
        fontFamily = family, fontWeight = FontWeight.Medium, fontSize = 13.sp,
        letterSpacing = 0.02.em,
    ),
    val caption: TextStyle = TextStyle(
        fontFamily = family, fontWeight = FontWeight.Medium, fontSize = 11.sp,
        letterSpacing = 0.08.em,
    ),
    /** Numeric slider values: monospace so the label does not jitter while dragging. */
    val value: TextStyle = TextStyle(
        fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Medium, fontSize = 12.sp,
    ),
)
