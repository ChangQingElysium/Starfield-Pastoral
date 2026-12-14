package com.stardew.craft.client.weapon.firstperson;

import com.stardew.craft.client.weapon.glow.SoftFx;
import java.util.function.Function;
import org.joml.Matrix4f;

/**
 * The ossified blade's swing: a band of old bone that weathers into holes and drifting
 * dust. See
 * {@link OssifiedPixels#slash}.
 */
final class OssifiedSlash extends PixelSlash {
    OssifiedSlash(BladeMotion.Clip clip, Function<Float, Matrix4f> itemAt, BladeRig.Anchors anchors, boolean mirror) {
        super(clip, itemAt, anchors, mirror);
    }

    @Override
    public float endTime() {
        return clip.cutEnd() + 700 * style.life();
    }

    @Override
    int heat(float age) {
        return SoftFx.ramp(age / 150, 0xFFF4E6, 0xE0B888, 0x8A5A3A);
    }

    @Override
    float haloStrength() {
        return 0.3f;
    }

    @Override
    float haloInner() {
        return 0.75f;
    }

    @Override
    int tipColor() {
        return 0xFFD0E0;
    }

    @Override
    int starColor() {
        return 0xFFFFFF;
    }

    @Override
    int[] palette() {
        return OssifiedPixels.PAL;
    }

    @Override
    float pixel(float a, float dpx, float t, float h, float clear, float pass) {
        float len = h * lenPx;
        return OssifiedPixels.slash(a, dpx, t, h, len, x -> width((float) x, len, h), cut, pass, clear, style);
    }
}
