package com.stardew.craft.client.weapon.firstperson;

import static com.stardew.craft.client.weapon.glow.PixelNoise.h32;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.stardew.craft.client.weapon.WeaponEffectRenderTypes;
import com.stardew.craft.client.weapon.glow.SoftFx;
import java.util.function.Function;
import net.minecraft.client.renderer.MultiBufferSource;
import org.joml.Matrix4f;
import org.joml.Vector3f;

import com.stardew.craft.port.PortVertex;
/**
 * The dwarf dagger's swing: a hammered copper band per mining move ({@link CopperPixels#slash}), a faint warm glow under
 * it only while its tips are molten, and two or three copper sparks flung off the point that fall away.
 */
final class CopperSlash extends PixelSlash {
    private static final float SPARK = 1 / 32f, G = 7f;
    private final int mode;
    private final Vector3f sparkFrom, sparkDir;

    CopperSlash(BladeMotion.Clip clip, Function<Float, Matrix4f> itemAt, BladeRig.Anchors anchors, boolean mirror) {
        super(clip, itemAt, anchors, mirror);
        mode = "hook".equals(clip.name()) ? CopperPixels.HOOK : "jab".equals(clip.name()) ? CopperPixels.JAB : CopperPixels.CHOP;
        int n = tips.size();
        sparkFrom = new Vector3f(tips.get(n - 1));
        Vector3f d = new Vector3f(tips.get(n - 1)).sub(tips.get(Math.max(0, n - 4)));
        sparkDir = d.lengthSquared() < 1e-8f ? new Vector3f(0, 0, -1) : d.normalize();
    }

    @Override
    public float endTime() {
        return clip.cutEnd() + 640 * style.life();
    }

    @Override
    int heat(float age) {
        return SoftFx.ramp(age / 120, 0xFFF3C8, 0xFFB566, 0xC4664A);
    }

    @Override
    float haloStrength() {
        return 0.05f;
    }

    @Override
    float haloInner() {
        return 0.6f;
    }

    @Override
    float glintMax() {
        return 0.05f;
    }

    @Override
    int tipColor() {
        return 0xFFD996;
    }

    @Override
    int starColor() {
        return 0xFFF3C8;
    }

    @Override
    int[] palette() {
        return CopperPixels.PAL;
    }

    @Override
    float pixel(float a, float dpx, float t, float h, float clear, float pass) {
        float len = h * lenPx;
        return CopperPixels.slash(a, dpx, t, h, len, x -> width((float) x, len, h), cut, pass, clear, style, mode);
    }

    @Override
    public void render(PoseStack pose, MultiBufferSource buffers, float t) {
        super.render(pose, buffers, t);
        // Sparks off the point as the cut ends: carried on along the cut, lifted, then falling; gold cooling to copper
        float age = t - clip.cutEnd();
        if (age < 0 || age > 380) return;
        VertexConsumer out = buffers.getBuffer(WeaponEffectRenderTypes.PROJECTILE_BODY);
        Matrix4f m = pose.last().pose();
        int count = mode == CopperPixels.JAB ? 2 : 3;
        int sd = style.seed() * 53;
        for (int i = 0; i < count; i++) {
            float life = 200 + 100 * (float) h32(i, 1, sd);
            if (age > life) continue;
            float s = age / 1000f;
            float speed = 0.45f + 0.35f * (float) h32(i, 2, sd), up = 0.4f + 0.4f * (float) h32(i, 3, sd);
            float side = ((float) h32(i, 4, sd) - 0.5f) * 0.6f;
            Vector3f p = new Vector3f(sparkDir).mul(speed * s).add(sparkFrom).add(side * s, up * s - 0.5f * G * s * s, 0);
            int rgb = age < life * 0.35f ? 0xFFD996 : age < life * 0.7f ? 0xFFB566 : 0xE58A5C;
            float h = SPARK * (age > life - 60 ? 0.5f : 1);
            int r = rgb >> 16 & 255, g = rgb >> 8 & 255, b = rgb & 255;
            PortVertex.of(out).addVertex(m, p.x - h, p.y - h, p.z).setColor(r, g, b, 255).endVertex();
            PortVertex.of(out).addVertex(m, p.x + h, p.y - h, p.z).setColor(r, g, b, 255).endVertex();
            PortVertex.of(out).addVertex(m, p.x + h, p.y + h, p.z).setColor(r, g, b, 255).endVertex();
            PortVertex.of(out).addVertex(m, p.x - h, p.y + h, p.z).setColor(r, g, b, 255).endVertex();
        }
        if (buffers instanceof MultiBufferSource.BufferSource src) src.endBatch(WeaponEffectRenderTypes.PROJECTILE_BODY);
    }
}
