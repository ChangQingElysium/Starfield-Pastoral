package com.stardew.craft.client.weapon.glow;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.stardew.craft.client.weapon.WeaponEffectRenderTypes;
import com.stardew.craft.combat.skill.WeaponGroundContact;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.Camera;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

import com.stardew.craft.port.PortVertex;
/**
 * The dwarf dagger's molten seams in the ground, laid from the hand-drawn boards in {@link CopperArt} one sixteenth of a
 * block per cell, flat on the ground. Each cell is coloured by its age: molten, then annealed orange, then a cold dark
 * crack, then gone; the seam is laid in the order the blade passes, so it cools and vanishes from its tail towards its
 * head. A very low warm glow sits under the molten core while it is hot.
 * <ul>
 * <li>Rune thrust: the four right-angled cracks under the caster's feet, then the seam along the whole dash (the three
 * pieces in turn, mirrored and nudged), a side vein every 1.2 blocks, left and right in turn; and a short seam from the
 * target to the foot of the dendrite.</li>
 * <li>Ley rush: four seams three blocks long from the stab, then a seam under the runner's feet, shown in lengths with
 * gaps between them, as if a molten river ran under the ground and showed through its cracks. It cools faster and
 * glows less than the thrust's.</li>
 * </ul>
 */
public final class CopperVeinFx {
    private static final float T = 1 / 16f, LIFT = 0.06f;

    /** How long a cell stays molten, annealed and cold, and how strong its glow is. */
    public record Profile(double hot, double anneal, double cold, float glow) {}

    public static final Profile THRUST = new Profile(400, 1000, 2000, 1f), RUSH = new Profile(300, 800, 1400, 0.45f);

    private record Cell(float x, float y, float z, float dx, float dz, int role, double born, Profile p) {}

    private static final List<Cell> CELLS = new ArrayList<>();
    private static final int MAX = 12000;

    private CopperVeinFx() {}

    /** The rune thrust's seam from {@code from} to {@code to}, opened as the dash crosses it ({@code dashMs}). */
    public static void vein(Level level, Entity actor, Vec3 from, Vec3 to, double now, double dashMs) {
        Vec3 d = new Vec3(to.x - from.x, 0, to.z - from.z);
        double len = d.horizontalDistance();
        if (len < 0.5) return;
        Vec3 dir = d.scale(1 / len);
        int n = (int) (len / T);
        Ground g = new Ground(level, actor, from.y);
        int[] nudge = {0, 1, -1, 0, 1, 0};
        for (int i = 0; i * 24 < n; i++) {
            String[] piece = CopperArt.SEAM[i % 3];
            for (int r = 0; r < 24 && i * 24 + r < n; r++) {
                int along = i * 24 + r;
                double born = now + dashMs * along / n;
                row(g, piece[23 - r], i % 2 == 1, from, dir, along, nudge[i % 6], born, THRUST);
            }
        }
        // a side vein every 1.2 blocks (19 cells), right and left in turn
        int k = 0;
        for (int along = 14; along < n - 6; along += 19, k++) {
            String[] b = CopperArt.BRANCH[k % 3];
            int side = k % 2 == 0 ? 1 : -1;
            double born = now + dashMs * along / n + 40;
            int x0 = side > 0 ? 2 : -2;
            for (int r = 0; r < b.length; r++) {
                String line = b[r];
                for (int c = 0; c < line.length(); c++) {
                    int role = role(line.charAt(c));
                    if (role < 0) continue;
                    cell(g, from, dir, along + 1 - r, x0 + side * c, role, born + 12 * c, THRUST);
                }
            }
        }
    }

    /** A short seam from {@code from} to {@code to} (the target to its dendrite), opened in {@code ms}. */
    public static void link(Level level, Entity actor, Vec3 from, Vec3 to, double now, double ms) {
        Vec3 d = new Vec3(to.x - from.x, 0, to.z - from.z);
        double len = d.horizontalDistance();
        if (len < 0.2) return;
        Vec3 dir = d.scale(1 / len);
        int n = (int) (len / T);
        Ground g = new Ground(level, actor, from.y);
        for (int along = 0; along < n; along++) {
            String[] piece = CopperArt.SEAM[(along / 24 + 1) % 3];
            row(g, piece[along % 24], false, from, dir, along, 0, now + ms * along / n, THRUST);
        }
    }

