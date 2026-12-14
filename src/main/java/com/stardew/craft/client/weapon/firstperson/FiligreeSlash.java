package com.stardew.craft.client.weapon.firstperson;

import com.stardew.craft.client.weapon.glow.SoftFx;
import java.util.function.Function;
import org.joml.Matrix4f;

/**
 * The silver saber's swing: a band of polished silver whose highlight goes first and which crumbles into specks from
 * the tip back; foldback cuts carry a sapphire back line. See {@link FiligreePixels#slash}.
 */
final class FiligreeSlash extends PixelSlash {
    FiligreeSlash(BladeMotion.Clip clip, Function<Float, Matrix4f> itemAt, BladeRig.Anchors anchors, boolean mirror) {
        super(clip, itemAt, anchors, mirror);
    }

    @Override
    public float endTime() {
        return clip.cutEnd() + 820 * style.life();
    }

    @Override
    int heat(float age) {
        return SoftFx.ramp(age / 150, 0xFFFFFF, 0xC8DCF4, 0x8CA0C0);
    }

    @Override
    float haloStrength() {
        return 0.08f;
    }

    @Override
    float haloInner() {
        return 0.75f;
    }

    @Override
    int tipColor() {
        return 0xEEF4FA;
    }

    @Override
    int starColor() {
        return 0xFFFFFF;
    }

    @Override
    int[] palette() {
        return FiligreePixels.PAL;
    }

    @Override
    float pixel(float a, float dpx, float t, float h, float clear, float pass) {
        float len = h * lenPx;
        return FiligreePixels.slash(a, dpx, t, h, len, x -> width((float) x, len, h), cut, pass, clear, style, SilverSaberHands.isSkill(clip.name()));
    }
}
