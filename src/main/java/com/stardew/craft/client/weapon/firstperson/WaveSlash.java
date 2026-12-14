package com.stardew.craft.client.weapon.firstperson;

import com.stardew.craft.client.weapon.glow.SoftFx;
import java.util.function.Function;
import org.joml.Matrix4f;

/**
 * Neptune's glaive's swing: the blade sweeps out a breaking wave. A foam lip along the outer edge
 * with hand-drawn curls hanging off a row of uneven crests, a body lit at the face and deepening
 * inward with a few streaks flowing to the tail, a ragged foam back; once the blade has passed the
 * wave breaks into lace and bubbles that pop one by one. See {@link NeptunePixels#slash}.
 */
final class WaveSlash extends PixelSlash {
    WaveSlash(BladeMotion.Clip clip, Function<Float, Matrix4f> itemAt, BladeRig.Anchors anchors, boolean mirror) {
        super(clip, itemAt, anchors, mirror);
    }

    @Override
    public float endTime() {
        return clip.cutEnd() + 640 * style.life();
    }

    @Override
    int heat(float age) {
        return SoftFx.ramp(age / 150, 0xE2FFF8, 0x6AD4E6, 0x2F64AA);
    }

    @Override
    float haloStrength() {
        return 0.35f;
    }

    @Override
    float haloInner() {
        return 0.8f;
    }

    @Override
    int tipColor() {
        return 0x9AF0EC;
    }

    @Override
    int starColor() {
        return 0xFFFFFF;
    }

    @Override
    int[] palette() {
        return NeptunePixels.PAL;
    }

    @Override
    float pixel(float a, float dpx, float t, float h, float clear, float pass) {
        float len = h * lenPx;
        return NeptunePixels.slash(a, dpx, t, h, len, x -> width((float) x, len, h), cut, pass, clear, style);
    }
}
