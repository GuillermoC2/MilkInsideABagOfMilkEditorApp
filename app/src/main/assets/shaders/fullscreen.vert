#version 300 es
// Full-screen quad shared by every pass.
//  vUv    : GL convention (0,0 = bottom-left). Use it for render-target textures (uPrev).
//  vSrcUv : vertically flipped. Use it for the source photo, which is uploaded top row first.
// uFlipY = -1 flips the geometry so glReadPixels returns rows in Bitmap order (export).

layout(location = 0) in vec2 aPos;

uniform float uFlipY;

out vec2 vUv;
out vec2 vSrcUv;

void main() {
    vUv = aPos * 0.5 + 0.5;
    vSrcUv = vec2(vUv.x, 1.0 - vUv.y);
    gl_Position = vec4(aPos.x, aPos.y * uFlipY, 0.0, 1.0);
}
