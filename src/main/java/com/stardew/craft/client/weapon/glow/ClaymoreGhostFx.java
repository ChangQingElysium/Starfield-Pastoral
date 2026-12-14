package com.stardew.craft.client.weapon.glow;

import static com.stardew.craft.client.weapon.glow.PixelNoise.h32;

import com.mojang.blaze3d.vertex.PoseStack;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import net.minecraft.client.Camera;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/**
 * The claymore's fold-back, "steel ghost fold-back" (大剑/设计.md): a ghost greatsword of folded steel
 * ({@code claymore_ghost}, built in Blockbench) lying flat at the caster's chest, its hilt before them.
 * <ul>
 * <li>The first cut sweeps it from behind the left to before the right in 0.18 s, easing to a stop, where it hangs,
 * trembling, waiting for the return.</li>
 * <li>The return flashes it ({@code claymore_ghost_flash}, edges white) and drives it back to the left in 0.12 s, faster
 * and heavier; at the end it checks, sinks, shrinks and throws off steel shavings ({@link ClaymoreArt#SHAVINGS}).
 * With no return it hangs 0.9 s and sinks away.</li>
 * </ul>
 * Presentation only: the server owns both cuts, when the return comes and what they hit.
 */
public final class ClaymoreGhostFx {
    private static final DendriteMesh MESH = new DendriteMesh("claymore_ghost", "claymore_ghost_paint", "claymore_ghost_flash");
    private static final float SC = 0.067f, PX = 1 / 30f;
    private static final double SWEEP = 180, BACK = 120, FADE = 200, WAIT = 1100;
    private static final float FROM = -42, TO = 16, END = -50, TILT = 2;
    private static final Map<Integer, Ghost> GHOSTS = new HashMap<>();
    private static final List<Mote> MOTES = new ArrayList<>();

    private static final class Ghost {
        final double out;
        double back = -1;
        boolean shed;

        Ghost(double out) {
            this.out = out;
        }
    }

    private record Mote(Vec3 at, Vec3 v, double start, int kind) {}

    private ClaymoreGhostFx() {}

    public static void clear() {
        GHOSTS.clear();
        MOTES.clear();
    }

    /** The first cut began. */
    public static void out(int caster, double now) {
        GHOSTS.put(caster, new Ghost(now));
    }

    /** The return began. */
    public static void back(int caster, double now) {
        Ghost g = GHOSTS.get(caster);
        if (g == null || g.back >= 0) GHOSTS.put(caster, g = new Ghost(now - SWEEP - 60));
        g.back = now;
    }

