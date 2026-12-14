#version 150

// Each cell of the mask: G which part and which way it faces (part * 4 + facing, 0 = empty); R, B
// and A the depth, 24 bits. The crumble line climbs in steps a sixteenth of a block wide.
// Mirrors maskMat in build/work/weapon-vfx-craft/preview/gdagger_leap.html.

uniform float ClipH;

in vec3 local;
in float code;

out vec4 fragColor;

float hs(vec2 p) {
    return fract(sin(dot(p, vec2(127.1, 311.7))) * 43758.5453);
}

void main() {
    vec2 col = floor(local.xz * 16.0);
    float j = floor(hs(col) * 3.0) / 16.0;
    if (local.y < ClipH + j) discard;
    float z = gl_FragCoord.z * 255.0;
    float hi = floor(z);
    float b = fract(z) * 255.0;
    float mid = floor(b);
    float lo = floor(fract(b) * 255.0 + 0.5);
    fragColor = vec4(hi / 255.0, code, mid / 255.0, min(lo, 255.0) / 255.0);
}
