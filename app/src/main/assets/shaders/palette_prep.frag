#version 300 es
// Milk palette pipeline — pass 1: tone-adjusted luminance.
// Rendered into a low resolution target when "pixelSize" > 0 (PassScale.Pixelated), so each
// texel is one pixel block. Output: luminance in .r (and .g/.b), already gamma encoded.
precision highp float;

in vec2 vUv;
in vec2 vSrcUv;
out vec4 fragColor;

// Built-ins (see ShaderPass docs)
uniform sampler2D uSource;
uniform vec2 uSourceSize;
uniform vec2 uResolution;
uniform vec2 uOutSize;
uniform float uRefScale;

// Filter params
uniform float uExposure;   // stops
uniform float uContrast;   // -1..1
uniform float uGamma;      // 0.3..3 (>1 brightens mid tones)
uniform float uSmooth;     // 0..1 pre-blur: simplifies shapes before thresholding
uniform float uSharpness;  // 0..1 local contrast boost (more outlines after thresholding)

const vec3 LUMA = vec3(0.2126, 0.7152, 0.0722);

float lumAt(vec2 uv, float lod) {
    return dot(textureLod(uSource, uv, lod).rgb, LUMA);
}

void main() {
    // Mip level matching this target => box average of each pixel block.
    vec2 ratio = uSourceSize / uResolution;
    float blockLod = max(log2(max(ratio.x, ratio.y)), 0.0);

    // --- Smoothing: blur radius up to 6 reference pixels ---
    float srcPerOut = uSourceSize.x / uOutSize.x;
    float radius = uSmooth * 6.0 * uRefScale;                    // in output pixels
    float lod = max(blockLod, log2(max(radius * srcPerOut, 1.0)));
    vec2 so = vec2(radius * 0.5) / uOutSize;
    float l = (2.0 * lumAt(vSrcUv, lod)
        + lumAt(vSrcUv + vec2( so.x,  so.y), lod)
        + lumAt(vSrcUv + vec2(-so.x,  so.y), lod)
        + lumAt(vSrcUv + vec2( so.x, -so.y), lod)
        + lumAt(vSrcUv + vec2(-so.x, -so.y), lod)) / 6.0;

    // --- Sharpen (unsharp mask at block / reference-pixel scale) ---
    if (uSharpness > 0.0) {
        vec2 o = max(1.0 / uResolution, vec2(uRefScale) / uOutSize) * 1.5;
        float around = 0.25 * (
            lumAt(vSrcUv + vec2( o.x, 0.0), lod) + lumAt(vSrcUv + vec2(-o.x, 0.0), lod) +
            lumAt(vSrcUv + vec2(0.0,  o.y), lod) + lumAt(vSrcUv + vec2(0.0, -o.y), lod));
        l += (l - around) * uSharpness * 3.0;
    }

    // --- Exposure (linear light), contrast (pivot 0.5), gamma ---
    l = pow(max(l, 0.0), 2.2) * exp2(uExposure);
    l = pow(clamp(l, 0.0, 1.0), 1.0 / 2.2);
    l = clamp((l - 0.5) * exp2(uContrast * 1.25) + 0.5, 0.0, 1.0);
    l = pow(l, 1.0 / uGamma);

    fragColor = vec4(vec3(l), 1.0);
}
