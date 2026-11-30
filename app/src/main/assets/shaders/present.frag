#version 300 es
// Built-in presentation pass (not part of any filter): draws the filtered result on screen
// and handles the before/after comparison so filters never have to.
// The viewport covers only the visible part of the (possibly zoomed) photo; uUvOffset/uUvScale
// map it back to texture coordinates of the whole photo.
precision highp float;

in vec2 vUv;
out vec4 fragColor;

uniform sampler2D uSource;
uniform sampler2D uPrev;        // final filter output
uniform float uSplit;           // 0..1: pixels left of this x show the original
uniform float uOriginalMix;     // 0..1: cross-fade to the original (press & hold)
uniform vec2 uUvOffset;         // GL convention (0,0 = bottom-left of the photo)
uniform vec2 uUvScale;

void main() {
    vec2 uv = uUvOffset + vUv * uUvScale;
    vec3 filtered = texture(uPrev, uv).rgb;
    vec3 original = texture(uSource, vec2(uv.x, 1.0 - uv.y)).rgb;
    vec3 c = uv.x < uSplit ? original : filtered;
    fragColor = vec4(mix(c, original, uOriginalMix), 1.0);
}
