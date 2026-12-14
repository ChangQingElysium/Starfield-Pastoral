package com.stardew.craft.client.weapon.firstperson;

import com.stardew.craft.client.weapon.glow.SoftFx;
import java.util.function.Function;
import org.joml.Matrix4f;

/**
 * The dark sword's swing: a band of ghostly jade steel that dims into wisps; while the
 * blade drinks, its edge runs with blood. See
 * {@link DarkPixels#slash}.
 */
final class DarkSlash extends PixelSlash {
    private final boolean blood;

    DarkSlash(BladeMotion.Clip clip, Function<Float, Matrix4f> itemAt, BladeRig.Anchors anchors, boolean mirror) {
        super(clip, itemAt, anchors, mirror);
        this.blood = DarkSwordHands.drinking();
    }

    @Override
    public float endTime() {
        return clip.cutEnd() + 700 * style.life();
    }

    @Override
    int heat(float age) {
        return SoftFx.ramp(age / 150, 0xEAFFF0, 0x8FAB96, 0x343C3F);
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
        return 0xCCF1D5;
    }

    @Override
    int starColor() {
        return 0xFFFFFF;
    }

    @Override
    int[] palette() {
        return DarkPixels.PAL;
    }

    @Override
    float pixel(float a, float dpx, float t, float h, float clear, float pass) {
        float len = h * lenPx;
        return DarkPixels.slash(a, dpx, t, h, len, x -> width((float) x, len, h), cut, pass, clear, style, blood);
    }
}
