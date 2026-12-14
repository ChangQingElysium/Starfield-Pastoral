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
 * The wooden blade's swing (「新芽」): a band of grained pale wood that darkens and breaks into splinters, see
 * {@link TimberPixels#slash}. A leaf or two drops off the point as the cut ends, turning over as it falls; the split
 * stops dead and knocks a few wood chips off the point.
 */
final class TimberSlash extends PixelSlash {
    private static final float CELL = 1 / 44f, G = 3.2f;
    /** A falling leaf turning over: four frames (palette digits, '.' empty). */
    private static final String[][] LEAF = {{".7.", "789", ".5."}, {"...", "789", ".5."}, {".8.", "899", ".5."}, {"..7", ".8.", "5.."}};
    private static final String[] CHIPS = {"2.3.", ".3.4", "3..."};
    private final int mode;
    private final Vector3f from, dir;

    TimberSlash(BladeMotion.Clip clip, Function<Float, Matrix4f> itemAt, BladeRig.Anchors anchors, boolean mirror) {
        super(clip, itemAt, anchors, mirror);
        String n = clip.name();
        mode = "scoop".equals(n) ? TimberPixels.SCOOP : "split".equals(n) ? TimberPixels.SPLIT
                : "tree_blessing".equals(n) ? TimberPixels.BLESS : TimberPixels.SWEEP;
        int last = tips.size() - 1;
        from = new Vector3f(tips.get(last));
        Vector3f d = new Vector3f(tips.get(last)).sub(tips.get(Math.max(0, last - 4)));
        dir = d.lengthSquared() < 1e-8f ? new Vector3f(0, 0, -1) : d.normalize();
    }

    @Override
    public float endTime() {
        return clip.cutEnd() + 900 * style.life();
    }

    @Override
    int heat(float age) {
        return SoftFx.ramp(age / 120, 0xFFF6E0, 0xEAD4A2, 0xB48A56);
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
    int tipColor() {
        return 0xEAD4A2;
    }

    @Override
    int starColor() {
        return 0xFFF6E0;
    }

    @Override
    int[] palette() {
        return TimberPixels.PAL;
    }

    @Override
    float pixel(float a, float dpx, float t, float h, float clear, float pass) {
        float len = h * lenPx;
        return TimberPixels.slash(a, dpx, t, h, len, x -> width((float) x, len, h), cut, pass, clear, style, mode);
    }

    @Override
    public void render(PoseStack pose, MultiBufferSource buffers, float t) {
        super.render(pose, buffers, t);
        float age = t - clip.cutEnd();
        if (age < 0 || age > 1100) return;
        VertexConsumer out = buffers.getBuffer(WeaponEffectRenderTypes.PROJECTILE_BODY);
        Matrix4f m = pose.last().pose();
        int sd = style.seed() * 53;
        // leaves: carried a little along the cut, then drifting down side to side, turning over
        int leaves = mode == TimberPixels.BLESS ? 3 : mode == TimberPixels.SCOOP ? 2 : 1;
        for (int i = 0; i < leaves; i++) {
            float a = age - 70 * i, life = 800 + 250 * h32(i, 1, sd);
            if (a < 0 || a > life) continue;
            float s = a / 1000f;
            float carry = (0.18f + 0.12f * h32(i, 2, sd)) * (1 - (float) Math.exp(-s * 6));
            Vector3f p = new Vector3f(dir).mul(carry).add(from).add(0.06f * (float) Math.sin(s * 9 + i * 2), -0.25f * G * s * s - 0.12f * s, 0);
            String[] g = LEAF[(int) (a / 90 + i) % 4];
            if (a > life - 120 && ((int) (a / 40) & 1) == 1) continue;
            grid(out, m, p, g, CELL);
        }
        // the split's chips off the point
        if (mode == TimberPixels.SPLIT && age < 420) {
            float s = age / 1000f;
            for (int i = 0; i < 4; i++) {
                float vx = ((float) h32(i, 3, sd) - 0.5f) * 0.9f, vy = 0.5f + 0.5f * h32(i, 4, sd);
                Vector3f p = new Vector3f(from).add(vx * s, vy * s - 0.5f * 6 * s * s, 0);
                int c = TimberPixels.PAL[CHIPS[i % 3].charAt(i % 4) == '.' ? 3 : CHIPS[i % 3].charAt(i % 4) - '0'];
                quad(out, m, p, CELL * (age > 320 ? 0.5f : 0.8f), c);
            }
        }
        if (buffers instanceof MultiBufferSource.BufferSource src) src.endBatch(WeaponEffectRenderTypes.PROJECTILE_BODY);
    }

    private static void grid(VertexConsumer out, Matrix4f m, Vector3f c, String[] g, float cell) {
        for (int r = 0; r < g.length; r++) {
            for (int k = 0; k < g[r].length(); k++) {
                char ch = g[r].charAt(k);
                if (ch == '.') continue;
                quad(out, m, new Vector3f(c).add((k - 1) * cell, (1 - r) * cell, 0), cell / 2, TimberPixels.PAL[ch - '0']);
            }
        }
    }

    private static void quad(VertexConsumer out, Matrix4f m, Vector3f p, float h, int rgb) {
        int r = rgb >> 16 & 255, g = rgb >> 8 & 255, b = rgb & 255;
        PortVertex.of(out).addVertex(m, p.x - h, p.y - h, p.z).setColor(r, g, b, 255).endVertex();
        PortVertex.of(out).addVertex(m, p.x + h, p.y - h, p.z).setColor(r, g, b, 255).endVertex();
        PortVertex.of(out).addVertex(m, p.x + h, p.y + h, p.z).setColor(r, g, b, 255).endVertex();
        PortVertex.of(out).addVertex(m, p.x - h, p.y + h, p.z).setColor(r, g, b, 255).endVertex();
    }
}
