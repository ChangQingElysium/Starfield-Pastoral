package com.stardew.craft.client.weapon.firstperson;

import com.stardew.craft.client.weapon.glow.SoftFx;
import java.util.function.Function;
import org.joml.Matrix4f;

/**
 * The galaxy dagger's cut: a thin meteor with a comet head, four star tracks and stars that stay
 * longest. See {@link GalaxyDaggerPixels#starline}.
 */
final class StarlineSlash extends PixelSlash {
    StarlineSlash(BladeMotion.Clip clip, Function<Float, Matrix4f> itemAt, BladeRig.Anchors anchors, boolean mirror) {
        super(clip, itemAt, anchors, mirror);
    }

    @Override
    public float endTime() {
        return clip.cutEnd() + 420 * style.life();
    }

    @Override
    int heat(float age) {
        return SoftFx.ramp(age / 120, 0x9EE6FF, 0x8E7CFF, 0x4A2E9E);
    }

    @Override
    float haloStrength() {
        return 0.5f;
    }

    @Override
    float haloInner() {
        return 0.8f;
    }

    @Override
    int tipColor() {
        return 0x9EE6FF;
    }

    @Override
    int starColor() {
        return 0xFFFFFF;
    }

    @Override
    int[] palette() {
        return GalaxyPixels.PAL;
    }

    @Override
    float pixel(float a, float dpx, float t, float h, float clear, float pass) {
        float len = h * lenPx;
        return GalaxyDaggerPixels.starline(a, dpx, t, h, len, x -> width((float) x, len, h), cut, pass, clear, style);
    }
}
