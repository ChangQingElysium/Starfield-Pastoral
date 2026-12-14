#version 150

// The galaxy judgement's landing shock: each wave is a ring (x, y: centre in uv; z: radius in
// screen heights; w: strength) that pushes the frame outward, split into red and blue at its
// edge (never into bare green), and a pale radial flash. Mirrors postFx in build/work/weapon-vfx-craft/preview/motion.html.

uniform sampler2D DiffuseSampler;
uniform vec2 ScreenSize;
uniform vec4 Wave0;
uniform vec4 Wave1;
uniform vec4 Wave2;
uniform vec3 Flash;

out vec4 fragColor;

vec2 push(vec4 wv, vec2 uv, float asp) {
    if (wv.w <= 0.0) return vec2(0.0);
    vec2 d = uv - wv.xy;
    d.x *= asp;
    float l = length(d);
    float k = wv.w * exp(-pow((l - wv.z) / (0.03 + 0.18 * wv.z), 2.0));
    vec2 dir = l > 1e-4 ? d / l : vec2(0.0);
    dir.x /= asp;
    return dir * k * 0.035;
}

void main() {
    vec2 uv = gl_FragCoord.xy / ScreenSize;
    float asp = ScreenSize.x / ScreenSize.y;
    vec2 off = push(Wave0, uv, asp) + push(Wave1, uv, asp) + push(Wave2, uv, asp);
    vec2 cd = off * 0.2;
    vec3 m = texture(DiffuseSampler, uv - off).rgb;
    vec3 c = m;
    c.r = texture(DiffuseSampler, uv - off - cd).r;
    c.b = texture(DiffuseSampler, uv - off + cd).b;
    // Splitting red from blue leaves bare green wherever a thin bright line (white or gold pixels)
    // shifts off its own red and blue: green may stand above red and blue only as far as it did
    // in the unsplit pixel, so grass stays green and white pixels never turn green.
    c.g = min(c.g, max(c.r, c.b) + max(0.0, m.g - max(m.r, m.b)));
    vec2 fd = uv - Flash.xy;
    fd.x *= asp;
    float fl = Flash.z * exp(-dot(fd, fd) / 0.09);
    fragColor = vec4(c + vec3(0.7, 0.88, 1.0) * fl, 1.0);
}
