package com.stardew.craft.client.weapon.firstperson;

import com.stardew.craft.client.weapon.glow.SoftFx;
import java.util.function.Function;
import org.joml.Matrix4f;

/** The meowmere's swing: the blade's prism light along the arc, glints and a paw print in it. See {@link RainbowPixels#slash}. */
final class RainbowSlash extends PixelSlash {
    RainbowSlash(BladeMotion.Clip clip, Function<Float, Matrix4f> itemAt, BladeRig.Anchors anchors, boolean mirror) {
        super(clip, itemAt, anchors, mirror);
    }

    @Override
    public float endTime() {
        return clip.cutEnd() + 800 * style.life();
    }

    @Override
    int heat(float age) {
        return SoftFx.ramp(age / 160, 0xFFFFFF, 0xE6F4FF, 0xE0CFFF);
    }

    @Override
    float haloStrength() {
        return 0.08f;
    }

    @Override
    float haloInner() {
        return 0.7f;
    }

    @Override
    int tipColor() {
        return 0xFFF4FF;
    }

    @Override
    int starColor() {
        return 0xFFFFFF;
    }

    @Override
    int[] palette() {
        return RainbowPixels.PAL;
    }

    @Override
    float pixel(float a, float dpx, float t, float h, float clear, float pass) {
        float len = h * lenPx;
        return RainbowPixels.slash(a, dpx, t, h, len, x -> width((float) x, len, h), cut, pass, clear, style);
    }
}
