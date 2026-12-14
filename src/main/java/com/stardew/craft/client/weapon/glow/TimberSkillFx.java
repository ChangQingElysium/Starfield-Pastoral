package com.stardew.craft.client.weapon.glow;

import static com.stardew.craft.client.weapon.glow.PixelNoise.h32;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.stardew.craft.client.weapon.WeaponEffectRenderTypes;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import com.stardew.craft.port.PortVertex;
/**
 * The wooden blade's tree blessing, "new shoots" (木剑/设计.md): the blade remembers being a branch.
 * <ul>
 * <li>Where it lands, a sapling ({@code wood_sapling}, built and animated in Blockbench) breaks out of the ground at
 * the target's feet on the caster's side, leaning in, and sways; then its leaves turn autumn gold, drop cluster by
 * cluster and it sinks back. Soil clods and grass bits fly at the break; gold leaves ({@link WoodArt#LEAF}) turn over
 * as they fall.</li>
 * <li>For the shelter's two seconds three buds come out along the caster's blade ({@link #buds}), open into two
 * leaves each, turn gold and drop.</li>
 * </ul>
 * Light only supports: a faint green glow at the sapling's roots as it breaks out and at each bud as it opens.
 * Presentation only: the server owns the hit and the shelter.
 */
public final class TimberSkillFx {
    private static final DendriteMesh TREE = new DendriteMesh("wood_sapling", "wood_sapling_paint", "wood_sapling_autumn");
    private static final float U = 1 / 16f;
    private static final double GROW = 150, TURN = 650, TURN_LEN = 120, WILT = 770, WILT_LEN = 350, SHELTER = 2000;
    /** Buds along the blade: the bottom of each stem on the 48-px sprite (texels), on the blade's upper edge. */
    private static final int[][] BUD_AT = {{24, 15}, {30, 9}, {36, 3}};
    private static final double BUD_STEP = 60, BUD_OPEN = 80, BUD_TURN = 1650, BUD_DROP = 1950;
    private static final int GREEN = 0xC8E070;

    private record Tree(Vec3 at, Vec3 out, double born, int seed) {}

    private record Bit(Vector3f o, Vector3f v, double born, double life, String shape, float floor, Vector3f axis) {}

    private record Leaf(Vec3 o, double born, double life, int seed) {}

    private static final List<Tree> TREES = new ArrayList<>();
    private static final List<Bit> BITS = new ArrayList<>();
    private static final List<Leaf> LEAVES = new ArrayList<>();
    private static final Map<Integer, Double> BLESSED = new HashMap<>();
    private static final java.util.Set<Integer> DROPPED = new java.util.HashSet<>();

    private TimberSkillFx() {}

    public static void clear() {
        TREES.clear();
        BITS.clear();
        LEAVES.clear();
        BLESSED.clear();
        DROPPED.clear();
    }

    /** The blessing is cast: buds start on the caster's blade. */
    public static void bless(ClientLevel level, Entity caster, double now) {
        BLESSED.put(caster.getId(), now);
        DROPPED.remove(caster.getId());
        level.playLocalSound(caster.getX(), caster.getEyeY(), caster.getZ(), SoundEvents.AZALEA_PLACE, SoundSource.PLAYERS, 0.6f, 1.4f,
                false);
    }

    /** How long ago {@code entity} cast the blessing while the buds still show, or -1. */
    public static double budAge(int entity, double now) {
        Double t = BLESSED.get(entity);
        if (t == null) return -1;
        double a = now - t;
        if (a > BUD_DROP + 2 * BUD_STEP + 120) {
            BLESSED.remove(entity);
            return -1;
        }
        return a;
    }

