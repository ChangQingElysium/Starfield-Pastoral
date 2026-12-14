package com.stardew.craft.client.weapon.firstperson;

import com.stardew.craft.client.weapon.glow.SoftFx;
import java.util.function.Function;
import org.joml.Matrix4f;

/** The wind spire's swing: a cyan-white band with two curling streams. See {@link WindPixels#slash}. */
final class WindSlash extends PixelSlash {
    private final int mode;

    WindSlash(BladeMotion.Clip clip, Function<Float, Matrix4f> itemAt, BladeRig.Anchors anchors, boolean mirror) {
        super(clip, itemAt, anchors, mirror);
        mode = WindSpireHands.THRUST.equals(clip.name()) ? WindPixels.THRUST : WindPixels.BASIC;
    }

    @Override
    public float endTime() {
        return clip.cutEnd() + 520 * style.life();
    }

    @Override
    int heat(float age) {
        return SoftFx.ramp(age / 130, 0xFFFFFF, 0xE6F6F2, 0xC2EAE3);
    }

    @Override
    float haloStrength() {
        return mode == WindPixels.BASIC ? 0.06f : 0.1f;
    }

    @Override
    float haloInner() {
        return 0.7f;
    }

    @Override
    int tipColor() {
        return 0xE6F6F2;
    }

    @Override
    int starColor() {
        return 0xFFFFFF;
    }

    @Override
    int[] palette() {
        return WindPixels.PAL;
    }

    @Override
    float pixel(float a, float dpx, float t, float h, float clear, float pass) {
        float len = h * lenPx;
        return WindPixels.slash(a, dpx, t, h, len, wPx * (0.55f + 0.45f * h), x -> width((float) x, len, h), cut, pass, clear, style, mode);
    }
}
