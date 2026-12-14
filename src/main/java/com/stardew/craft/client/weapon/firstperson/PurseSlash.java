package com.stardew.craft.client.weapon.firstperson;

import com.stardew.craft.client.weapon.glow.SoftFx;
import java.util.function.Function;
import org.joml.Matrix4f;

/** The burglar's shank's swing: a steel band with a seam of red stitches. See {@link PursePixels#slash}. */
final class PurseSlash extends PixelSlash {
    private final int mode;

    PurseSlash(BladeMotion.Clip clip, Function<Float, Matrix4f> itemAt, BladeRig.Anchors anchors, boolean mirror) {
        super(clip, itemAt, anchors, mirror);
        mode = BurglarHands.THRUST.equals(clip.name()) ? PursePixels.THRUST : PursePixels.BASIC;
    }

    @Override
    public float endTime() {
        return clip.cutEnd() + 520 * style.life();
    }

    @Override
    int heat(float age) {
        return SoftFx.ramp(age / 130, 0xF6F7FA, 0xD9DCE5, 0xB4B8C6);
    }

    @Override
    float haloStrength() {
        return mode == PursePixels.BASIC ? 0.06f : 0.1f;
    }

    @Override
    float haloInner() {
        return 0.7f;
    }

    @Override
    int tipColor() {
        return 0xD9DCE5;
    }

    @Override
    int starColor() {
        return 0xFFFFFF;
    }

    @Override
    int[] palette() {
        return PursePixels.PAL;
    }

    @Override
    float pixel(float a, float dpx, float t, float h, float clear, float pass) {
        float len = h * lenPx;
        return PursePixels.slash(a, dpx, t, h, len, wPx * (0.55f + 0.45f * h), x -> width((float) x, len, h), cut, pass, clear, style, mode);
    }
}
