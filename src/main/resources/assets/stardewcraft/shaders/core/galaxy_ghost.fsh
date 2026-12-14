#version 150

// The galaxy dagger's departure silhouette on the screen, one mask cell a block of screen pixels:
// a lit rim where it meets the open view (white above, ice cyan at the sides, lilac below), the
// edge of a nearer limb where it overlaps a farther one, and inside a starfield fixed to the view
// direction, a step brighter on top faces and darker below. The cell's own depth goes to the depth
// test, so whatever stands in front hides it and leaves no rim.
// Mirrors comp in build/work/weapon-vfx-craft/preview/gdagger_leap.html.

uniform sampler2D Mask;
uniform vec2 ScreenSize;
uniform vec2 MaskSize;
uniform vec3 CamR;
uniform vec3 CamU;
uniform vec3 CamF;
uniform vec2 TanH;
uniform float Ppr;
uniform float Time;
uniform float Flash;

out vec4 fragColor;

float hs(vec2 p) {
    return fract(sin(dot(p, vec2(127.1, 311.7))) * 43758.5453);
}

float vn(vec2 p) {
    vec2 i = floor(p), f = fract(p);
    f = f * f * (3.0 - 2.0 * f);
    return mix(mix(hs(i), hs(i + vec2(1, 0)), f.x), mix(hs(i + vec2(0, 1)), hs(i + vec2(1, 1)), f.x), f.y);
}

vec4 T(vec2 c) {
    if (c.x < 0.0 || c.y < 0.0 || c.x >= MaskSize.x || c.y >= MaskSize.y) return vec4(0.0);
    return texelFetch(Mask, ivec2(c), 0);
}

float codeOf(vec4 o) {
    return floor(o.g * 255.0 + 0.5);
}

bool ghost(vec4 o) {
    return codeOf(o) >= 4.0;
}

float depthOf(vec4 o) {
    return (floor(o.r * 255.0 + 0.5) + (floor(o.b * 255.0 + 0.5) + floor(o.a * 255.0 + 0.5) / 255.0) / 255.0) / 255.0;
}

// Not part of the silhouette: the rim lights against it.
float E(vec2 c) {
    return ghost(T(c)) ? 0.0 : 1.0;
}

// The neighbour is another part of the silhouette and farther away: this cell is the nearer part's edge.
float F(float part, float depth, vec2 c) {
    vec4 o = T(c);
    if (!ghost(o)) return 0.0;
    return (floor(codeOf(o) / 4.0) != part && depthOf(o) > depth + 0.000002) ? 1.0 : 0.0;
}

void main() {
    vec2 c = floor(gl_FragCoord.xy / ScreenSize * MaskSize);
    vec4 me = T(c);
    if (!ghost(me)) discard;
    float code = codeOf(me), part = floor(code / 4.0), facing = code - part * 4.0;
    float depth = depthOf(me);
    gl_FragDepth = depth;
    float lit = facing < 0.5 ? 1.0 : facing < 1.5 ? 0.2 : facing < 2.5 ? 0.55 : 0.7;

    float up = E(c + vec2(0, 1)), dn = E(c - vec2(0, 1)), lf = E(c - vec2(1, 0)), rt = E(c + vec2(1, 0));
    vec3 col;
    if (up + dn + lf + rt > 0.0) {
        col = up > 0.0 ? vec3(1.0) : (lf + rt > 0.0 ? vec3(0.58, 0.86, 1.0) : vec3(0.75, 0.54, 0.95));
        if (up > 0.0 && lf + rt > 0.0) col = vec3(0.80, 0.95, 1.0);
        fragColor = vec4(mix(col, vec3(1.0), Flash), 1.0);
        return;
    }
    float fu = F(part, depth, c + vec2(0, 1));
    float fo = F(part, depth, c - vec2(0, 1)) + F(part, depth, c - vec2(1, 0)) + F(part, depth, c + vec2(1, 0));
    if (fu + fo > 0.0) {
        col = fu > 0.0 ? vec3(0.58, 0.86, 1.0) : vec3(0.62, 0.42, 0.92);
        fragColor = vec4(mix(col, vec3(1.0), Flash), 1.0);
        return;
    }
    float r2 = E(c + vec2(0, 2)) + E(c - vec2(0, 2)) + E(c + vec2(2, 0)) + E(c - vec2(2, 0));
    vec2 ndc = (c + 0.5) / MaskSize * 2.0 - 1.0;
    vec3 d = normalize(CamF + CamR * ndc.x * TanH.x + CamU * ndc.y * TanH.y);
    vec2 sp = vec2(atan(d.x, -d.z), asin(clamp(d.y, -1.0, 1.0)));
    vec2 cell = ScreenSize / MaskSize;
    vec2 sc = floor(sp * Ppr / cell.y);
    float n = 0.62 * vn(sc * 0.07 + vec2(Time * 0.5, 0.0)) + 0.38 * vn(sc * 0.17 - vec2(0.0, Time * 0.8)) + (lit - 0.62) * 0.45;
    col = n < 0.42 ? vec3(0.03, 0.02, 0.10) : n < 0.56 ? vec3(0.08, 0.05, 0.24) : n < 0.7 ? vec3(0.18, 0.10, 0.44)
            : n < 0.84 ? vec3(0.36, 0.20, 0.66) : vec3(0.55, 0.38, 0.92);
    if (r2 > 0.0 && hs(c + vec2(7.0, 3.0)) > 0.45) col = vec3(0.45, 0.27, 0.78);
    float h = hs(sc);
    if (h > 0.965) col = h > 0.992 ? vec3(1.0) : h > 0.98 ? vec3(0.62, 0.9, 1.0) : vec3(0.79, 0.64, 1.0);
    if (h > 0.992 && hs(sc + floor(Time * 2.5)) > 0.6) col = vec3(0.62, 0.9, 1.0);
    col = mix(col, vec3(0.85, 0.95, 1.0), Flash * 0.6);
    fragColor = vec4(col, 1.0);
}
