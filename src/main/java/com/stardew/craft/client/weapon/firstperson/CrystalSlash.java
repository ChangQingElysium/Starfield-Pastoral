package com.stardew.craft.client.weapon.firstperson;

import com.stardew.craft.client.weapon.glow.SoftFx;
import java.util.function.Function;
import org.joml.Matrix4f;

/**
 * The crystal dagger's swing: a thin sliver of crystal that splits along cleavage lines and falls
 * apart cell by cell. See {@link CrystalPixels#slash}.
 */
final class CrystalSlash extends PixelSlash {
    CrystalSlash(BladeMotion.Clip clip, Function<Float, Matrix4f> itemAt, BladeRig.Anchors anchors, boolean mirror) {
        super(clip, itemAt, anchors, mirror);
    }

    @Override
    public float endTime() {
        return clip.cutEnd() + 560 * style.life();
    }

    @Override
    int heat(float age) {
        return SoftFx.ramp(age / 150, 0xF6FFFE, 0x9CF3EE, 0x4E707C);
    }

    @Override
    float haloStrength() {
        return 0.26f;
    }

    @Override
    float haloInner() {
        return 0.75f;
    }

    @Override
    int tipColor() {
        return 0xB4F4F0;
    }

    @Override
    int starColor() {
        return 0xFFFFFF;
    }

    @Override
    int[] palette() {
        return CrystalPixels.PAL;
    }

    @Override
    float pixel(float a, float dpx, float t, float h, float clear, float pass) {
        float len = h * lenPx;
        return CrystalPixels.slash(a, dpx, t, h, len, x -> width((float) x, len, h), cut, pass, clear, style);
    }
}
