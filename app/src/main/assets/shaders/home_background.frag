#version 300 es
// Animated home-screen background in the style of the logo: wavy contour bands (teal fill with
// pink outlines, dark gaps) cut from a slowly flowing, domain-warped noise field, then dimmed
// towards the app background so it never competes with the content.
// Rendered at one texel per UI pixel and scaled up without filtering (pixel-art look).
precision highp float;

out vec4 fragColor;

uniform vec2 uResolution;   // render target size in texels (= UI pixels)
uniform float uTime;        // seconds (wrapped by the renderer)
uniform vec2 uSeed;         // random per launch: a different pattern every time
uniform vec3 uFill;         // logo teal
uniform vec3 uLine;         // logo pink
uniform vec3 uBackground;   // app background: gaps and dim target
uniform float uDim;         // 0..1: how much the colours are pulled towards uBackground

// ---- Tunables ----------------------------------------------------------------------------
const float SCALE = 1.8;    // pattern frequency across the screen width (higher = smaller shapes)
const float BANDS = 8.0;    // contour bands across the field's range (higher = more stripes)
const int OCTAVES = 2;      // noise detail (more = rougher, less liquid)
const float WARP = 1.6;     // how much the field flows into itself (more = curlier)
const float FILL = 0.5;     // filled fraction of each band (rest = dark gap)
const float LINE_PX = 1.0;  // outline width in UI pixels
const float SPEED = 0.02;   // flow speed (field units per second)

float hash(vec2 p) {
    p = fract(p * vec2(123.34, 456.21));
    p += dot(p, p + 45.32);
    return fract(p.x * p.y);
}

float noise(vec2 p) {
    vec2 i = floor(p);
    vec2 f = fract(p);
    vec2 u = f * f * (3.0 - 2.0 * f);
    return mix(mix(hash(i), hash(i + vec2(1.0, 0.0)), u.x),
               mix(hash(i + vec2(0.0, 1.0)), hash(i + vec2(1.0, 1.0)), u.x), u.y);
}

float fbm(vec2 p) {
    float v = 0.0;
    float a = 0.5;
    mat2 rot = mat2(0.8, 0.6, -0.6, 0.8);
    for (int i = 0; i < OCTAVES; i++) {
        v += a * noise(p);
        p = rot * p * 2.0 + 17.0;
        a *= 0.5;
    }
    return v;
}

void main() {
    vec2 p = gl_FragCoord.xy / uResolution.x * SCALE + uSeed;
    float t = uTime * SPEED;

    // Domain warping: the field flows into itself, giving liquid, melting shapes like the logo.
    vec2 q = vec2(fbm(p + vec2(0.0, t)), fbm(p + vec2(5.2, 1.3) - t));
    vec2 r = vec2(fbm(p + WARP * q + vec2(1.7, 9.2) + 0.7 * t),
                  fbm(p + WARP * q + vec2(8.3, 2.8) - 0.6 * t));
    float v = fbm(p + WARP * r) * BANDS;

    // Position inside the current band and distance (in pixels) to its two edges.
    float s = fract(v);
    float px = max(fwidth(v), 1e-4);
    float edge = min(min(s, 1.0 - s), abs(s - FILL)) / px;

    vec3 c = s < FILL ? uFill : uBackground;
    if (edge < LINE_PX) c = uLine;
    fragColor = vec4(mix(c, uBackground, uDim), 1.0);
}
