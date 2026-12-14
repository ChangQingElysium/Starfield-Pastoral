package com.stardew.craft.client.weapon.firstperson;

import com.stardew.craft.client.weapon.glow.SoftFx;
import java.util.function.Function;
import org.joml.Matrix4f;

/** The iron dirk's swing: a narrow band of cold iron. See {@link ColdIronPixels#slash}. */
final class ColdIronSlash extends PixelSlash {
    private final int mode;

    ColdIronSlash(BladeMotion.Clip clip, Function<Float, Matrix4f> itemAt, BladeRig.Anchors anchors, boolean mirror) {
        super(clip, itemAt, anchors, mirror);
        mode = IronDirkHands.THRUST.equals(clip.name()) ? ColdIronPixels.THRUST : ColdIronPixels.BASIC;
    }

    @Override
    public float endTime() {
        return clip.cutEnd() + 380 * style.life();
    }

    @Override
    int heat(float age) {
        return SoftFx.ramp(age / 130, 0xFFFFFF, 0xE9EEF4, 0xC6CED8);
    }

    @Override
    float haloStrength() {
        return mode == ColdIronPixels.BASIC ? 0.06f : 0.1f;
    }

    @Override
    float haloInner() {
        return 0.7f;
    }

    @Override
    int tipColor() {
        return 0xE9EEF4;
    }

    @Override
    int starColor() {
        return 0xFFFFFF;
    }

    @Override
    int[] palette() {
        return ColdIronPixels.PAL;
    }

    @Override
    float pixel(float a, float dpx, float t, float h, float clear, float pass) {
        float len = h * lenPx;
        return ColdIronPixels.slash(a, dpx, t, h, len, x -> width((float) x, len, h), cut, pass, clear, style, mode);
    }
}
