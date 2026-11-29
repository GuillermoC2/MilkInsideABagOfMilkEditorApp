package com.example.milkinsideabagofmilkphotoeditor.filters.library

import com.example.milkinsideabagofmilkphotoeditor.filters.model.FilterDefinition
import com.example.milkinsideabagofmilkphotoeditor.filters.model.FilterUiTheme

/**
 * "Milk Inside": black / deep crimson / violet palette, pixelated, ordered (Bayer) dither.
 *
 * Calibrated on `references/milk_inside/`:
 * - Palette measured exactly on the lossless PNGs (they contain only these 3 colours):
 *   #000000, #66001F, #890092.
 * - Pixel blocks and Bayer dots of ~2.8 px on a 757 px wide image (result3) ≈ 4 px at 1080p.
 * - Thresholds started at 0.25 / 0.75 (3-level posterize, matches the supermarket reference),
 *   then narrowed to 0.28 / 0.68 at the user's request: less crimson, more black and violet.
 * - Pixel size raised from the measured ~4 px to 6 px (user preference: chunkier pixels).
 */
val MilkInsideFilter = FilterDefinition(
    id = "milk_inside",
    name = "Milk Inside",
    description = "Negro, granate y violeta · pixelado con tramado",
    version = 2,
    passes = MilkPipeline.passes,
    params = MilkPipeline.params(
        MilkDefaults(
            dark = 0xFF000000,
            mid = 0xFF66001F,
            light = 0xFF890092,
            thresholdDark = 0.28f,
            thresholdLight = 0.68f,
            pixelSize = 6f,
            orderedDither = 0.3f,
            noiseDither = 0f,
            ditherSize = 1f,
            smooth = 0.1f,
        )
    ),
    theme = FilterUiTheme(
        accent = 0xFF890092,       // palette light colour
        accentMuted = 0xFF66001F,  // palette mid colour
        background = 0xFF0E0715,   // very dark violet
        surface = 0xFF1A0C24,
        surfaceHigh = 0xFF271336,
    ),
)
