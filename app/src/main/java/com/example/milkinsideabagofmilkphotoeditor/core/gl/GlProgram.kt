package com.example.milkinsideabagofmilkphotoeditor.core.gl

import android.opengl.GLES30

/** Compiled and linked shader program with a cached uniform-location lookup. */
class GlProgram(vertexSource: String, fragmentSource: String, private val debugName: String) {
    val handle: Int
    private val locations = HashMap<String, Int>()

    init {
        val vs = compile(GLES30.GL_VERTEX_SHADER, vertexSource)
        val fs = compile(GLES30.GL_FRAGMENT_SHADER, fragmentSource)
        handle = GLES30.glCreateProgram()
        GLES30.glAttachShader(handle, vs)
        GLES30.glAttachShader(handle, fs)
        GLES30.glLinkProgram(handle)
        val status = IntArray(1)
        GLES30.glGetProgramiv(handle, GLES30.GL_LINK_STATUS, status, 0)
        GLES30.glDeleteShader(vs)
        GLES30.glDeleteShader(fs)
        if (status[0] == 0) {
            val log = GLES30.glGetProgramInfoLog(handle)
            GLES30.glDeleteProgram(handle)
            error("Link error in $debugName: $log")
        }
    }

    fun use() = GLES30.glUseProgram(handle)

    /** -1 when the shader does not declare (or optimised out) the uniform; GL ignores -1. */
    fun location(name: String): Int =
        locations.getOrPut(name) { GLES30.glGetUniformLocation(handle, name) }

    fun setFloat(name: String, v: Float) {
        val loc = location(name)
        if (loc >= 0) GLES30.glUniform1f(loc, v)
    }

    fun setVec2(name: String, x: Float, y: Float) {
        val loc = location(name)
        if (loc >= 0) GLES30.glUniform2f(loc, x, y)
    }

    /** [rgb] = 3 floats (e.g. a colour). */
    fun setVec3(name: String, rgb: FloatArray) {
        val loc = location(name)
        if (loc >= 0) GLES30.glUniform3f(loc, rgb[0], rgb[1], rgb[2])
    }

    fun setInt(name: String, v: Int) {
        val loc = location(name)
        if (loc >= 0) GLES30.glUniform1i(loc, v)
    }

    fun release() = GLES30.glDeleteProgram(handle)

    private fun compile(type: Int, source: String): Int {
        val shader = GLES30.glCreateShader(type)
        GLES30.glShaderSource(shader, source)
        GLES30.glCompileShader(shader)
        val status = IntArray(1)
        GLES30.glGetShaderiv(shader, GLES30.GL_COMPILE_STATUS, status, 0)
        if (status[0] == 0) {
            val log = GLES30.glGetShaderInfoLog(shader)
            GLES30.glDeleteShader(shader)
            error("Compile error in $debugName: $log")
        }
        return shader
    }
}
