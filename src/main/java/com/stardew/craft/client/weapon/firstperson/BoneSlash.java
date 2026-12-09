package com.stardew.craft.client.weapon.firstperson;

import com.mojang.blaze3d.vertex.PoseStack;
import java.util.function.Function;
import net.minecraft.client.renderer.MultiBufferSource;
import org.joml.Matrix4f;

/**
 * The femur's swing: a thick fan of bone light along the end's path, in the colours of the bone
 * sprite, with no glow. See {@link BonePixels#fan}.
 */
final class BoneSlash extends PixelSlash {
    BoneSlash(BladeMotion.Clip clip, Function<Float, Matrix4f> itemAt, BladeRig.Anchors anchors, boolean mirror) {
        super(clip, itemAt, anchors, mirror);
        headPx = 5;
    }

    @Override
    public float endTime() {
        return clip.cutEnd() + 260;
    }

    @Override
    public void renderGlow(PoseStack pose, MultiBufferSource buffers, float t) {}

    @Override
    int[] palette() {
        return BonePixels.PAL;
    }

    @Override
    float pixel(float a, float dpx, float t, float h, float clear, float pass) {
        float len = h * lenPx;
        return BonePixels.fan(a, dpx, t, len, x -> width((float) x, len, h), pass, clear, style.seed(), style.life());
    }
}