    /** The rune thrust's wind-up: the cross board under the caster's feet, its long arm along {@code dir}. */
    public static void cross(Level level, Entity actor, Vec3 at, Vec3 dir, double now) {
        Vec3 f = flat(dir);
        Ground g = new Ground(level, actor, at.y);
        String[] b = CopperArt.CROSS;
        int c0 = b[0].length() / 2, r0 = b.length / 2;
        for (int r = 0; r < b.length; r++) {
            for (int c = 0; c < b[r].length(); c++) {
                int role = role(b[r].charAt(c));
                if (role < 0) continue;
                int along = r0 - r, side = c - c0;
                double born = now + 120 * Math.max(Math.abs(along), Math.abs(side)) / 8.0;
                cell(g, at, f, along, side, role, born, THRUST);
            }
        }
    }

    /** The ley rush's stab: four seams {@code len} blocks long, one along {@code dir} and the rest at right angles. */
    public static void star(Level level, Entity actor, Vec3 at, Vec3 dir, double now, double len) {
        Vec3 f = flat(dir);
        Ground g = new Ground(level, actor, at.y);
        int n = (int) (len / T);
        for (int arm = 0; arm < 4; arm++) {
            double a = arm * Math.PI / 2;
            Vec3 d = new Vec3(f.x * Math.cos(a) - f.z * Math.sin(a), 0, f.x * Math.sin(a) + f.z * Math.cos(a));
            for (int along = 1; along < n; along++) {
                String[] piece = CopperArt.SEAM[(along / 24 + arm) % 3];
                row(g, piece[along % 24], arm % 2 == 1, at, d, along, 0, now + 200.0 * along / n, RUSH);
            }
        }
    }

    /**
     * The ley rush's river under the runner's feet from {@code from} to {@code to}; {@code start} is how far (in cells)
     * the river had already run, so the pieces and the gaps carry on from step to step. Returns the new distance.
     */
    public static int river(Level level, Entity actor, Vec3 from, Vec3 to, double now, int start) {
        Vec3 d = new Vec3(to.x - from.x, 0, to.z - from.z);
        double len = d.horizontalDistance();
        int n = (int) (len / T);
        if (n <= 0) return start;
        Vec3 dir = d.scale(1 / len);
        Ground g = new Ground(level, actor, from.y);
        for (int i = 0; i < n; i++) {
            int at = start + i;
            if (at / 12 % 3 == 2) continue;                     // a gap: the river runs on underground
            String[] piece = CopperArt.SEAM[at / 24 % 3];
            row(g, piece[at % 24], at / 24 % 2 == 1, from, dir, i, 0, now, RUSH);
        }
        return start + n;
    }

    // ------------------------------------------------------------------ laying

    /** Finds the ground once per half block; cells over a step or a drop are left out. */
    private static final class Ground {
        final Level level;
        final Entity actor;
        final double ref;
        final Map<Long, Double> cache = new HashMap<>();

        Ground(Level level, Entity actor, double ref) {
            this.level = level;
            this.actor = actor;
            this.ref = ref;
        }

        double at(double x, double z) {
            long k = ((long) Math.floor(x * 2) << 32) | ((int) Math.floor(z * 2) & 0xFFFFFFFFL);
            return cache.computeIfAbsent(k, kk -> {
                var hit = WeaponGroundContact.find(level, actor, new Vec3(x, ref + 0.6, z));
                if (hit == null) return Double.NaN;
                double y = hit.getLocation().y;
                return Math.abs(y - ref) > 1.1 ? Double.NaN : y;
            });
        }
    }

    private static int role(char ch) {
        return CopperArt.ROLES.indexOf(ch);
    }

    private static Vec3 flat(Vec3 dir) {
        Vec3 f = new Vec3(dir.x, 0, dir.z);
        return f.lengthSqr() < 1e-6 ? new Vec3(0, 0, 1) : f.normalize();
    }

