package com.example.milkinsideabagofmilkphotoeditor.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color

/** Raw palette. Screens never use these directly, only through [MilkColors]. */
object MilkPalette {
    val Background = Color(0xFF0E0715) // very dark purple, preview area (sync res/values/colors.xml)
    val Surface = Color(0xFF1A0C24)    // lighter purple, filter control panel
    val SurfaceHigh = Color(0xFF271336)
    val Content = Color(0xFFF3ECF7)
    val ContentMuted = Color(0xFF9C90A6)
    val Outline = Color(0x26FFFFFF)
    val Grey = Color(0xFF8A8A8A)       // neutral grey ("+" box of saved configurations)
    val Purple = Color(0xFF890092)     // Milk Inside light colour
    val Crimson = Color(0xFF66001F)    // Milk Inside mid colour
    val Salmon = Color(0xFFCB2B2B)     // Milk Outside light colour
    val Plum = Color(0xFF5B233C)       // Milk Outside mid colour
    val Danger = Color(0xFFFF5C7A)
    val LogoTeal = Color(0xFF0CCBAA)   // logo fill (home background pattern)
    val LogoPink = Color(0xFFF21E70)   // logo outline
}

/**
 * Semantic colour tokens. Change the look of the whole app here.
 * [accent] / [accentMuted] are animated by the editor to the colours of the selected filter
 * (sliders, selected tabs, borders…).
 */
@Immutable
data class MilkColors(
    val background: Color = MilkPalette.Background,
    val surface: Color = MilkPalette.Surface,
    val surfaceHigh: Color = MilkPalette.SurfaceHigh,
    val content: Color = MilkPalette.Content,
    val contentMuted: Color = MilkPalette.ContentMuted,
    val outline: Color = MilkPalette.Outline,
    /** Neutral grey that does not follow the filter tint (empty "add" slots). */
    val neutral: Color = MilkPalette.Grey,
    /** Hard pixel drop shadows. */
    val shadow: Color = Color(0xFF000000),
    val accent: Color = MilkPalette.Purple,
    /** Darker partner of [accent]: slider tracks, selected backgrounds. */
    val accentMuted: Color = MilkPalette.Crimson,
    val onAccent: Color = MilkPalette.Background,
    val danger: Color = MilkPalette.Danger,
    val scrim: Color = Color(0xB30E0715),
)
