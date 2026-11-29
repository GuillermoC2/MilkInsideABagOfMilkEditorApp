#version 300 es
// Built-in presentation pass (not part of any filter): draws the filtered result on screen
// and handles the before/after comparison so filters never have to.
precision highp float;

in vec2 vUv;
in vec2 vSrcUv;
out vec4 fragColor;

uniform sampler2D uSource;
uniform sampler2D uPrev;        // final filter output, same size as the viewport
uniform float uSplit;           // 0..1: pixels left of this x show the original
uniform float uOriginalMix;     // 0..1: cross-fade to the original (press & hold)

void main() {
    vec3 filtered = texture(uPrev, vUv).rgb;
    vec3 original = texture(uSource, vSrcUv).rgb;
    vec3 c = vUv.x < uSplit ? original : filtered;
    fragColor = vec4(mix(c, original, uOriginalMix), 1.0);
}