    public static void render(PoseStack pose, MultiBufferSource.BufferSource buffers, Camera camera, ClientLevel level, float partial,
            double now) {
        if (GHOSTS.isEmpty() && MOTES.isEmpty()) return;
        Matrix4f m = pose.last().pose();
        Vec3 eye = camera.getPosition();
        Vector3f right = new Vector3f(camera.getLeftVector()).negate(), up = new Vector3f(camera.getUpVector());
        List<Vector3f> glow = new ArrayList<>();
        for (Iterator<Map.Entry<Integer, Ghost>> it = GHOSTS.entrySet().iterator(); it.hasNext();) {
            var en = it.next();
            Ghost g = en.getValue();
            Entity e = level.getEntity(en.getKey());
            double t = now - g.out;
            if (e == null || g.back < 0 && t > WAIT + FADE || g.back >= 0 && now - g.back > BACK + FADE) {
                it.remove();
                continue;
            }
            if (t < 0) continue;
            float a, scale = (float) Math.min(1, 0.3 + t / 60), sink = 0;
            int tex = 0;
            if (g.back >= 0) {
                double rt = now - g.back;
                double q = Math.min(1, rt / BACK);
                a = (float) (TO + (END - TO) * q * q * (3 - 2 * q));
                if (rt < 200) tex = 1;
                if (rt < BACK + 20) glow.add(null);
                if (rt > BACK) {
                    double k = (rt - BACK) / FADE;
                    scale *= (float) (1 - k);
                    sink = (float) (0.3 * k);
                }
            } else if (t < SWEEP) {
                double q = t / SWEEP;
                a = (float) (FROM + (TO - FROM) * (1 - (1 - q) * (1 - q)));
            } else {
                double h = t - SWEEP;
                a = (float) (TO + 2.5 * Math.sin(h / 35) * Math.exp(-h / 260));
                if (t > WAIT) {
                    double k = (t - WAIT) / FADE;
                    scale *= (float) (1 - k);
                    sink = (float) (0.3 * k);
                }
            }
            if (scale <= 0.02f) continue;
            // One's own ghost in first person: the hilt sits under the bottom edge and the blade rises out of it, sweeping
            // across below the crosshair; a hilt before the eye would hide everything and foreshorten the blade to nothing.
            var mc = net.minecraft.client.Minecraft.getInstance();
            boolean own = e == mc.getCameraEntity() && mc.options.getCameraType().isFirstPerson();
            float ahead = own ? 0.3f : 0.25f;
            double yaw = Math.toRadians(e.getViewYRot(partial) + a);
            double tilt = Math.toRadians(own ? -6 : TILT);
            Vector3f f = new Vector3f((float) (-Math.sin(yaw) * Math.cos(tilt)), (float) -Math.sin(tilt), (float) (Math.cos(yaw) * Math.cos(tilt)));
            Vector3f wu = new Vector3f(0, 1, 0), r = new Vector3f(wu).cross(f).normalize(), u = new Vector3f(f).cross(r).normalize();
            Vec3 chest = e.getPosition(partial).add(0, e.getBbHeight() * (own ? 0.55f : 0.62f) - sink, 0).add(f.x * ahead, f.y * ahead, f.z * ahead);
            Matrix4f[] base = MESH.pose("idle", 0);
            if (base == null) continue;
            MESH.draw(buffers, tex, m, FxMesh.frame(rel(chest, eye), r, u, f, SC * scale), base, i -> true, 0xFFFFFF, 255);
            if (!glow.isEmpty() && glow.get(glow.size() - 1) == null) {
                glow.remove(glow.size() - 1);
                for (int k = 1; k <= 3; k++) {
                    float d = 0.6f * k * scale;
                    glow.add(new Vector3f(rel(chest, eye)).add(new Vector3f(f).mul(d)));
                }
            }
            // the return ends: shavings fly off the blade
            if (g.back >= 0 && !g.shed && now - g.back >= BACK) {
                g.shed = true;
                for (int k = 0; k < 8; k++) {
                    float d = (0.5f + 0.25f * k) * SC / 0.067f;
                    Vec3 at = chest.add(f.x * d, f.y * d, f.z * d);
                    Vec3 v = new Vec3(-r.x, 0.6 + h32(k, 1, en.getKey()), -r.z).scale(0.8 + h32(k, 2, en.getKey()));
                    MOTES.add(new Mote(at, v, now + 12 * k, k % ClaymoreArt.SHAVINGS.length));
                }
            }
        }
        MOTES.removeIf(mo -> now - mo.start() > 450);
        for (Mote mo : MOTES) {
            double k = (now - mo.start()) / 1000;
            if (k < 0) continue;
            Vec3 p = mo.at().add(mo.v().scale(k)).add(0, -6 * k * k, 0);
            Vector3f c = rel(p, eye), q = new Vector3f();
            String[] gr = ClaymoreArt.SHAVINGS[mo.kind()];
            for (int y = 0; y < gr.length; y++)
                for (int x = 0; x < gr[y].length(); x++) {
                    char ch = gr[y].charAt(x);
                    if (ch == '.') continue;
                    q.set(c).add(new Vector3f(right).mul((x - gr[y].length() / 2f + 0.5f) * PX)).add(new Vector3f(up).mul((gr.length / 2f - y - 0.5f) * PX));
                    PixelCanvas.square(buffers, m, q, right, up, PX, ClaymoreArt.COL[ClaymoreArt.KEYS.indexOf(ch)]);
                }
        }
        buffers.endBatch(PixelCanvas.squares());
        if (!glow.isEmpty()) {
            var out = buffers.getBuffer(SoftFx.Sprite.GLOW.add());
            for (Vector3f c : glow) SoftFx.billboard(out, m, c, right, up, 0.4f, 0, 0xE8F0FF, 0.16f);
            buffers.endBatch(SoftFx.Sprite.GLOW.add());
        }
    }

    private static Vector3f rel(Vec3 p, Vec3 eye) {
        return new Vector3f((float) (p.x - eye.x), (float) (p.y - eye.y), (float) (p.z - eye.z));
    }
}
