package com.stardew.craft.client.weapon.firstperson;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.stardew.craft.StardewCraft;
import com.stardew.craft.client.weapon.glow.SoftFx;
import java.util.function.Function;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.ResourceLocation;
import org.joml.Matrix4f;
import org.joml.Vector2f;
import org.joml.Vector3f;

import com.stardew.craft.port.PortVertex;
/**
 * The dragontooth shiv's stab: a hooked fang shot out of the tip along the blade on a broken purple
 * shaft, and a camera-facing bite just past it whose two holes tear the way the blade rips out.
 * Painted by {@link ShivPixels#fangNeedle} and {@link ShivPixels#bite} on 20 ms frames; laid out as
 * {@link NeedleTrail}.
 */
final class ShivNeedleTrail implements BladeTrail {
    private static final float PPB = PixelSlash.PPB, FRAME_MS = 20;
    /** How far the spear reaches past the tip, in blocks. */
    private static final float REACH = 0.9f;
    /** The puncture sits this far past the tip where the thrust lands, drawn at this scale. */
    private static final float PUNCT_AT = 0.3f, PUNCT_SCALE = 1.4f;
    private static int serial;

    private final BladeMotion.Clip clip;
    private final Function<Float, Matrix4f> itemAt;
    private final BladeRig.Anchors anchors;
    private final boolean mirror;
    private final float land;
    /** The way the bite tears on the board, x right and y down. */
    private final double tearX, tearY;
    private final int cols;
    private final DynamicTexture spear, punct;
    private final ResourceLocation spearLocation, punctLocation;
    private float punctFrame = Float.NaN;

    ShivNeedleTrail(BladeMotion.Clip clip, Function<Float, Matrix4f> itemAt, BladeRig.Anchors anchors, boolean mirror) {
        this.clip = clip;
        this.itemAt = itemAt;
        this.anchors = anchors;
        this.mirror = mirror;
        land = Math.max(1, clip.contact() - clip.cutStart());
        cols = (int) Math.ceil(REACH * PPB) + 2;
        spear = new DynamicTexture(cols, ShivPixels.BITE_ROWS, true);
        punct = new DynamicTexture(ShivPixels.BITE, ShivPixels.BITE, true);
        int id = serial++;
        spearLocation = new ResourceLocation(StardewCraft.MODID, "dynamic/shiv_needle_" + id);
        punctLocation = new ResourceLocation(StardewCraft.MODID, "dynamic/shiv_bite_" + id);
        var textures = Minecraft.getInstance().getTextureManager();
        textures.register(spearLocation, spear);
        textures.register(punctLocation, punct);
        // The tip's travel on screen just after contact, unless the clip names the tear.
        float[] given = clip.slash() == null ? null : clip.slash().tear();
        double tx, ty;
        if (given != null) {
            tx = given[0];
            ty = given[1];
        } else {
            Vector3f a = tipAt(clip.contact()), b = tipAt(Math.min(clip.contact() + 30, clip.length()));
            tx = b.x / -Math.min(b.z, -0.05f) - a.x / -Math.min(a.z, -0.05f);
            ty = -(b.y / -Math.min(b.z, -0.05f) - a.y / -Math.min(a.z, -0.05f));
            if (Math.hypot(tx, ty) < 1.0E-3) {
                tx = -0.7;
                ty = 0.7;
            }
        }
        double l = Math.hypot(tx, ty);
        tearX = tx / l;
        tearY = ty / l;
    }

    private Vector3f tipAt(float t) {
        Vector3f tip = BladeRig.point(itemAt.apply(t), anchors.tip());
        if (mirror) tip.x = -tip.x;
        return tip;
    }

    /** Tip and blade direction at {@code tc} ms into the cut, held once the thrust has landed. */
    private Vector3f[] at(float tc) {
        Matrix4f item = itemAt.apply(clip.cutStart() + Math.min(tc, land));
        Vector3f tip = BladeRig.point(item, anchors.tip()), grip = BladeRig.point(item, anchors.grip());
        if (mirror) {
            tip.x = -tip.x;
            grip.x = -grip.x;
        }
        return new Vector3f[] {tip, new Vector3f(tip).sub(grip).normalize()};
    }

    @Override
    public float endTime() {
        return clip.contact() + 160;
    }

    @Override
    public Vector2f screenDirection() {
        Vector3f[] pd = at(land);
        Vector3f p = pd[0], q = new Vector3f(pd[0]).add(pd[1]);
        Vector2f dir = new Vector2f(p.x / -Math.min(p.z, -0.05f) - q.x / -Math.min(q.z, -0.05f),
                p.y / -Math.min(p.z, -0.05f) - q.y / -Math.min(q.z, -0.05f)).negate();
        return dir.lengthSquared() < 1.0E-8f ? new Vector2f(-0.8f, -0.6f) : dir.normalize();
    }

