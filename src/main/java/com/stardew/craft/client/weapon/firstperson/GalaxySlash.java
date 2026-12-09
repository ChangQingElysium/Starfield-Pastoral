package com.stardew.craft.client.weapon.firstperson;

import com.stardew.craft.client.weapon.glow.SoftFx;
import java.util.function.Function;
import org.joml.Matrix4f;

/**
 * The galaxy sword's swing: the blade cuts the sky open. A white-to-blue edge with a comet head,
 * a magenta lining, and inside a rift of clumped night with dashed orbits, short meteors and stars
 * that close from the inside out; the stars blink out last. See {@link GalaxyPixels#slash}.
 */
final class GalaxySlash extends PixelSlash {
    GalaxySlash(BladeMotion.Clip clip, Function<Float, Matrix4f> itemAt, BladeRig.Anchors anchors, boolean mirror) {
        super(clip, itemAt, anchors, mirror);
    }

    @Override
    public float endTime() {
        return clip.cutEnd() + 420 * style.life();
    }

    @Override
    int heat(float age) {
        return SoftFx.ramp(age / 150, 0x8E7CFF, 0x6A44D8, 0x2E2275);
    }

    @Override
    float haloStrength() {
        return 0.38f;
    }

    @Override
    float haloInner() {
        return 0.7f;
    }

    @Override
    int tipColor() {
        return 0x8F7CFF;
    }

    @Override
    int starColor() {
        return 0xF4FAFF;
    }

    @Override
    int[] palette() {
        return GalaxyPixels.PAL;
    }

    @Override
    float pixel(float a, float dpx, float t, float h, float clear, float pass) {
        float len = h * lenPx;
        return GalaxyPixels.slash(a, dpx, t, h, len, x -> width((float) x, len, h), cut, pass, clear, style);
    }
}
