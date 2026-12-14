package com.stardew.craft.client.weapon.firstperson;

import com.stardew.craft.client.weapon.glow.SoftFx;
import java.util.function.Function;
import org.joml.Matrix4f;

/**
 * The wicked kris's swing: a serpent, a wavy band of dark scales with a venom edge, that sheds
 * its scales and leaks venom inward as it goes. See {@link VenomPixels#slash}.
 */
final class VenomSlash extends PixelSlash {
    VenomSlash(BladeMotion.Clip clip, Function<Float, Matrix4f> itemAt, BladeRig.Anchors anchors, boolean mirror) {
        super(clip, itemAt, anchors, mirror);
    }

    @Override
    public float endTime() {
        return clip.cutEnd() + 620 * style.life();
    }

    @Override
    int heat(float age) {
        return SoftFx.ramp(age / 150, 0xE8FF9A, 0x74C84E, 0x4A354C);
    }

    @Override
    float haloStrength() {
        return 0.22f;
    }

    @Override
    float haloInner() {
        return 0.75f;
    }

    @Override
    int tipColor() {
        return 0xB6E85A;
    }

    @Override
    int starColor() {
        return 0xE8FF9A;
    }

    @Override
    int[] palette() {
        return VenomPixels.PAL;
    }

    @Override
    float pixel(float a, float dpx, float t, float h, float clear, float pass) {
        float len = h * lenPx;
        return VenomPixels.slash(a, dpx, t, h, len, x -> width((float) x, len, h), cut, pass, clear, style);
    }
}
