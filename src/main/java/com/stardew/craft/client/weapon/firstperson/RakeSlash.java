package com.stardew.craft.client.weapon.firstperson;

import com.stardew.craft.client.weapon.glow.SoftFx;
import java.util.function.Function;
import org.joml.Matrix4f;

/**
 * The broken trident's swing: three tines raking through water. Three thin lanes, the broken middle
 * one short and dashed, a few drops between them, drops flung off the outer tine and rust flakes
 * falling off the inner one, outlasting the water. See {@link TridentPixels#rake}.
 */
final class RakeSlash extends PixelSlash {
    RakeSlash(BladeMotion.Clip clip, Function<Float, Matrix4f> itemAt, BladeRig.Anchors anchors, boolean mirror) {
        super(clip, itemAt, anchors, mirror);
    }

    @Override
    public float endTime() {
        return clip.cutEnd() + 420 * style.life();
    }

    @Override
    int heat(float age) {
        return SoftFx.ramp(age / 140, 0xCDF4E6, 0x5CBBA8, 0x2D6A72);
    }

    @Override
    float haloStrength() {
        return 0.25f;
    }

    @Override
    float haloInner() {
        return 0.7f;
    }

    @Override
    int tipColor() {
        return 0x92DCC8;
    }

    @Override
    int starColor() {
        return 0xF6FFFA;
    }

    @Override
    int[] palette() {
        return TridentPixels.PAL;
    }

    @Override
    float pixel(float a, float dpx, float t, float h, float clear, float pass) {
        float len = h * lenPx;
        return TridentPixels.rake(a, dpx, t, h, len, x -> width((float) x, len, h), cut, pass, clear, style);
    }
}
