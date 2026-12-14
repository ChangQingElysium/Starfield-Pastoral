package com.stardew.craft.client.weapon.firstperson;

import com.stardew.craft.client.weapon.glow.SoftFx;
import java.util.function.Function;
import org.joml.Matrix4f;

/** The bone sword's swing: an ivory band with vertebrae along its back that cracks and falls in pieces. See {@link BoneSawPixels#slash}. */
final class BoneSawSlash extends PixelSlash {
    BoneSawSlash(BladeMotion.Clip clip, Function<Float, Matrix4f> itemAt, BladeRig.Anchors anchors, boolean mirror) {
        super(clip, itemAt, anchors, mirror);
    }

    @Override
    public float endTime() {
        return clip.cutEnd() + 820 * style.life();
    }

    @Override
    int heat(float age) {
        return SoftFx.ramp(age / 150, 0xFFFFFF, 0xFCF8EC, 0xB8AE9E);
    }

    @Override
    float haloStrength() {
        return 0.07f;
    }

    @Override
    float haloInner() {
        return 0.7f;
    }

    @Override
    int tipColor() {
        return 0xFBFBF6;
    }

    @Override
    int starColor() {
        return 0xFFFFFF;
    }

    @Override
    int[] palette() {
        return BoneSawPixels.PAL;
    }

    @Override
    float pixel(float a, float dpx, float t, float h, float clear, float pass) {
        float len = h * lenPx;
        return BoneSawPixels.slash(a, dpx, t, h, len, x -> width((float) x, len, h), cut, pass, clear, style, BoneSwordHands.FRACTURE.equals(clip.name()));
    }
}
