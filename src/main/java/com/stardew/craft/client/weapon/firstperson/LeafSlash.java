package com.stardew.craft.client.weapon.firstperson;

import com.stardew.craft.client.weapon.glow.SoftFx;
import java.util.function.Function;
import org.joml.Matrix4f;

/**
 * The forest sword's swing: the cut lashes out half of a long leaf, woody midrib on the outer edge,
 * veins and a serrated rim inward, which turns yellow and falls apart in flakes. See
 * {@link ForestPixels#slash}.
 */
final class LeafSlash extends PixelSlash {
    LeafSlash(BladeMotion.Clip clip, Function<Float, Matrix4f> itemAt, BladeRig.Anchors anchors, boolean mirror) {
        super(clip, itemAt, anchors, mirror);
    }

    @Override
    public float endTime() {
        return clip.cutEnd() + 680 * style.life();
    }

    @Override
    int heat(float age) {
        return SoftFx.ramp(age / 150, 0xE6F4A0, 0x86C858, 0x2E6E4A);
    }

    @Override
    float haloStrength() {
        return 0.42f;
    }

    @Override
    float haloInner() {
        return 0.75f;
    }

    @Override
    int tipColor() {
        return 0xC8E878;
    }

    @Override
    int starColor() {
        return 0xFFFCE4;
    }

    @Override
    int[] palette() {
        return ForestPixels.PAL;
    }

    @Override
    float pixel(float a, float dpx, float t, float h, float clear, float pass) {
        float len = h * lenPx;
        return ForestPixels.slash(a, dpx, t, h, len, x -> width((float) x, len, h), cut, pass, clear, style);
    }
}
