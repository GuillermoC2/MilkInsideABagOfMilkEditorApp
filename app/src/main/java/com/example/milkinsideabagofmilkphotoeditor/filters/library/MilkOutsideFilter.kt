package com.example.milkinsideabagofmilkphotoeditor.filters.library

import com.example.milkinsideabagofmilkphotoeditor.filters.model.FilterDefinition
import com.example.milkinsideabagofmilkphotoeditor.filters.model.FilterUiTheme

/**
 * "Milk Outside": black / plum / salmon red palette, full resolution with noise dither.
 *
 * Calibrated on `references/milk_outside/`:
 * - Palette = dominant exact colours of the JPEGs (everything else is compression noise):
 *   #000000, #5B233C, #CB2B2B.
 * - Fine per-pixel noise dither near the thresholds (result1, the hermit crab), smooth shapes.
 * - Same cat as Milk Inside's result3 gives 41 / 29 / 30 % vs 37 / 31 / 32 %, so the thresholds
 *   sit slightly above Milk Inside's.
 */
val MilkOutsideFilter = FilterDefinition(
    id = "milk_outside",
    name = "Milk Outside",
    description = "Negro, ciruela y rojo salmón · nítido con grano",
    version = 2,
    passes = MilkPipeline.passes,
    params = MilkPipeline.params(
        MilkDefaults(
            dark = 0xFF000000,
            mid = 0xFF5B233C,
            light = 0xFFCB2B2B,
            thresholdDark = 0.27f,
            thresholdLight = 0.76f,
            pixelSize = 0f,
            orderedDither = 0f,
            noiseDither = 0.45f,
            ditherSize = 1f,
            smooth = 0.25f,
        )
    ),
    theme = FilterUiTheme(
        accent = 0xFFCB2B2B,       // palette light colour
        accentMuted = 0xFF5B233C,  // palette mid colour
        background = 0xFF150A0F,   // very dark plum / wine
        surface = 0xFF26111A,
        surfaceHigh = 0xFF351823,
    ),
)