    @Override
    public void renderGlow(PoseStack pose, MultiBufferSource buffers, float t) {
        float tc = t - clip.cutStart();
        if (tc <= 0 || tc > land + 60) return;
        float k = tc < land ? tc / land : 1 - (tc - land) / 60;
        Vector3f[] pd = at(tc);
        Vector3f c = new Vector3f(pd[1]).mul(REACH * easeOut(Math.min(1, tc / land))).add(pd[0]);
        SoftFx.billboard(buffers.getBuffer(SoftFx.Sprite.GLOW.add()), pose.last().pose(), c,
                ViewBasis.right(), ViewBasis.up(), 0.1f, 0, 0xC070F0, 0.35f * k);
    }

    @Override
    public void render(PoseStack pose, MultiBufferSource buffers, float t) {
        float tc = t - clip.cutStart();
        if (tc <= 0 || t > endTime()) return;
        Matrix4f m = pose.last().pose();
        renderPunct(m, buffers, tc);
        if (tc > land + 70) return;
        Vector3f[] pd = at(tc);
        Vector3f p = pd[0], d = pd[1];
        float reach = REACH * easeOut(Math.min(1, tc / land)), length = reach * PPB;
        if (length < 1) return;
        paintSpear((float) Math.floor(tc / FRAME_MS) * FRAME_MS, length);
        Vector3f head = new Vector3f(d).mul(reach).add(p);
        Vector3f mid = new Vector3f(head).add(p).mul(0.5f);
        // Rows run toward the top of the screen, so the lit side of the point faces up.
        Vector3f across = new Vector3f(d).cross(new Vector3f(mid).normalize());
        if (across.lengthSquared() < 1.0E-10f) return;
        if (across.y < 0) across.negate();
        across.normalize(ShivPixels.BITE_ROWS / PPB / 2);
        float u1 = length / cols;
        quad(buffers.getBuffer(RenderType.text(spearLocation)), m,
                new Vector3f(head).add(across), 0, 0, new Vector3f(head).sub(across), 0, 1,
                new Vector3f(p).sub(across), u1, 1, new Vector3f(p).add(across), u1, 0);
    }

    private void renderPunct(Matrix4f m, MultiBufferSource buffers, float tc) {
        float lt = land + (float) Math.floor((tc - land) / FRAME_MS) * FRAME_MS;
        if (lt < land - 20 || lt > land + 150) return;
        if (lt != punctFrame) {
            punctFrame = lt;
            NativeImage image = punct.getPixels();
            if (image == null) return;
            int seed = (int) clip.contact();
            for (int y = 0; y < ShivPixels.BITE; y++) {
                for (int x = 0; x < ShivPixels.BITE; x++) {
                    put(image, x, y, ShivPixels.bite(x, y, lt, land, tearX, tearY, seed));
                }
            }
            punct.upload();
        }
        Vector3f[] pd = at(land);
        Vector3f c = new Vector3f(pd[1]).mul(PUNCT_AT).add(pd[0]);
        float h = ShivPixels.BITE / PPB / 2 * PUNCT_SCALE;
        quad(buffers.getBuffer(RenderType.text(punctLocation)), m,
                new Vector3f(c).add(-h, h, 0), 0, 0, new Vector3f(c).add(h, h, 0), 1, 0,
                new Vector3f(c).add(h, -h, 0), 1, 1, new Vector3f(c).add(-h, -h, 0), 0, 1);
    }

    private void paintSpear(float t, float length) {
        NativeImage image = spear.getPixels();
        if (image == null) return;
        for (int x = 0; x < cols; x++) {
            for (int y = 0; y < ShivPixels.BITE_ROWS; y++) {
                put(image, x, y, ShivPixels.fangNeedle(x + 0.5, y, t, length, land));
            }
        }
        spear.upload();
    }

    private static void put(NativeImage image, int x, int y, float idx) {
        if (Float.isNaN(idx)) {
            image.setPixelRGBA(x, y, 0);
            return;
        }
        int rgb = ShivPixels.PAL[Math.min(ShivPixels.PAL.length - 1, Math.round(idx))];
        // NativeImage stores ABGR.
        image.setPixelRGBA(x, y, 0xFF000000 | (rgb & 0xFF) << 16 | (rgb & 0xFF00) | (rgb >> 16 & 0xFF));
    }

    /** One textured quad in both windings, since the text type culls back faces. */
    private static void quad(VertexConsumer out, Matrix4f m, Vector3f a, float ua, float va, Vector3f b, float ub,
            float vb, Vector3f c, float uc, float vc, Vector3f d, float ud, float vd) {
        vertex(out, m, a, ua, va);
        vertex(out, m, b, ub, vb);
        vertex(out, m, c, uc, vc);
        vertex(out, m, d, ud, vd);
        vertex(out, m, d, ud, vd);
        vertex(out, m, c, uc, vc);
        vertex(out, m, b, ub, vb);
        vertex(out, m, a, ua, va);
    }

    private static void vertex(VertexConsumer out, Matrix4f m, Vector3f p, float u, float v) {
        PortVertex.of(out).addVertex(m, p.x, p.y, p.z).setColor(255, 255, 255, 255).setUv(u, v).setLight(0xF000F0).endVertex();
    }

    private static float easeOut(float q) {
        float k = 1 - Math.max(0, Math.min(1, q));
        return 1 - k * k * k;
    }

    @Override
    public void close() {
        var textures = Minecraft.getInstance().getTextureManager();
        textures.release(spearLocation);
        textures.release(punctLocation);
    }
}