    /** The blessing's blow lands on {@code target}: a sapling breaks out at its feet, on the caster's side. */
    public static void blow(ClientLevel level, Entity target, Entity caster, double at) {
        Vec3 out = new Vec3(caster.getX() - target.getX(), 0, caster.getZ() - target.getZ());
        out = out.lengthSqr() < 1e-6 ? new Vec3(0, 0, 1) : out.normalize();
        Vec3 base = target.position().add(out.scale(target.getBbWidth() * 0.5 + 0.22));
        int seed = target.getId() * 31 + (int) at;
        if (TREES.size() >= 6) com.stardew.craft.port.PortJava.removeFirst(TREES);
        TREES.add(new Tree(base, out, at, seed));
        Vector3f o = new Vector3f((float) base.x, (float) base.y + 0.05f, (float) base.z);
        float floor = (float) base.y;
        for (int i = 0; i < 7; i++) {
            double a = h32(i, 1, seed) * Math.PI * 2, sp = 1.2 + 1.2 * h32(i, 2, seed);
            Vector3f v = new Vector3f((float) (Math.cos(a) * sp), 2.2f + 1.6f * (float) h32(i, 3, seed), (float) (Math.sin(a) * sp));
            String shape = i < 3 ? String.join("/", WoodArt.CLODS[i]) : String.valueOf(WoodArt.GRASS.charAt(i % WoodArt.GRASS.length()));
            Vector3f axis = new Vector3f((float) h32(i, 4, seed) - 0.5f, 0.6f, (float) h32(i, 5, seed) - 0.5f).normalize();
            BITS.add(new Bit(o, v, at + 8 * i, 520 + 220 * h32(i, 6, seed), shape, floor, axis));
        }
        level.playLocalSound(base.x, base.y, base.z, SoundEvents.ROOTED_DIRT_BREAK, SoundSource.PLAYERS, 0.8f, 0.9f, false);
        level.playLocalSound(base.x, base.y, base.z, SoundEvents.WOOD_PLACE, SoundSource.PLAYERS, 0.7f, 0.6f, false);
    }

    private static Matrix4f place(Tree t, Vec3 eye) {
        // north face towards the caster; the exported mesh's x runs the other way, so sideways is f × up
        Vector3f f = new Vector3f((float) -t.out.x, 0, (float) -t.out.z), up = new Vector3f(0, 1, 0), r = new Vector3f(f).cross(up);
        return FxMesh.frame(new Vector3f((float) (t.at.x - eye.x), (float) (t.at.y - eye.y), (float) (t.at.z - eye.z)), r, up, f, U);
    }

    // ------------------------------------------------------------------ drawing

