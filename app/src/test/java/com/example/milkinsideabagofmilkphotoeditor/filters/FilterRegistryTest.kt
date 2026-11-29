package com.example.milkinsideabagofmilkphotoeditor.filters

import com.example.milkinsideabagofmilkphotoeditor.filters.library.FilterRegistry
import com.example.milkinsideabagofmilkphotoeditor.filters.model.PassScale
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Guards the "filters are data" contract: every filter must be internally consistent and match
 * its GLSL code. Catches typos in uniform names before they become silent no-op sliders.
 */
class FilterRegistryTest {

    private val builtInUniforms = setOf(
        "uSource", "uPrev", "uSourceSize", "uResolution", "uOutSize",
        "uRefScale", "uBlockPx", "uSeed", "uFlipY",
    )

    private fun shader(name: String): String {
        val stream = javaClass.classLoader!!.getResourceAsStream("shaders/$name")
        assertNotNull("Missing shader asset $name", stream)
        return stream!!.bufferedReader().use { it.readText() }
    }

    private fun declaredFloatUniforms(source: String): Set<String> =
        Regex("""uniform\s+float\s+(\w+)\s*;""").findAll(source).map { it.groupValues[1] }.toSet()

    @Test
    fun filterIdsAreUnique() {
        val ids = FilterRegistry.all.map { it.id }
        assertEquals(ids.size, ids.toSet().size)
    }

    @Test
    fun defaultsAreInsideTheirRange() {
        for (filter in FilterRegistry.all) for (p in filter.params) {
            assertTrue("${filter.id}.${p.id}", p.default in p.min..p.max)
            assertEquals("${filter.id}.${p.id} default not on its step", p.default, p.sanitize(p.default))
        }
    }

    @Test
    fun everyParamUniformExistsInSomePass() {
        for (filter in FilterRegistry.all) {
            val declared = filter.passes.flatMap { declaredFloatUniforms(shader(it.fragmentShader)) }.toSet()
            // Params that size a pass (pixelation) are consumed by the pipeline, not by GLSL.
            val pipelineParams = filter.passes.mapNotNull { (it.scale as? PassScale.Pixelated)?.paramId }.toSet()
            for (p in filter.params.filterNot { it.id in pipelineParams }) {
                assertTrue("${filter.id}: uniform ${p.uniform} (${p.id}) not declared in its shaders", p.uniform in declared)
            }
        }
    }

    @Test
    fun everyShaderUniformHasAParam() {
        for (filter in FilterRegistry.all) {
            val paramUniforms = filter.params.map { it.uniform }.toSet()
            for (pass in filter.passes) {
                val unknown = declaredFloatUniforms(shader(pass.fragmentShader)) - paramUniforms - builtInUniforms
                assertTrue("${filter.id}/${pass.fragmentShader}: uniforms without param: $unknown", unknown.isEmpty())
            }
        }
    }

    @Test
    fun pixelatedPassesReferenceExistingParams() {
        for (filter in FilterRegistry.all) for (pass in filter.passes) {
            val scale = pass.scale
            if (scale is PassScale.Pixelated) {
                assertNotNull("${filter.id}: ${scale.paramId}", filter.param(scale.paramId))
            }
        }
    }

    @Test
    fun unknownFilterFallsBackToDefault() {
        assertEquals(FilterRegistry.default, FilterRegistry.get("does_not_exist"))
    }
}
