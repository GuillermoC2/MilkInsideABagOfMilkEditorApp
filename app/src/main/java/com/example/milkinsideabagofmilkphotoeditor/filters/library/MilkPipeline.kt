package com.example.milkinsideabagofmilkphotoeditor.filters.library

import com.example.milkinsideabagofmilkphotoeditor.filters.model.FilterParam
import com.example.milkinsideabagofmilkphotoeditor.filters.model.Hsv
import com.example.milkinsideabagofmilkphotoeditor.filters.model.ParamGroup
import com.example.milkinsideabagofmilkphotoeditor.filters.model.ParamKind
import com.example.milkinsideabagofmilkphotoeditor.filters.model.ParamUnit
import com.example.milkinsideabagofmilkphotoeditor.filters.model.PassScale
import com.example.milkinsideabagofmilkphotoeditor.filters.model.SampleFilter
import com.example.milkinsideabagofmilkphotoeditor.filters.model.ShaderPass

/**
 * Shared "Milk" pipeline: the photo is reduced to a **3 colour palette** by thresholding its
 * luminance, with optional dithering and pixelation. This is what the reference images show:
 * every reference contains exactly three flat colours (dark / mid / light).
 *
 * Pass 1 `palette_prep.frag` – luminance per pixel block: smoothing, sharpening, exposure,
 *                              contrast, gamma.
 * Pass 2 `palette_map.frag`  – vignette, ordered/noise dither, two thresholds, palette lookup,
 *                              global intensity.
 *
 * A new look = new [MilkDefaults] (palette, thresholds, dither…). Every value is a slider.
 */
object MilkPipeline {

    /** Param ids (stable keys stored in project files). */
    object Ids {
        const val INTENSITY = "intensity"
        const val EXPOSURE = "exposure"
        const val CONTRAST = "contrast"
        const val GAMMA = "gamma"
        const val THRESHOLD_DARK = "thresholdDark"
        const val THRESHOLD_LIGHT = "thresholdLight"
        const val HUE_SHIFT = "hueShift"
        const val DARK_HUE = "darkHue"
        const val DARK_SAT = "darkSat"
        const val DARK_VAL = "darkVal"
        const val MID_HUE = "midHue"
        const val MID_SAT = "midSat"
        const val MID_VAL = "midVal"
        const val LIGHT_HUE = "lightHue"
        const val LIGHT_SAT = "lightSat"
        const val LIGHT_VAL = "lightVal"
        const val PIXEL_SIZE = "pixelSize"
        const val ORDERED = "orderedDither"
        const val NOISE = "noiseDither"
        const val DITHER_SIZE = "ditherSize"
        const val SMOOTH = "smooth"
        const val SHARPNESS = "sharpness"
        const val VIGNETTE = "vignette"
    }

    val passes = listOf(
        ShaderPass(
            fragmentShader = "palette_prep.frag",
            scale = PassScale.Pixelated(Ids.PIXEL_SIZE),
            outputFilter = SampleFilter.NEAREST,
        ),
        ShaderPass(fragmentShader = "palette_map.frag"),
    )

