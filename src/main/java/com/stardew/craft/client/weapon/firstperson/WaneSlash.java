package com.stardew.craft.client.weapon.firstperson;

import com.stardew.craft.client.weapon.glow.SoftFx;
import java.util.function.Function;
import org.joml.Matrix4f;

/**
 * The cutlass's swing: a band of sea with curling foam on its edge; the foam goes first, then the band from the tip
 * back. See {@link WanePixels#slash}.
 */
final class WaneSlash extends PixelSlash {
    WaneSlash(BladeMotion.Clip clip, Function<Float, Matrix4f> itemAt, BladeRig.Anchors anchors, boolean mirror) {
        super(clip, itemAt, anchors, mirror);
    }

    @Override
    public float endTime() {
        return clip.cutEnd() + 800 * style.life();
    }

    @Override
    int heat(float age) {
        return SoftFx.ramp(age / 150, 0xEEF8F0, 0xA8E4D8, 0x3A9FB0);
    }

    @Override
    float haloStrength() {
        return 0.08f;
    }

    @Override
    float haloInner() {
        return 0.75f;
    }

    @Override
    int tipColor() {
        return 0xEEF8F0;
    }

    @Override
    int starColor() {
        return 0xFFFFFF;
    }

    @Override
    int[] palette() {
        return WanePixels.PAL;
    }

    @Override
    float pixel(float a, float dpx, float t, float h, float clear, float pass) {
        float len = h * lenPx;
        return WanePixels.slash(a, dpx, t, h, len, x -> width((float) x, len, h), cut, pass, clear, style);
    }
}