    private static void row(Ground g, String line, boolean mirror, Vec3 from, Vec3 dir, int along, int nudge, double born, Profile p) {
        int w = line.length(), c0 = w / 2;
        for (int c = 0; c < w; c++) {
            int role = role(line.charAt(mirror ? w - 1 - c : c));
            if (role < 0) continue;
            cell(g, from, dir, along, c - c0 + nudge, role, born, p);
        }
    }

    private static void cell(Ground g, Vec3 from, Vec3 dir, int along, int side, int role, double born, Profile p) {
        double x = from.x + dir.x * (along + 0.5) * T - dir.z * side * T, z = from.z + dir.z * (along + 0.5) * T + dir.x * side * T;
        double y = g.at(x, z);
        if (Double.isNaN(y)) return;
        if (CELLS.size() >= MAX) com.stardew.craft.port.PortJava.removeFirst(CELLS);
        CELLS.add(new Cell((float) x, (float) y + LIFT, (float) z, (float) dir.x, (float) dir.z, role, born, p));
    }

    // ------------------------------------------------------------------ life and drawing

    public static void tick(double now) {
        CELLS.removeIf(c -> now > c.born + c.p.cold);
    }

    public static void clear() {
        CELLS.clear();
    }

    public static void render(PoseStack pose, MultiBufferSource.BufferSource buffers, Camera camera, double now) {
        if (CELLS.isEmpty()) return;
        Matrix4f m = pose.last().pose();
        Vec3 eye = camera.getPosition();
        VertexConsumer out = buffers.getBuffer(WeaponEffectRenderTypes.IMPACT_EDGE);
        for (Cell c : CELLS) {
            double age = now - c.born;
            if (age < 0 || age > c.p.cold) continue;
            int[] pal = age < c.p.hot ? CopperArt.HOT : age < c.p.anneal ? CopperArt.ANNEAL : CopperArt.COLD;
            flat(out, m, c.x - eye.x, c.y - eye.y, c.z - eye.z, c.dx, c.dz, T / 2, pal[c.role]);
        }
        buffers.endBatch(WeaponEffectRenderTypes.IMPACT_EDGE);
        // the glow under the molten core: a dim warm square three cells wide, only while hot or annealing
        out = buffers.getBuffer(WeaponEffectRenderTypes.MOLTEN_GLOW);
        for (Cell c : CELLS) {
            if (c.role != 0) continue;
            double age = now - c.born;
            if (age < 0 || age > c.p.anneal) continue;
            float a = (float) (age < c.p.hot ? 1 : 1 - (age - c.p.hot) / (c.p.anneal - c.p.hot)) * c.p.glow;
            flat(out, m, c.x - eye.x, c.y - eye.y + 0.004, c.z - eye.z, c.dx, c.dz, T * 1.5f,
                    (Math.round(46 * a) << 24) | 0xFF9628);
        }
        buffers.endBatch(WeaponEffectRenderTypes.MOLTEN_GLOW);
    }

    private static void flat(VertexConsumer out, Matrix4f m, double px, double py, double pz, float dx, float dz, float h, int argb) {
        float nx = -dz, nz = dx;
        float cx = (float) px, cy = (float) py, cz = (float) pz;
        int a = argb >>> 24, r = argb >> 16 & 255, g = argb >> 8 & 255, b = argb & 255;
        PortVertex.of(out).addVertex(m, cx - dx * h - nx * h, cy, cz - dz * h - nz * h).setColor(r, g, b, a).endVertex();
        PortVertex.of(out).addVertex(m, cx - dx * h + nx * h, cy, cz - dz * h + nz * h).setColor(r, g, b, a).endVertex();
        PortVertex.of(out).addVertex(m, cx + dx * h + nx * h, cy, cz + dz * h + nz * h).setColor(r, g, b, a).endVertex();
        PortVertex.of(out).addVertex(m, cx + dx * h - nx * h, cy, cz + dz * h - nz * h).setColor(r, g, b, a).endVertex();
    }
}
