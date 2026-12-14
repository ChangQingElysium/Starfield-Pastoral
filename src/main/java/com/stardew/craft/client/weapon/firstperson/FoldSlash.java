package com.stardew.craft.client.weapon.firstperson;

import com.stardew.craft.client.weapon.glow.SoftFx;
import java.util.function.Function;
import org.joml.Matrix4f;

/** The claymore's swing: a band of folded steel; fold-back's return has a doubled edge. See {@link FoldPixels#slash}. */
final class FoldSlash extends PixelSlash {
    private final int mode;

    FoldSlash(BladeMotion.Clip clip, Function<Float, Matrix4f> itemAt, BladeRig.Anchors anchors, boolean mirror) {
        super(clip, itemAt, anchors, mirror);
        mode = ClaymoreHands.RETURN.equals(clip.name()) ? FoldPixels.RETURN : ClaymoreHands.OUT.equals(clip.name()) ? FoldPixels.OUT : FoldPixels.BASIC;
    }

    @Override
    public float endTime() {
        return clip.cutEnd() + (mode == FoldPixels.OUT ? 1250 : 820) * style.life();
    }

    @Override
    int heat(float age) {
        return SoftFx.ramp(age / 150, 0xFFFFFF, 0xD2DAE8, 0x8894B8);
    }

    @Override
    float haloStrength() {
        return mode == FoldPixels.RETURN ? 0.1f : 0.07f;
    }

    @Override
    float haloInner() {
        return 0.7f;
    }

    @Override
    int tipColor() {
        return 0xF4F3EC;
    }

    @Override
    int starColor() {
        return 0xFFFFFF;
    }

    @Override
    int[] palette() {
        return FoldPixels.PAL;
    }

    @Override
    float width(float a, float length, float h) {
        if (mode != FoldPixels.RETURN) return super.width(a, length, h);
        if (a < 0 || a > length) return 0;
        float beak = (float) Math.pow(Math.min(1, a / headPx), 0.8);
        return wPx * (0.6f + 0.4f * h) * beak;
    }

    @Override
    float pixel(float a, float dpx, float t, float h, float clear, float pass) {
        float len = h * lenPx;
        return FoldPixels.slash(a, dpx, t, h, len, x -> width((float) x, len, h), cut, pass, clear, style, mode);
    }
}
