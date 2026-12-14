package com.stardew.craft.client.weapon.glow;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Camera;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/**
 * The burglar's shank's cutpurse body: a purse ({@code burglar_purse}, 3D, hand-painted; wine leather, gold drawstring,
 * a coin badge) flashes up at the stabbed target's chest, its face to the caster. When the blade draws out sideways
 * the purse parts at its middle: the top lifts and tips back, the bottom drops and leans, the cut faces (the open texture) showing
 * coins heaped in the dark; then both halves shrink away. Presentation only.
 */
public final class BurglarPurseFx {
    private static final DendriteMesh PURSE = new DendriteMesh("burglar_purse", "burglar_purse_paint", "burglar_purse_open");
    private static final double POP = 60, PART = 380, END = 520;
    private static final float SC = 0.045f;

    private record Cut(Vec3 at, Vector3f face, double stab, double slit) {}

    private static final List<Cut> CUTS = new ArrayList<>();

    private BurglarPurseFx() {}

    /** A cutpurse landed at {@code at}; {@code from} is the caster's eye; the slit opens at {@code slitAt}. */
    public static void cut(Vec3 at, Vec3 from, double stabAt, double slitAt) {
        Vec3 flat = new Vec3(from.x - at.x, 0, from.z - at.z);
        if (flat.lengthSqr() < 1e-4) flat = new Vec3(0, 0, 1);
        Vec3 base = at.add(flat.normalize().scale(0.12)).add(0, -0.22, 0);
        // Its face turned up or down to the caster's eye, so the badge reads from above too
        Vec3 d = from.subtract(base).normalize();
        CUTS.add(new Cut(base, new Vector3f((float) d.x, (float) d.y, (float) d.z), stabAt, slitAt));
        if (CUTS.size() > 6) com.stardew.craft.port.PortJava.removeFirst(CUTS);
    }

    public static void clear() {
        CUTS.clear();
    }

    public static void render(Matrix4f m, MultiBufferSource buffers, Camera camera, double now) {
        if (CUTS.isEmpty()) return;
        CUTS.removeIf(c -> now - c.slit > END);
        Matrix4f[] base = PURSE.pose("idle", 0);
        if (base == null) return;
        int low = -1, top = -1;
        for (int i = 0; i < PURSE.nodeCount(); i++) {
            if ("low".equals(PURSE.nodeName(i))) low = i;
            if ("top".equals(PURSE.nodeName(i))) top = i;
        }
        Vec3 eye = camera.getPosition();
        for (Cut c : CUTS) {
            double age = now - c.stab;
            if (age < 0) continue;
            double after = now - c.slit;
            float pop = (float) Math.min(1, age / POP), shrink = after > PART ? (float) Math.max(0, 1 - (after - PART) / (END - PART)) : 1;
            Vector3f f = c.face, r = new Vector3f(0, 1, 0).cross(f).normalize(), u = new Vector3f(f).cross(r).normalize();
            Vector3f pos = new Vector3f((float) (c.at.x - eye.x), (float) (c.at.y - eye.y), (float) (c.at.z - eye.z));
            Matrix4f[] pose = base.clone();
            if (after > 0) {
                float k = (float) Math.min(1, after / PART), ease = 1 - (1 - k) * (1 - k);
                // Model units: the top lifts four and tips back, the bottom falls six and leans to the side
                // Both halves turn about the cut line, four units up
                if (top >= 0) pose[top] = new Matrix4f(base[top]).translate(0, 4 + 4 * ease, -1.5f * ease).rotateX(-0.45f * ease).translate(0, -4, 0);
                if (low >= 0) pose[low] = new Matrix4f(base[low]).translate(0, 4 - 6 * k * k, 0.5f * ease).rotateZ(0.35f * ease).translate(0, -4, 0);
            }
            float s = SC * (0.6f + 0.4f * pop) * shrink;
            if (s <= 0) continue;
            PURSE.draw(buffers, after > 0 ? 1 : 0, m, FxMesh.frame(pos, r, u, f, s), pose, i -> true, 0xFFFFFF, 255);
        }
    }
}
