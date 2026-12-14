package com.stardew.craft.client.weapon.firstperson;

import com.stardew.craft.client.weapon.glow.SoftFx;
import java.util.function.Function;
import org.joml.Matrix4f;
/**
 * The steel smallsword's swing: a narrow polished band per cut ({@link SmallswordPixels#slash}), its edge flickering,
 * a mirror line down the middle and a gleam running down it; no halo under it, only a small capped cold glint at the
 * point.
 */
final class SmallswordSlash extends PixelSlash {
    private final int mode;

    SmallswordSlash(BladeMotion.Clip clip, Function<Float, Matrix4f> itemAt, BladeRig.Anchors anchors, boolean mirror) {
        super(clip, itemAt, anchors, mirror);
        String n = clip.name();
        mode = "flick".equals(n) ? SmallswordPixels.FLICK : "lunge".equals(n) ? SmallswordPixels.LUNGE
                : n.startsWith("light_counter") ? SmallswordPixels.COUNTER : SmallswordPixels.THRUST;
    }

    @Override
    public float endTime() {
        return clip.cutEnd() + 480 * style.life();
    }

    @Override
    int heat(float age) {
        return SoftFx.ramp(age / 160, 0xF4F8FF, 0xAEBDD2, 0x5F6D8C);
    }

    @Override
    float haloStrength() {
        return 0;
    }

    @Override
    float glintMax() {
        return 0.04f;
    }

    @Override
    float haloInner() {
        return 0.75f;
    }

    @Override
    int tipColor() {
        return 0xD6E2F0;
    }

    @Override
    int starColor() {
        return 0xF4F8FF;
    }

    @Override
    int[] palette() {
        return SmallswordPixels.PAL;
    }

    @Override
    float pixel(float a, float dpx, float t, float h, float clear, float pass) {
        float len = h * lenPx;
        return SmallswordPixels.slash(a, dpx, t, h, len, x -> width((float) x, len, h), cut, pass, clear, style, mode);
    }
}
