package com.stardew.craft.client.weapon.firstperson;

import com.stardew.craft.client.weapon.glow.SoftFx;
import java.util.function.Function;
import org.joml.Matrix4f;

/**
 * The yeti tooth's swing: an ice-white edge over a faceted blue band with prisms, motes and cold
 * lines inside, breaking into chips as it goes. A cold cyan halo under it and a white star on the
 * tip. See {@link YetiPixels#frost}.
 */
final class FrostSlash extends PixelSlash {
    FrostSlash(BladeMotion.Clip clip, Function<Float, Matrix4f> itemAt, BladeRig.Anchors anchors, boolean mirror) {
        super(clip, itemAt, anchors, mirror);
    }

    @Override
    public float endTime() {
        return clip.cutEnd() + 380 * style.life();
    }

    @Override
    int heat(float age) {
        return SoftFx.ramp(age / 150, 0x2CB4FF, 0x1C78E8, 0x1A3AA8);
    }

    @Override
    float haloStrength() {
        return 0.6f;
    }

    @Override
    float haloInner() {
        return 0.7f;
    }

    @Override
    int tipColor() {
        return 0x48C4FA;
    }

    @Override
    int starColor() {
        return 0xF0FCFF;
    }

    @Override
    int[] palette() {
        return YetiPixels.PAL;
    }

    @Override
    float pixel(float a, float dpx, float t, float h, float clear, float pass) {
        float len = h * lenPx;
        return YetiPixels.frost(a, dpx, t, h, len, x -> width((float) x, len, h), cut, pass, clear, style);
    }
}
