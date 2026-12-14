package com.stardew.craft.client.weapon.firstperson;

import com.stardew.craft.client.weapon.glow.SoftFx;
import java.util.function.Function;
import org.joml.Matrix4f;

/**
 * The tempered broadsword's swing: a band of steel fresh off the forge, cooling from white heat
 * through orange and red to dark iron, its edge passing through the temper colours, throwing
 * sparks. See {@link ForgePixels#slash}.
 */
final class ForgeSlash extends PixelSlash {
    ForgeSlash(BladeMotion.Clip clip, Function<Float, Matrix4f> itemAt, BladeRig.Anchors anchors, boolean mirror) {
        super(clip, itemAt, anchors, mirror);
    }

    @Override
    public float endTime() {
        return clip.cutEnd() + 760 * style.life();
    }

    @Override
    int heat(float age) {
        return SoftFx.ramp(age / 150, 0xFFF6D8, 0xFF9A2E, 0x6E1C14);
    }

    @Override
    float haloStrength() {
        return 0.34f;
    }

    @Override
    float haloInner() {
        return 0.75f;
    }

    @Override
    int tipColor() {
        return 0xFFD45A;
    }

    @Override
    int starColor() {
        return 0xFFF6D8;
    }

    @Override
    int[] palette() {
        return ForgePixels.PAL;
    }

    @Override
    float pixel(float a, float dpx, float t, float h, float clear, float pass) {
        float len = h * lenPx;
        return ForgePixels.slash(a, dpx, t, h, len, x -> width((float) x, len, h), cut, pass, clear, style);
    }
}
