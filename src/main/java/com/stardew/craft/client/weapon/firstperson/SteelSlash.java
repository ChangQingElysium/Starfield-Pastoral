package com.stardew.craft.client.weapon.firstperson;

import com.mojang.blaze3d.vertex.PoseStack;
import com.stardew.craft.client.weapon.glow.SoftFx;
import java.util.function.Function;
import net.minecraft.client.renderer.MultiBufferSource;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/**
 * The carving knife's back-cut: the katana's crescent band along the tip's path, painted as
 * light on steel instead of fire, with only a faint cold glow riding the tip.
 */
final class SteelSlash extends PixelSlash {
    SteelSlash(BladeMotion.Clip clip, Function<Float, Matrix4f> itemAt, BladeRig.Anchors anchors, boolean mirror) {
        super(clip, itemAt, anchors, mirror);
    }

    @Override
    public float endTime() {
        return clip.cutEnd() + 380;
    }

    @Override
    public void renderGlow(PoseStack pose, MultiBufferSource buffers, float t) {
        float tc = t - clip.cutStart();
        if (tc <= 0 || tc > cut + 50) return;
        Vector3f tip = sample(tips, Math.min(tc, cut));
        float fade = tc < cut ? Math.min(1, tc / 10) : 1 - (tc - cut) / 50;
        SoftFx.billboard(buffers.getBuffer(SoftFx.Sprite.GLOW.add()), pose.last().pose(), tip,
                ViewBasis.right(), ViewBasis.up(), 0.12f, 0, 0xD8E8FF, 0.3f * fade);
    }

    @Override
    int[] palette() {
        return KnifePixels.PAL;
    }

    @Override
    float pixel(float a, float dpx, float t, float h, float clear, float pass) {
        float len = h * lenPx;
        return KnifePixels.crescent(a, dpx, t, len, x -> width((float) x, len, h), cut, pass, clear, style);
    }
}
