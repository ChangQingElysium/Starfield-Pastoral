package com.stardew.craft.client.weapon.firstperson;

import com.stardew.craft.client.weapon.glow.SoftFx;
import java.util.function.Function;
import org.joml.Matrix4f;

/** The shadow dagger's swing: the lit limb of a dark moon. See {@link EclipsePixels#slash}. */
final class EclipseSlash extends PixelSlash {
    private final int mode;

    EclipseSlash(BladeMotion.Clip clip, Function<Float, Matrix4f> itemAt, BladeRig.Anchors anchors, boolean mirror) {
        super(clip, itemAt, anchors, mirror);
        mode = ShadowDaggerHands.THRUST.equals(clip.name()) ? EclipsePixels.THRUST : EclipsePixels.BASIC;
    }

    @Override
    public float endTime() {
        return clip.cutEnd() + 460 * style.life();
    }

    @Override
    int heat(float age) {
        return SoftFx.ramp(age / 130, 0xFBF7FF, 0xE3D6F7, 0xBBA4E6);
    }

    @Override
    float haloStrength() {
        return mode == EclipsePixels.BASIC ? 0.06f : 0.1f;
    }

    @Override
    float haloInner() {
        return 0.7f;
    }

    @Override
    int tipColor() {
        return 0xE3D6F7;
    }

    @Override
    int starColor() {
        return 0xFFFFFF;
    }

    @Override
    int[] palette() {
        return EclipsePixels.PAL;
    }

    @Override
    float pixel(float a, float dpx, float t, float h, float clear, float pass) {
        float len = h * lenPx;
        return EclipsePixels.slash(a, dpx, t, h, len, x -> width((float) x, len, h), cut, pass, clear, style, mode);
    }
}
