#version 150

// The eternal collapse's black hole bends the world behind it: Lens is its centre in uv (x, y),
// the horizon's radius in screen heights (z) and the strength (w). Each pixel reads from nearer
// the centre by w·z²/L, so the view behind is pushed out into a ring round the horizon. Drawn
// before the hole itself, so only the world bends. Mirrors postFx in
// build/work/weapon-vfx-craft/preview/motion.html.

uniform sampler2D DiffuseSampler;
uniform vec2 ScreenSize;
uniform vec4 Lens;

out vec4 fragColor;

void main() {
    vec2 uv = gl_FragCoord.xy / ScreenSize;
    float asp = ScreenSize.x / ScreenSize.y;
    vec2 d = uv - Lens.xy;
    d.x *= asp;
    float l = max(length(d), 1e-4);
    vec2 dir = d / l;
    dir.x /= asp;
    vec2 lo = dir * min(Lens.w * Lens.z * Lens.z / l, l * 0.98);
    fragColor = vec4(texture(DiffuseSampler, uv - lo).rgb, 1.0);
}
