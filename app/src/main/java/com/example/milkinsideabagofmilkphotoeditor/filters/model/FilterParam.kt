package com.example.milkinsideabagofmilkphotoeditor.filters.model

import kotlin.math.roundToInt

/**
 * UI section a parameter belongs to. The editor builds one tab per group that has
 * at least one parameter, in this declaration order.
 */
enum class ParamGroup(val label: String) {
    GLOBAL("Global"),
    TONE("Tono"),
    COLOR("Color"),
    RETRO("Retro"),
    DETAIL("Detalle"),
}

/** How the slider for a parameter is drawn. */
enum class ParamKind {
    /** Plain slider filled from the minimum. */
    LINEAR,

    /** Slider filled from the zero/neutral point (e.g. -100 … +100). */
    BIPOLAR,

    /** Track painted with the hue spectrum of the range (value in degrees). */
    HUE,
}

/** How a value is shown next to its slider. */
enum class ParamUnit {
    /** 0..1 shown as 0..100 %; -1..1 shown as -100..+100. */
    PERCENT,
    DEGREES,
    /** Exposure stops. */
    STOPS,
    /** Pixels at the 1080p reference resolution (see uRefScale in the shaders). */
    PIXELS,
    /** Discrete levels (posterization). */
    LEVELS,
    /** Raw number with two decimals (e.g. gamma). */
    PLAIN,
}

/**
 * One adjustable value of a filter. This is pure data: the slider UI, persistence and the
 * shader uniforms are all generated from it.
 *
 * @property id       Stable key saved in project JSON. Never rename it once released.
 * @property uniform  Name of the `float` uniform in the filter's shaders that receives the value.
 * @property step     If set, the value snaps to multiples of [step] (counted from [min]).
 * @property offValue If set, reaching this value means "effect disabled" and the UI shows "Off".
 */
data class FilterParam(
    val id: String,
    val label: String,
    val group: ParamGroup,
    val uniform: String,
    val min: Float,
    val max: Float,
    val default: Float,
    val kind: ParamKind = ParamKind.LINEAR,
    val unit: ParamUnit = ParamUnit.PERCENT,
    val step: Float? = null,
    val offValue: Float? = null,
) {
    init {
        require(max > min) { "Param '$id': max must be greater than min" }
        require(default in min..max) { "Param '$id': default $default outside [$min, $max]" }
    }

    /** Clamps and snaps an arbitrary value into the valid domain of this parameter. */
    fun sanitize(value: Float): Float {
        val clamped = value.coerceIn(min, max)
        val s = step ?: return clamped
        return (min + ((clamped - min) / s).roundToInt() * s).coerceIn(min, max)
    }

    /** Maps a value to 0..1 along the slider. */
    fun fraction(value: Float): Float = ((value - min) / (max - min)).coerceIn(0f, 1f)

    /** Inverse of [fraction]; the result is sanitized. */
    fun valueAt(fraction: Float): Float = sanitize(min + fraction.coerceIn(0f, 1f) * (max - min))

    /** Human readable value for the slider label. */
    fun format(value: Float): String {
        if (offValue != null && value == offValue) return "Off"
        return when (unit) {
            ParamUnit.PERCENT -> {
                val pct = (value * 100f).roundToInt()
                if (kind == ParamKind.BIPOLAR && pct > 0) "+$pct" else "$pct"
            }
            ParamUnit.DEGREES -> {
                val deg = value.roundToInt()
                if (kind == ParamKind.BIPOLAR && deg > 0) "+$deg°" else "$deg°"
            }
            ParamUnit.STOPS -> String.format(java.util.Locale.ROOT, "%+.2f EV", value)
            ParamUnit.PIXELS -> if (step != null && step >= 1f) "${value.roundToInt()} px"
            else String.format(java.util.Locale.ROOT, "%.1f px", value)
            ParamUnit.LEVELS -> "${value.roundToInt()}"
            ParamUnit.PLAIN -> String.format(java.util.Locale.ROOT, "%.2f", value)
        }
    }
}
