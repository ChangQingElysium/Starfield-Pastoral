package com.stardew.craft.client.weapon.firstperson;

import com.stardew.craft.client.weapon.glow.SoftFx;
import java.util.function.Function;
import org.joml.Matrix4f;

/** The steel falchion's swing: a band of mirror steel with a temper line and temper colours behind it. See {@link TemperPixels#slash}. */
final class TemperSlash extends PixelSlash {
    private final int mode;

    TemperSlash(BladeMotion.Clip clip, Function<Float, Matrix4f> itemAt, BladeRig.Anchors anchors, boolean mirror) {
        super(clip, itemAt, anchors, mirror);
        mode = FalchionHands.LINE.equals(clip.name()) ? TemperPixels.LINE : TemperPixels.BASIC;
    }

    @Override
    public float endTime() {
        return clip.cutEnd() + 640 * style.life();
    }

    @Override
    int heat(float age) {
        return SoftFx.ramp(age / 130, 0xFFFFFF, 0xFFF3C4, 0xD5D9E0);
    }

    @Override
    float haloStrength() {
        return mode == TemperPixels.LINE ? 0.1f : 0.07f;
    }

    @Override
    float haloInner() {
        return 0.7f;
    }

    @Override
    int tipColor() {
        return 0xF3DE9A;
    }

    @Override
    int starColor() {
        return 0xFFFFFF;
    }

    @Override
    int[] palette() {
        return TemperPixels.PAL;
    }

    @Override
    float pixel(float a, float dpx, float t, float h, float clear, float pass) {
        float len = h * lenPx;
        return TemperPixels.slash(a, dpx, t, h, len, x -> width((float) x, len, h), cut, pass, clear, style, mode);
    }
}
