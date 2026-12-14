package com.stardew.craft.client.weapon.firstperson;

import com.mojang.blaze3d.vertex.PoseStack;
import com.stardew.craft.client.weapon.glow.SoftFx;
import java.util.function.Function;
import net.minecraft.client.renderer.MultiBufferSource;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/**
 * The dragontooth shiv's backhand rake: three parallel claw lines down the blade's path, bone white
 * at the head turning pink, purple and deep violet toward the tail, with a little purple dust; they
 * break into dashes before they dim. See {@link ShivPixels#claw}.
 */
final class ClawSlash extends PixelSlash {
    ClawSlash(BladeMotion.Clip clip, Function<Float, Matrix4f> itemAt, BladeRig.Anchors anchors, boolean mirror) {
        super(clip, itemAt, anchors, mirror);
    }

    @Override
    public float endTime() {
        return clip.cutEnd() + 300 * style.life();
    }

    @Override
    public void renderGlow(PoseStack pose, MultiBufferSource buffers, float t) {
        float tc = t - clip.cutStart();
        if (tc <= 0 || tc > cut + 60) return;
        Vector3f tip = sample(tips, Math.min(tc, cut));
        float fade = tc < cut ? Math.min(1, tc / 10) : 1 - (tc - cut) / 60;
        var out = buffers.getBuffer(SoftFx.Sprite.GLOW.add());
        Matrix4f m = pose.last().pose();
        SoftFx.billboard(out, m, tip, ViewBasis.right(), ViewBasis.up(), 0.13f, 0, 0xB070F0, 0.4f * fade);
        SoftFx.billboard(out, m, tip, ViewBasis.right(), ViewBasis.up(), 0.06f, 0, 0xFFE8F4, 0.35f * fade);
    }

    @Override
    int[] palette() {
        return ShivPixels.PAL;
    }

    @Override
    float pixel(float a, float dpx, float t, float h, float clear, float pass) {
        float len = h * lenPx;
        return ShivPixels.claw(a, dpx, t, h, len, x -> width((float) x, len, h), cut, pass, clear, style);
    }
}
