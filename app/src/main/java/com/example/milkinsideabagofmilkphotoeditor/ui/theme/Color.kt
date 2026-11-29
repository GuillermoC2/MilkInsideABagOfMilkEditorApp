package com.example.milkinsideabagofmilkphotoeditor.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color

/** Raw palette. Screens never use these directly, only through [MilkColors]. */
object MilkPalette {
    val Background = Color(0xFF0B0710) // keep in sync with res/values/colors.xml
    val Surface = Color(0xFF16101D)
    val SurfaceHigh = Color(0xFF221A2B)
    val Content = Color(0xFFF3ECF7)
    val ContentMuted = Color(0xFF9C90A6)
    val Outline = Color(0x26FFFFFF)
    val Purple = Color(0xFFB026FF)
    val Salmon = Color(0xFFFF8A7A)
    val Danger = Color(0xFFFF5C7A)
}

/**
 * Semantic colour tokens. Change the look of the whole app here.
 * [accent] is animated by the editor to the colour of the selected filter.
 */
@Immutable
data class MilkColors(
    val background: Color = MilkPalette.Background,
    val surface: Color = MilkPalette.Surface,
    val surfaceHigh: Color = MilkPalette.SurfaceHigh,
    val content: Color = MilkPalette.Content,
    val contentMuted: Color = MilkPalette.ContentMuted,
    val outline: Color = MilkPalette.Outline,
    val accent: Color = MilkPalette.Purple,
    val onAccent: Color = MilkPalette.Background,
    val danger: Color = MilkPalette.Danger,
    val sliderTrack: Color = Color(0x33FFFFFF),
    val scrim: Color = Color(0xB30B0710),
)
