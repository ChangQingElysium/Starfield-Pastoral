package com.stardew.craft.client.weapon.firstperson;

import com.stardew.craft.client.weapon.glow.SoftFx;
import java.util.function.Function;
import org.joml.Matrix4f;

/**
 * The elf blade's flick: a thin crescent of moonlight with a short gold sheen behind its head, dew
 * sliding off its inner edge and a firefly or two drifting off. See {@link ElfPixels#moon}.
 */
final class MoonSlash extends PixelSlash {
    MoonSlash(BladeMotion.Clip clip, Function<Float, Matrix4f> itemAt, BladeRig.Anchors anchors, boolean mirror) {
        super(clip, itemAt, anchors, mirror);
    }

    @Override
    public float endTime() {
        return clip.cutEnd() + 620 * style.life();
    }

    @Override
    int heat(float age) {
        return SoftFx.ramp(age / 130, 0xFFFDF0, 0xAEE2B0, 0x469A86);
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
        return 0xC8F0C0;
    }

    @Override
    int starColor() {
        return 0xFFFDF0;
    }

    @Override
    int[] palette() {
        return ElfPixels.PAL;
    }

    @Override
    float pixel(float a, float dpx, float t, float h, float clear, float pass) {
        float len = h * lenPx;
        return ElfPixels.moon(a, dpx, t, h, len, x -> width((float) x, len, h), cut, pass, clear, style);
    }
}
