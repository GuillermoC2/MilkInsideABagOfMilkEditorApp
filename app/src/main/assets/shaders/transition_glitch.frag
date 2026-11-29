#version 300 es
// Glitch + pixel transition between two filtered images (preview only, not a filter).
//   uFrom: last frame of the previous filter   uTo: current frame of the new filter
// Over the transition (uProgress 0 -> 1):
//   - the image pixelates more and more until the midpoint, then resolves again;
//   - random horizontal slices jump sideways, changing on a choppy "frame" clock;
//   - RGB channels split horizontally;
//   - the new image replaces the old one block by block (random order).
precision highp float;

in vec2 vUv;
out vec4 fragColor;

uniform sampler2D uFrom;
uniform sampler2D uTo;
uniform vec2 uResolution;   // output size in pixels
uniform float uRefScale;    // min(w, h) / 1080
uniform float uProgress;    // 0..1
uniform float uSeed;        // different pattern each transition

const float PI = 3.14159265;
const float MAX_BLOCK = 28.0;     // max pixel block, reference pixels
const float GLITCH_FPS = 14.0;    // how many times per transition the glitch pattern changes
const float MAX_SHIFT = 0.18;     // max horizontal slice displacement (fraction of width)
const float RGB_SPLIT = 10.0;     // max channel split, reference pixels

float hash12(vec2 p) {
    uvec2 q = uvec2(ivec2(p)) * uvec2(1597334673u, 3812015801u);
    uint n = (q.x ^ q.y) * 1597334673u;
    return float(n) * (1.0 / 4294967296.0);
}

vec3 pick(vec2 uv, bool useTo) {
    return useTo ? texture(uTo, uv).rgb : texture(uFrom, uv).rgb;
}

void main() {
    float p = clamp(uProgress, 0.0, 1.0);
    float peak = sin(p * PI);                       // 0 -> 1 -> 0
    float tick = floor(p * GLITCH_FPS);             // choppy clock
    vec2 px = vUv * uResolution;

    // --- Pixelation: block size grows in power-of-two-ish steps towards the midpoint ---
    float block = max(1.0, floor(peak * peak * MAX_BLOCK / 4.0) * 4.0 * uRefScale);
    vec2 cell = floor(px / block);
    vec2 uv = (cell + 0.5) * block / uResolution;

    // --- Horizontal glitch slices ---
    float sliceH = max(block, 6.0 * uRefScale) * (1.0 + floor(hash12(vec2(tick, uSeed)) * 4.0));
    float slice = floor(px.y / sliceH);
    float r = hash12(vec2(slice + uSeed * 13.0, tick));
    float shifted = step(1.0 - peak * 0.55, r);     // more slices glitch near the midpoint
    uv.x += shifted * (hash12(vec2(slice, tick + 91.0)) - 0.5) * 2.0 * MAX_SHIFT * peak;

    // --- Which image: blocks switch to the new filter in random order (glitched slices flip early) ---
    float order = hash12(floor(px / max(block, 8.0 * uRefScale)) + vec2(uSeed * 7.0, 3.0));
    bool useTo = order < smoothstep(0.1, 0.9, p) || (shifted > 0.5 && r > 0.5 && p > 0.3);

    // --- RGB split ---
    vec2 split = vec2(RGB_SPLIT * uRefScale * peak / uResolution.x, 0.0);
    vec3 c = vec3(
        pick(uv + split, useTo).r,
        pick(uv, useTo).g,
        pick(uv - split, useTo).b);

    // --- Occasional bright / dark scan bars on glitched slices ---
    float bar = hash12(vec2(slice, tick + 17.0));
    if (shifted > 0.5 && bar > 0.85) c = mix(c, vec3(1.0) - c, 0.6 * peak);

    fragColor = vec4(c, 1.0);
}
