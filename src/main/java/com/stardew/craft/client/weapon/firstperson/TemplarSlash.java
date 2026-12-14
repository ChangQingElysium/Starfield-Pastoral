package com.stardew.craft.client.weapon.firstperson;

import com.stardew.craft.client.weapon.glow.SoftFx;
import java.util.function.Function;
import org.joml.Matrix4f;

/**
 * The templar's blade's swing: a band of forged steel with a gold hairline and a sapphire rim, which
 * cools and breaks into falling steel chips; the counter cuts a gold and a sapphire arc at once. See
 * {@link TemplarPixels#slash}.
 */
final class TemplarSlash extends PixelSlash {
    TemplarSlash(BladeMotion.Clip clip, Function<Float, Matrix4f> itemAt, BladeRig.Anchors anchors, boolean mirror) {
        super(clip, itemAt, anchors, mirror);
    }

    @Override
    public float endTime() {
        return clip.cutEnd() + 700 * style.life();
    }

    @Override
    int heat(float age) {
        return SoftFx.ramp(age / 150, 0xF4F8FF, 0x9AA8BE, 0x3054B8);
    }

    @Override
    float haloStrength() {
        return 0.4f;
    }

    @Override
    float haloInner() {
        return 0.75f;
    }

    @Override
    int tipColor() {
        return 0x9CC4FF;
    }

    @Override
    int starColor() {
        return 0xFFFFFF;
    }

    @Override
    int[] palette() {
        return TemplarPixels.PAL;
    }

    @Override
    float pixel(float a, float dpx, float t, float h, float clear, float pass) {
        float len = h * lenPx;
        return TemplarPixels.slash(a, dpx, t, h, len, x -> width((float) x, len, h), cut, pass, clear, style);
    }
}
