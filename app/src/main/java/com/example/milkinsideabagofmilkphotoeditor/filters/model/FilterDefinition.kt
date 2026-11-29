package com.example.milkinsideabagofmilkphotoeditor.filters.model

/** Size of the render target of a [ShaderPass]. */
sealed interface PassScale {
    /** Same size as the final output. */
    data object Full : PassScale

    /**
     * Output divided by a block size taken from the parameter [paramId]
     * (expressed in pixels at the 1080p reference). Used for pixelation: the pass renders
     * a low resolution image that later passes upscale with nearest filtering.
     * The effective block size in real pixels is published to every pass as `uBlockPx`.
     */
    data class Pixelated(val paramId: String) : PassScale
}

/**
 * Editor colours for a filter (ARGB). The whole editor animates between these when the user
 * switches filter, so each look has its own atmosphere.
 *
 * @property accent      slider fill and thumb, selection, highlights.
 * @property accentMuted slider track, selected tab.
 * @property background  preview area (keep it dark so the photo stands out).
 * @property surface     control panel, a bit lighter than [background].
 * @property surfaceHigh cards and dialogs.
 */
data class FilterUiTheme(
    val accent: Long,
    val accentMuted: Long,
    val background: Long,
    val surface: Long,
    val surfaceHigh: Long,
)

/** Texture filter used when the next passes sample this pass' output. */
enum class SampleFilter { LINEAR, NEAREST }

/**
 * One full-screen draw of a fragment shader.
 *
 * Every pass receives these built-in uniforms (declare only those you need):
 * - `sampler2D uSource`  original photo (sample with `vSrcUv`)
 * - `sampler2D uPrev`    output of the previous pass (sample with `vUv`); equals the source in pass 0
 * - `vec2 uSourceSize`   source texture size in pixels
 * - `vec2 uResolution`   size of this pass' render target
 * - `vec2 uOutSize`      size of the final output
 * - `float uRefScale`    min(outW, outH) / 1080 → keeps effects resolution independent
 * - `float uBlockPx`     effective pixelation block in output pixels (1 when not pixelated)
 * - `float uSeed`        stable random seed (same in preview and export)
 * Plus one `float` uniform per [FilterParam] of the filter.
 *
 * @property fragmentShader asset path relative to `assets/shaders/`.
 */
data class ShaderPass(
    val fragmentShader: String,
    val scale: PassScale = PassScale.Full,
    val outputFilter: SampleFilter = SampleFilter.LINEAR,
)

/**
 * A filter is pure data: a pipeline of shader passes plus the parameters that drive them.
 * Adding a filter = creating one of these and registering it in
 * [com.example.milkinsideabagofmilkphotoeditor.filters.library.FilterRegistry].
 *
 * @property version bump when parameter semantics change, so old projects can be migrated.
 * @property theme colours the editor UI animates to while this filter is selected.
 */
data class FilterDefinition(
    val id: String,
    val name: String,
    val description: String,
    val version: Int,
    val passes: List<ShaderPass>,
    val params: List<FilterParam>,
    val theme: FilterUiTheme,
) {
    init {
        require(passes.isNotEmpty()) { "Filter '$id' needs at least one pass" }
        val dup = params.groupBy { it.id }.filterValues { it.size > 1 }.keys
        require(dup.isEmpty()) { "Filter '$id' has duplicated param ids: $dup" }
    }

    private val byId = params.associateBy { it.id }

    fun param(id: String): FilterParam? = byId[id]

    /** Every parameter at its default value. */
    fun defaults(): Map<String, Float> = params.associate { it.id to it.default }

    /**
     * Returns a complete, valid value map: unknown keys are dropped, missing keys take their
     * default (so projects saved before a parameter existed keep working) and values are
     * clamped/snapped to their range.
     */
    fun resolve(values: Map<String, Float>): Map<String, Float> =
        params.associate { p -> p.id to p.sanitize(values[p.id] ?: p.default) }

    /** Groups that contain parameters, in UI order. */
    fun groups(): List<ParamGroup> = ParamGroup.entries.filter { g -> params.any { it.group == g } }
}
