#version 300 es
// Milk palette pipeline — pass 2: dither + two thresholds -> 3 colour palette.
// The references use exactly 3 flat colours (dark / mid / light); dithering only appears
// where the luminance is close to a threshold.
precision highp float;

in vec2 vUv;
in vec2 vSrcUv;
out vec4 fragColor;

// Built-ins
uniform sampler2D uSource;
uniform sampler2D uPrev;      // luminance from palette_prep (NEAREST => crisp pixel blocks)
uniform vec2 uOutSize;
uniform float uRefScale;
uniform float uBlockPx;       // real size of a pixel block in output pixels (1 = no pixelation)
uniform float uSeed;

// Filter params
uniform float uIntensity;     // 0..1 mix with the original photo
uniform float uThresholdDark; // luminance below -> dark colour
uniform float uThresholdLight;// luminance above -> light colour
uniform float uHueShift;      // degrees, rotates the whole palette
uniform float uDarkHue;
uniform float uDarkSat;
uniform float uDarkVal;
uniform float uMidHue;
uniform float uMidSat;
uniform float uMidVal;
uniform float uLightHue;
uniform float uLightSat;
uniform float uLightVal;
uniform float uOrdered;       // 0..1 ordered (Bayer) dither strength, aligned to pixel blocks
uniform float uNoise;         // 0..1 random dither strength
uniform float uDitherSize;    // dither cell, reference pixels
uniform float uVignette;      // 0..1 darkens the corners before thresholding

vec3 hsv2rgb(float h, float s, float v) {
    vec3 k = clamp(abs(mod(h / 60.0 + vec3(0.0, 4.0, 2.0), 6.0) - 3.0) - 1.0, 0.0, 1.0);
    return v * mix(vec3(1.0), k, s);
}

// 4x4 Bayer matrix, returns (0,1).
float bayer4(vec2 cell) {
    const float m[16] = float[16](
         0.0,  8.0,  2.0, 10.0,
        12.0,  4.0, 14.0,  6.0,
         3.0, 11.0,  1.0,  9.0,
        15.0,  7.0, 13.0,  5.0);
    ivec2 i = ivec2(mod(cell, 4.0));
    return (m[i.x + i.y * 4] + 0.5) / 16.0;
}

// Integer hash -> [0,1). Stable across GPUs (no sin() precision issues).
float hash12(vec2 p) {
    uvec2 q = uvec2(ivec2(p)) * uvec2(1597334673u, 3812015801u);
    uint n = (q.x ^ q.y) * 1597334673u;
    return float(n) * (1.0 / 4294967296.0);
}

void main() {
    float l = texture(uPrev, vUv).r;
    vec2 px = vUv * uOutSize;

    // --- Vignette (on luminance, so corners fall into darker palette entries) ---
    float r = length(vUv - 0.5) * 1.41421356;
    l *= 1.0 - uVignette * smoothstep(0.3, 1.0, r);

    // --- Dither: ordered cells follow the pixel blocks, noise can be finer ---
    float ditherPx = max(uDitherSize * uRefScale, 1.0);
    float orderedCell = max(uBlockPx, ditherPx);
    l += (bayer4(floor(px / orderedCell)) - 0.5) * uOrdered * 0.5;
    l += (hash12(floor(px / ditherPx) + vec2(uSeed * 131.0, uSeed * 71.0)) - 0.5) * uNoise * 0.5;

    // --- Palette ---
    vec3 c;
    if (l < uThresholdDark) {
        c = hsv2rgb(uDarkHue + uHueShift, uDarkSat, uDarkVal);
    } else if (l < uThresholdLight) {
        c = hsv2rgb(uMidHue + uHueShift, uMidSat, uMidVal);
    } else {
        c = hsv2rgb(uLightHue + uHueShift, uLightSat, uLightVal);
    }

    vec3 original = texture(uSource, vSrcUv).rgb;
    fragColor = vec4(mix(original, c, uIntensity), 1.0);
}
