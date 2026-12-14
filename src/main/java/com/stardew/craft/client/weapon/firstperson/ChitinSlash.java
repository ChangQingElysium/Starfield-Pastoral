package com.stardew.craft.client.weapon.firstperson;

import com.stardew.craft.client.weapon.glow.SoftFx;
import java.util.function.Function;
import org.joml.Matrix4f;

/** The insect head's swing: a band of overlapping chitin plates in structural colour. See {@link ChitinPixels#slash}. */
final class ChitinSlash extends PixelSlash {
    private final int mode;

    ChitinSlash(BladeMotion.Clip clip, Function<Float, Matrix4f> itemAt, BladeRig.Anchors anchors, boolean mirror) {
        super(clip, itemAt, anchors, mirror);
        mode = InsectHands.DASH.equals(clip.name()) ? ChitinPixels.DASH : ChitinPixels.BASIC;
    }

    @Override
    public float endTime() {
        return clip.cutEnd() + 620 * style.life();
    }

    @Override
    int heat(float age) {
        return SoftFx.ramp(age / 130, 0xFFFFFF, 0xDDEFF2, 0xC2A6E8);
    }

    @Override
    float haloStrength() {
        return mode == ChitinPixels.DASH ? 0.1f : 0.07f;
    }

    @Override
    float haloInner() {
        return 0.7f;
    }

    @Override
    int tipColor() {
        return 0xF6B3CE;
    }

    @Override
    int starColor() {
        return 0xFFFFFF;
    }

    @Override
    int[] palette() {
        return ChitinPixels.PAL;
    }

    @Override
    float pixel(float a, float dpx, float t, float h, float clear, float pass) {
        float len = h * lenPx;
        return ChitinPixels.slash(a, dpx, t, h, len, x -> width((float) x, len, h), cut, pass, clear, style, mode);
    }
}
