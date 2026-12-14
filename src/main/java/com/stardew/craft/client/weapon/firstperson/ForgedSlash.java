package com.stardew.craft.client.weapon.firstperson;

import com.stardew.craft.client.weapon.glow.SoftFx;
import java.util.function.Function;
import org.joml.Matrix4f;

/**
 * The iron edge's swing: a broad band of hammered iron whose facets flake off as scale; the charged strike swings its
 * edge red-hot. See {@link ForgedPixels#slash}.
 */
final class ForgedSlash extends PixelSlash {
    private final boolean hot;

    ForgedSlash(BladeMotion.Clip clip, Function<Float, Matrix4f> itemAt, BladeRig.Anchors anchors, boolean mirror) {
        super(clip, itemAt, anchors, mirror);
        hot = IronEdgeHands.FURY.equals(clip.name());
    }

    @Override
    public float endTime() {
        return clip.cutEnd() + 820 * style.life();
    }

    @Override
    int heat(float age) {
        return hot ? SoftFx.ramp(age / 160, 0xFFF6D0, 0xFFB648, 0xC24A22) : SoftFx.ramp(age / 150, 0xFFFFFF, 0xCFD0D6, 0x7C7E8E);
    }

    @Override
    float haloStrength() {
        return hot ? 0.14f : 0.06f;
    }

    @Override
    float haloInner() {
        return 0.75f;
    }

    @Override
    int tipColor() {
        return hot ? 0xFFE08A : 0xF2F2EC;
    }

    @Override
    int starColor() {
        return hot ? 0xFFF0B8 : 0xFFFFFF;
    }

    @Override
    int[] palette() {
        return ForgedPixels.PAL;
    }

    @Override
    float pixel(float a, float dpx, float t, float h, float clear, float pass) {
        float len = h * lenPx;
        return ForgedPixels.slash(a, dpx, t, h, len, x -> width((float) x, len, h), cut, pass, clear, style, hot);
    }
}
