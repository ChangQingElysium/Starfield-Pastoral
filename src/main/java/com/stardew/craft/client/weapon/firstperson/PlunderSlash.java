package com.stardew.craft.client.weapon.firstperson;

import com.stardew.craft.client.weapon.glow.SoftFx;
import com.stardew.craft.effect.ModMobEffects;
import java.util.function.Function;
import net.minecraft.client.Minecraft;
import org.joml.Matrix4f;

/**
 * The pirate sword's swing (「跳帮」): a steel band with a curving fuller that snaps into lengths from the tail, see
 * {@link PlunderPixels#slash}. The plunder's cut carries a blood edge; under fury the edge is hot iron.
 */
final class PlunderSlash extends PixelSlash {
    private final int edge;

    PlunderSlash(BladeMotion.Clip clip, Function<Float, Matrix4f> itemAt, BladeRig.Anchors anchors, boolean mirror) {
        super(clip, itemAt, anchors, mirror);
        var player = Minecraft.getInstance().player;
        boolean fury = player != null && player.hasEffect(ModMobEffects.FURY.get());
        edge = "desperate_plunder".equals(clip.name()) ? PlunderPixels.BLOOD : fury ? PlunderPixels.FURY : PlunderPixels.PLAIN;
    }

    @Override
    public float endTime() {
        return clip.cutEnd() + 820 * style.life();
    }

    @Override
    int heat(float age) {
        return SoftFx.ramp(age / 120, 0xF4F6FA, 0xC2C8D4, 0x707890);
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
        return edge == PlunderPixels.FURY ? 0xF08A30 : 0xE2E6EE;
    }

    @Override
    int starColor() {
        return 0xF4F6FA;
    }

    @Override
    int[] palette() {
        return PlunderPixels.PAL;
    }

    @Override
    float pixel(float a, float dpx, float t, float h, float clear, float pass) {
        float len = h * lenPx;
        return PlunderPixels.slash(a, dpx, t, h, len, x -> width((float) x, len, h), cut, pass, clear, style, edge);
    }
}