    public static void render(PoseStack pose, MultiBufferSource.BufferSource buffers, Camera camera, ClientLevel level, double now,
            float partial) {
        Matrix4f m = pose.last().pose();
        Vec3 eye = camera.getPosition();
        Vector3f right = new Vector3f(camera.getLeftVector()).negate(), up = new Vector3f(camera.getUpVector());
        TREES.removeIf(t -> now - t.born > WILT + WILT_LEN);
        // the shelter ends: the buds' leaves fall from the caster's hand
        for (var e : BLESSED.entrySet()) {
            if (now - e.getValue() < BUD_DROP || !DROPPED.add(e.getKey())) continue;
            Entity c = level.getEntity(e.getKey());
            // in your own first person the buds drop off the blade itself; the hand leaves are for everyone else's view
            boolean own = c == Minecraft.getInstance().player && Minecraft.getInstance().options.getCameraType().isFirstPerson();
            if (c != null && !own) dropFromHand(c, now);
        }
        for (Tree t : TREES) {
            double age = now - t.born;
            if (age < 0) continue;
            String anim;
            double at;
            if (age < GROW) {
                anim = "grow";
                at = age;
            } else if (age < WILT) {
                anim = "sway";
                at = (age - GROW) % 1000;
            } else {
                anim = "wilt";
                at = age - WILT;
            }
            Matrix4f[] p = TREE.pose(anim, (float) (at / 1000));
            if (p == null) continue;
            Matrix4f frame = place(t, eye);
            float fade = age < TURN ? 0 : (float) Math.min(1, (age - TURN) / TURN_LEN);
            if (fade < 1) TREE.draw(buffers, 0, m, frame, p, i -> true, 0xFFFFFF, 255);
            if (fade > 0) TREE.draw(buffers, 1, m, frame, p, i -> true, 0xFFFFFF, Math.round(255 * fade));
            // gold leaves let go as the clusters drop
            int bit = (int) Math.floor((age - WILT) / 50);
            if (age >= WILT && bit >= 0 && bit < 5 && LEAVES.stream().noneMatch(l -> l.seed == t.seed * 8 + bit)) {
                int node = new int[] {7, 4, 8, 8, 4}[bit];
                Vector3f o = TREE.origin(frame, p, node).add((float) eye.x, (float) eye.y, (float) eye.z);
                LEAVES.add(new Leaf(new Vec3(o.x + 0.15 * (h32(bit, 1, t.seed) - 0.5), o.y, o.z + 0.15 * (h32(bit, 2, t.seed) - 0.5)),
                        t.born + WILT + 50 * bit, 900 + 300 * h32(bit, 3, t.seed), t.seed * 8 + bit));
                if (bit == 0) level.playLocalSound(t.at.x, t.at.y + 1, t.at.z, SoundEvents.AZALEA_LEAVES_BREAK, SoundSource.PLAYERS, 0.5f, 1.1f,
                        false);
            }
        }
        // light: a faint green glow at the roots as it breaks out
        for (Tree t : TREES) {
            double age = now - t.born;
            if (age < 0 || age > 120) continue;
            SoftFx.billboard(buffers.getBuffer(SoftFx.Sprite.GLOW.add()), m,
                    new Vector3f((float) (t.at.x - eye.x), (float) (t.at.y + 0.2 - eye.y), (float) (t.at.z - eye.z)), right, up, 0.35f, 0, GREEN,
                    0.3f * (1 - (float) (age / 120)));
        }
        buffers.endBatch(SoftFx.Sprite.GLOW.add());
        // soil clods and grass bits
        BITS.removeIf(b -> now - b.born > b.life);
        VertexConsumer vox = buffers.getBuffer(WeaponEffectRenderTypes.PROJECTILE_BODY);
        Quaternionf q = new Quaternionf();
        for (Bit b : BITS) {
            double age = now - b.born;
            if (age < 0) continue;
            Vector3f p = fly(b.o, b.v, age);
            boolean landed = p.y <= b.floor + U * 0.5f;
            if (landed) p.y = b.floor + U * 0.5f;
            q.identity().rotateAxis(landed ? 0 : (float) (age / 1000 * 9), b.axis);
            float shrink = age > b.life - 140 ? (float) ((b.life - age) / 140) : 1;
            String[] rows = b.shape.split("/");
            for (int r = 0; r < rows.length; r++) {
                for (int k = 0; k < rows[r].length(); k++) {
                    int i = WoodArt.KEYS.indexOf(rows[r].charAt(k));
                    if (i < 0) continue;
                    Vector3f off = q.transform(new Vector3f((k - (rows[r].length() - 1) / 2f) * U, -(r - (rows.length - 1) / 2f) * U, 0));
                    cube(vox, m, new Vector3f(p).add(off).sub((float) eye.x, (float) eye.y, (float) eye.z), q, U * shrink, WoodArt.COL[i]);
                }
            }
        }
        buffers.endBatch(WeaponEffectRenderTypes.PROJECTILE_BODY);
        // falling gold leaves, turning over
        LEAVES.removeIf(l -> now - l.born > l.life);
        VertexConsumer out = buffers.getBuffer(WeaponEffectRenderTypes.IMPACT_EDGE);
        for (Leaf l : LEAVES) {
            double age = now - l.born;
            if (age < 0) continue;
            double s = age / 1000;
            Vec3 at = l.o.add(0.18 * Math.sin(s * 5 + l.seed), -0.55 * s - 0.25 * s * s, 0.12 * Math.cos(s * 4 + l.seed));
            int f = (int) (age / 90 + l.seed) % WoodArt.LEAF.length;
            board(out, m, new Vector3f((float) (at.x - eye.x), (float) (at.y - eye.y), (float) (at.z - eye.z)), right, up, WoodArt.LEAF[f], true,
                    age > l.life - 160 && ((int) (age / 40) & 1) == 1);
        }
        buffers.endBatch(WeaponEffectRenderTypes.IMPACT_EDGE);
    }

