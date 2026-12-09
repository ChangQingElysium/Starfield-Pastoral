#version 150

#moj_import <fog.glsl>

// Enhanced tier of the weapon effect glow. The atlas already carries the shape, ramp and
// dither of the base tier; this pass only adds motion inside the shape, on the atlas pixel
// grid and in hard steps, so both tiers keep the same silhouette and timing.
uniform sampler2D Sampler0;
uniform sampler2D Sampler1;

uniform vec4 ColorModulator;
uniform float FogStart;
uniform float FogEnd;
uniform float VfxTime;

in float vertexDistance;
in vec4 vertexColor;
in vec2 texCoord0;

out vec4 fragColor;

void main() {
    vec4 texel = texture(Sampler0, texCoord0);
    if (texel.a < 0.5) {
        discard;
    }
    vec2 cell = floor(texCoord0 * vec2(textureSize(Sampler0, 0)));
    vec2 drift = floor(vec2(VfxTime * 23.0, VfxTime * -17.0));
    vec4 noise = texture(Sampler1, fract((cell + drift + 0.5) / 64.0));

    // The two core steps stay solid; outer steps break along cell edges and a few heat up.
    float outer = 1.0 - step(0.72, dot(texel.rgb, vec3(0.299, 0.587, 0.114)));
    if (outer > 0.0 && noise.g < 0.22) {
        discard;
    }
    float lift = outer * step(0.86, noise.a);
    vec3 colour = texel.rgb + lift * (vec3(1.0) - texel.rgb) * 0.5;
    fragColor = vec4(colour, 1.0) * vertexColor * ColorModulator * linear_fog_fade(vertexDistance, FogStart, FogEnd);
}
