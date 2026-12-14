package com.stardew.craft.client.weapon.firstperson;

import com.stardew.craft.client.weapon.glow.SoftFx;
import java.util.function.Function;
import org.joml.Matrix4f;

/**
 * The rusty sword's swing: a notched steel band per cut ({@link RustPixels#slash}), a small capped cold glint at the
 * tip and no glow under the band. The rust scales that come off the point as the cut ends are 3D and live in the world
 * ({@link com.stardew.craft.client.weapon.glow.RustFlakeFx#swing}).
 */
final class RustSlash extends PixelSlash {
    private final int mode;

    RustSlash(BladeMotion.Clip clip, Function<Float, Matrix4f> itemAt, BladeRig.Anchors anchors, boolean mirror) {
        super(clip, itemAt, anchors, mirror);
        String n = clip.name();
        mode = "drag".equals(n) ? RustPixels.DRAG : "chop".equals(n) ? RustPixels.RISE : n.startsWith("tetanus") ? RustPixels.STRIKE : RustPixels.HACK;
    }

    @Override
    public float endTime() {
        return clip.cutEnd() + 820 * style.life();
    }

    @Override
    int heat(float age) {
        return SoftFx.ramp(age / 120, 0xF2F4F6, 0xB4B7BE, 0x6E717C);
    }

    @Override
    float haloStrength() {
        return 0;
    }

    @Override
    float glintMax() {
        return 0.045f;
    }

    @Override
    int tipColor() {
        return 0xD8DADF;
    }

    @Override
    int starColor() {
        return 0xF2F4F6;
    }

    @Override
    int[] palette() {
        return RustPixels.PAL;
    }

    @Override
    float pixel(float a, float dpx, float t, float h, float clear, float pass) {
        float len = h * lenPx;
        return RustPixels.slash(a, dpx, t, h, len, x -> width((float) x, len, h), cut, pass, clear, style, mode);
    }
}