    /**
     * The buds on the blade, {@code ageMs} after the blessing: {@code m} the pose, {@code item} the item's matrix
     * (item space as drawn, the 48-px sprite on -0.5..0.5). They come out guard first, open, turn gold and drop.
     */
    public static void buds(MultiBufferSource buffers, Matrix4f m, Matrix4f item, double ageMs) {
        if (ageMs < 0) return;
        VertexConsumer out = buffers.getBuffer(WeaponEffectRenderTypes.PROJECTILE_BODY);
        float t = 1 / 48f, cell = 3 * t, zf = 1 / 32f + 0.002f;
        List<Vector3f> lit = new ArrayList<>();
        for (int k = 0; k < BUD_AT.length; k++) {
            double a = ageMs - k * BUD_STEP;
            if (a < 0 || a > BUD_DROP + 320) continue;
            int f = a < BUD_OPEN ? 0 : a < 2 * BUD_OPEN ? 1 : 2;
            boolean old = a > BUD_TURN, bare = a > BUD_DROP;
            String[] g = WoodArt.BUD[bare ? 0 : f];
            if (bare) drawBud(out, m, item, WoodArt.BUD[2], true, (BUD_AT[k][0] - 6) * t - 0.5f + (float) (a - BUD_DROP) / 300 * 10 * t,
                    0.5f - (BUD_AT[k][1] - 9) * t - (float) ((a - BUD_DROP) / 300 * (a - BUD_DROP) / 300) * 40 * t, cell, zf, true);
            if (bare && a > BUD_DROP + 120) g = new String[0];
            float left = (BUD_AT[k][0] - 6) * t - 0.5f, top = 0.5f - (BUD_AT[k][1] - 9) * t;
            for (int r = 0; r < g.length; r++) {
                for (int c = 0; c < g[r].length(); c++) {
                    char ch = g[r].charAt(c);
                    if (ch == '.') continue;
                    if (old) {
                        int j = WoodArt.YOUNG.indexOf(ch);
                        if (j >= 0) ch = WoodArt.OLD.charAt(j);
                    }
                    int argb = WoodArt.COL[WoodArt.KEYS.indexOf(ch)];
                    float x = left + c * cell, y = top - r * cell;
                    for (float z : new float[] {zf, -zf}) {
                        Vector3f[] v = {item.transformPosition(x, y - cell, z, new Vector3f()), item.transformPosition(x + cell, y - cell, z, new Vector3f()),
                                item.transformPosition(x + cell, y, z, new Vector3f()), item.transformPosition(x, y, z, new Vector3f())};
                        for (Vector3f p : z > 0 ? v : new Vector3f[] {v[3], v[2], v[1], v[0]})
                            PortVertex.of(out).addVertex(m, p.x, p.y, p.z).setColor(argb >> 16 & 255, argb >> 8 & 255, argb & 255, 255).endVertex();
                    }
                }
            }
            if (a > BUD_OPEN && a < BUD_OPEN + 160) lit.add(item.transformPosition(left + 2.5f * cell, top - cell, 0, new Vector3f()));
        }
        InfinityFx.end(buffers, WeaponEffectRenderTypes.PROJECTILE_BODY);
        Vector3f right = new Vector3f(1, 0, 0), up = new Vector3f(0, 1, 0);
        for (Vector3f p : lit) {
            p.mul(1 - 0.04f / Math.max(0.2f, p.length()));
            SoftFx.billboard(buffers.getBuffer(SoftFx.Sprite.GLOW.add()), m, p, right, up, 0.05f, 0, GREEN, 0.4f);
        }
        InfinityFx.end(buffers, SoftFx.Sprite.GLOW.add());
    }

    private static void drawBud(VertexConsumer out, Matrix4f m, Matrix4f item, String[] g, boolean old, float left, float top, float cell, float zf,
            boolean leavesOnly) {
        for (int r = 0; r < g.length; r++) {
            for (int c = 0; c < g[r].length(); c++) {
                char ch = g[r].charAt(c);
                if (ch == '.' || leavesOnly && (ch == 'b' || ch == 'B')) continue;
                if (old) {
                    int j = WoodArt.YOUNG.indexOf(ch);
                    if (j >= 0) ch = WoodArt.OLD.charAt(j);
                }
                int argb = WoodArt.COL[WoodArt.KEYS.indexOf(ch)];
                float x = left + c * cell, y = top - r * cell;
                for (float z : new float[] {zf, -zf}) {
                    Vector3f[] v = {item.transformPosition(x, y - cell, z, new Vector3f()), item.transformPosition(x + cell, y - cell, z, new Vector3f()),
                            item.transformPosition(x + cell, y, z, new Vector3f()), item.transformPosition(x, y, z, new Vector3f())};
                    for (Vector3f p : z > 0 ? v : new Vector3f[] {v[3], v[2], v[1], v[0]})
                        PortVertex.of(out).addVertex(m, p.x, p.y, p.z).setColor(argb >> 16 & 255, argb >> 8 & 255, argb & 255, 255).endVertex();
                }
            }
        }
    }

