package com.stardew.craft.client.weapon.firstperson;

import com.stardew.craft.client.weapon.glow.SoftFx;
import java.util.function.Function;
import org.joml.Matrix4f;

/**
 * The infinity dagger's cut, "opening a seam": space is cut open along the blade's path and closes
 * behind it. See {@link InfinityDaggerPixels#seam}.
 */
final class SeamSlash extends PixelSlash {
    SeamSlash(BladeMotion.Clip clip, Function<Float, Matrix4f> itemAt, BladeRig.Anchors anchors, boolean mirror) {
        super(clip, itemAt, anchors, mirror);
    }

    @Override
    public float endTime() {
        return clip.cutEnd() + 560 * style.life();
    }

    @Override
    int heat(float age) {
        return SoftFx.ramp(age / 150, 0xF0E4FF, 0xC09AF4, 0x7A48D0);
    }

    @Override
    float haloStrength() {
        return 0.5f;
    }

    @Override
    float haloInner() {
        return 0.85f;
    }

    @Override
    int tipColor() {
        return 0xD8C0FF;
    }

    @Override
    int starColor() {
        return 0xFFFFFF;
    }

    @Override
    int[] palette() {
        return InfinityDaggerPixels.PAL;
    }

    @Override
    float pixel(float a, float dpx, float t, float h, float clear, float pass) {
        float len = h * lenPx;
        return InfinityDaggerPixels.seam(a, dpx, t, len, width(a, len, h), pass, clear, style.seed(), style.life());
    }
}
