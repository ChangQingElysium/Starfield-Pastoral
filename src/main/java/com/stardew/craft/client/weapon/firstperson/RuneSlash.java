package com.stardew.craft.client.weapon.firstperson;

import com.stardew.craft.client.weapon.glow.SoftFx;
import java.util.function.Function;
import org.joml.Matrix4f;

/** The dwarf sword's swing: a thick bronze band with molten-gold runes. See {@link RunePixels#slash}. */
final class RuneSlash extends PixelSlash {
    private final int mode;

    RuneSlash(BladeMotion.Clip clip, Function<Float, Matrix4f> itemAt, BladeRig.Anchors anchors, boolean mirror) {
        super(clip, itemAt, anchors, mirror);
        mode = DwarfHands.GUARD.equals(clip.name()) ? RunePixels.GUARD : DwarfHands.FORTRESS.equals(clip.name()) ? RunePixels.SLAM : RunePixels.BASIC;
    }

    @Override
    public float endTime() {
        return clip.cutEnd() + 470 * style.life();
    }

    @Override
    int heat(float age) {
        return SoftFx.ramp(age / 130, 0xFFFFFF, 0xFFF2B0, 0xF7CF5A);
    }

    @Override
    float haloStrength() {
        return mode == RunePixels.BASIC ? 0.08f : 0.12f;
    }

    @Override
    float haloInner() {
        return 0.7f;
    }

    @Override
    int tipColor() {
        return 0xFFF2B0;
    }

    @Override
    int starColor() {
        return 0xFFFFFF;
    }

    @Override
    int[] palette() {
        return RunePixels.PAL;
    }

    @Override
    float pixel(float a, float dpx, float t, float h, float clear, float pass) {
        float len = h * lenPx;
        return RunePixels.slash(a, dpx, t, h, len, x -> width((float) x, len, h), cut, pass, clear, style, mode);
    }
}