    /** The caster's buds let go at the end of the shelter: gold leaves from about where the blade is held. */
    public static void dropFromHand(Entity caster, double now) {
        Vec3 eye = caster.getEyePosition(), look = caster.getViewVector(1);
        Vec3 side = new Vec3(-look.z, 0, look.x).normalize();
        for (int i = 0; i < 3; i++) {
            Vec3 o = eye.add(look.scale(0.9)).add(side.scale(0.35 + 0.1 * i)).add(0, -0.15 + 0.08 * i, 0);
            LEAVES.add(new Leaf(o, now + i * BUD_STEP, 800, caster.getId() * 8 + i + 3));
        }
    }

    private static void board(VertexConsumer out, Matrix4f m, Vector3f c, Vector3f right, Vector3f up, String[] g, boolean autumn, boolean hide) {
        if (hide) return;
        for (int r = 0; r < g.length; r++) {
            for (int k = 0; k < g[r].length(); k++) {
                char ch = g[r].charAt(k);
                if (ch == '.') continue;
                if (autumn) {
                    int j = WoodArt.YOUNG.indexOf(ch);
                    if (j >= 0) ch = WoodArt.OLD.charAt(j);
                }
                float x = (k - g[r].length() / 2f + 0.5f) * U, y = (g.length / 2f - r - 0.5f) * U;
                quad(out, m, new Vector3f(c).add(new Vector3f(right).mul(x)).add(new Vector3f(up).mul(y)), right, up, U / 2,
                        WoodArt.COL[WoodArt.KEYS.indexOf(ch)]);
            }
        }
    }

    private static Vector3f fly(Vector3f o, Vector3f v, double ms) {
        float g = 14, k = 2.4f;
        double t = ms / 1000, e = (1 - Math.exp(-k * t)) / k;
        return new Vector3f((float) (o.x + v.x * e), (float) (o.y + v.y * e - g * (t - e) / k), (float) (o.z + v.z * e));
    }

    private static void quad(VertexConsumer out, Matrix4f m, Vector3f c, Vector3f right, Vector3f up, float h, int argb) {
        int a = argb >>> 24, r = argb >> 16 & 255, g = argb >> 8 & 255, b = argb & 255;
        float rx = right.x * h, ry = right.y * h, rz = right.z * h, ux = up.x * h, uy = up.y * h, uz = up.z * h;
        PortVertex.of(out).addVertex(m, c.x - rx - ux, c.y - ry - uy, c.z - rz - uz).setColor(r, g, b, a).endVertex();
        PortVertex.of(out).addVertex(m, c.x + rx - ux, c.y + ry - uy, c.z + rz - uz).setColor(r, g, b, a).endVertex();
        PortVertex.of(out).addVertex(m, c.x + rx + ux, c.y + ry + uy, c.z + rz + uz).setColor(r, g, b, a).endVertex();
        PortVertex.of(out).addVertex(m, c.x - rx + ux, c.y - ry + uy, c.z - rz + uz).setColor(r, g, b, a).endVertex();
    }

    private static void cube(VertexConsumer out, Matrix4f m, Vector3f c, Quaternionf q, float size, int argb) {
        float h = size / 2;
        Vector3f[] v = new Vector3f[8];
        for (int i = 0; i < 8; i++) v[i] = q.transform(new Vector3f((i & 1) == 0 ? -h : h, (i & 2) == 0 ? -h : h, (i & 4) == 0 ? -h : h)).add(c);
        int[][] faces = {{2, 3, 7, 6}, {0, 4, 5, 1}, {0, 1, 3, 2}, {4, 6, 7, 5}, {1, 5, 7, 3}, {0, 2, 6, 4}};
        float[] shade = {1f, 0.5f, 0.8f, 0.8f, 0.6f, 0.6f};
        int r = argb >> 16 & 255, g = argb >> 8 & 255, b = argb & 255;
        for (int f = 0; f < 6; f++) {
            int cr = Math.round(r * shade[f]), cg = Math.round(g * shade[f]), cb = Math.round(b * shade[f]);
            for (int k : faces[f]) PortVertex.of(out).addVertex(m, v[k].x, v[k].y, v[k].z).setColor(cr, cg, cb, 255).endVertex();
        }
    }
}