    /** Builds the parameter list with the given defaults. Order = order in the UI. */
    fun params(d: MilkDefaults): List<FilterParam> {
        val dark = Hsv.fromArgb(d.dark)
        val mid = Hsv.fromArgb(d.mid)
        val light = Hsv.fromArgb(d.light)
        return listOf(
            // Global
            FilterParam(Ids.INTENSITY, "Intensidad", ParamGroup.GLOBAL, "uIntensity", 0f, 1f, d.intensity),

            // Tone: what decides which palette colour each pixel gets
            FilterParam(Ids.THRESHOLD_DARK, "Umbral de negro", ParamGroup.TONE, "uThresholdDark",
                0f, 1f, d.thresholdDark),
            FilterParam(Ids.THRESHOLD_LIGHT, "Umbral de luz", ParamGroup.TONE, "uThresholdLight",
                0f, 1f, d.thresholdLight),
            FilterParam(Ids.EXPOSURE, "Exposición", ParamGroup.TONE, "uExposure", -2f, 2f, d.exposure,
                kind = ParamKind.BIPOLAR, unit = ParamUnit.STOPS),
            FilterParam(Ids.CONTRAST, "Contraste", ParamGroup.TONE, "uContrast", -1f, 1f, d.contrast,
                kind = ParamKind.BIPOLAR),
            FilterParam(Ids.GAMMA, "Gamma", ParamGroup.TONE, "uGamma", 0.3f, 3f, d.gamma,
                unit = ParamUnit.PLAIN),

            // Colour: the 3 palette entries (HSV) + a global hue rotation
            FilterParam(Ids.HUE_SHIFT, "Rotar paleta", ParamGroup.COLOR, "uHueShift", -180f, 180f, d.hueShift,
                kind = ParamKind.BIPOLAR, unit = ParamUnit.DEGREES),
            FilterParam(Ids.DARK_HUE, "Oscuro · matiz", ParamGroup.COLOR, "uDarkHue", 0f, 360f, dark.h,
                kind = ParamKind.HUE, unit = ParamUnit.DEGREES),
            FilterParam(Ids.DARK_SAT, "Oscuro · saturación", ParamGroup.COLOR, "uDarkSat", 0f, 1f, dark.s),
            FilterParam(Ids.DARK_VAL, "Oscuro · brillo", ParamGroup.COLOR, "uDarkVal", 0f, 1f, dark.v),
            FilterParam(Ids.MID_HUE, "Medio · matiz", ParamGroup.COLOR, "uMidHue", 0f, 360f, mid.h,
                kind = ParamKind.HUE, unit = ParamUnit.DEGREES),
            FilterParam(Ids.MID_SAT, "Medio · saturación", ParamGroup.COLOR, "uMidSat", 0f, 1f, mid.s),
            FilterParam(Ids.MID_VAL, "Medio · brillo", ParamGroup.COLOR, "uMidVal", 0f, 1f, mid.v),
            FilterParam(Ids.LIGHT_HUE, "Claro · matiz", ParamGroup.COLOR, "uLightHue", 0f, 360f, light.h,
                kind = ParamKind.HUE, unit = ParamUnit.DEGREES),
            FilterParam(Ids.LIGHT_SAT, "Claro · saturación", ParamGroup.COLOR, "uLightSat", 0f, 1f, light.s),
            FilterParam(Ids.LIGHT_VAL, "Claro · brillo", ParamGroup.COLOR, "uLightVal", 0f, 1f, light.v),

            // Retro
            FilterParam(Ids.PIXEL_SIZE, "Tamaño de píxel", ParamGroup.RETRO, "uPixelSize", 0f, 16f, d.pixelSize,
                unit = ParamUnit.PIXELS, step = 0.5f, offValue = 0f),
            FilterParam(Ids.ORDERED, "Tramado ordenado", ParamGroup.RETRO, "uOrdered", 0f, 1f, d.orderedDither),
            FilterParam(Ids.NOISE, "Tramado de ruido", ParamGroup.RETRO, "uNoise", 0f, 1f, d.noiseDither),
            FilterParam(Ids.DITHER_SIZE, "Tamaño del tramado", ParamGroup.RETRO, "uDitherSize", 1f, 6f, d.ditherSize,
                unit = ParamUnit.PIXELS, step = 0.5f),

            // Detail
            FilterParam(Ids.SMOOTH, "Suavizado", ParamGroup.DETAIL, "uSmooth", 0f, 1f, d.smooth),
            FilterParam(Ids.SHARPNESS, "Nitidez", ParamGroup.DETAIL, "uSharpness", 0f, 1f, d.sharpness),
            FilterParam(Ids.VIGNETTE, "Viñeta", ParamGroup.DETAIL, "uVignette", 0f, 1f, d.vignette),
        )
    }
}

/**
 * Default values of the Milk pipeline.
 * Palette colours are ARGB (as measured on the references); they become HSV sliders.
 * Thresholds are gamma-encoded luminance (0 = black, 1 = white).
 * Pixel and dither sizes are in pixels at the 1080p reference.
 */
data class MilkDefaults(
    val dark: Long,
    val mid: Long,
    val light: Long,
    val thresholdDark: Float,
    val thresholdLight: Float,
    val intensity: Float = 1f,
    val exposure: Float = 0f,
    val contrast: Float = 0f,
    val gamma: Float = 1f,
    val hueShift: Float = 0f,
    val pixelSize: Float = 0f,
    val orderedDither: Float = 0f,
    val noiseDither: Float = 0f,
    val ditherSize: Float = 1f,
    val smooth: Float = 0f,
    val sharpness: Float = 0f,
    val vignette: Float = 0f,
)
