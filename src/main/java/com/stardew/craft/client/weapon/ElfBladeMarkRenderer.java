package com.stardew.craft.client.weapon;

import com.stardew.craft.Config;
import com.stardew.craft.client.weapon.firstperson.ElfPixels;
import com.stardew.craft.client.weapon.glow.PixelCanvas;
import com.stardew.craft.client.weapon.glow.SoftFx;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/**
 * The elf blade's leaf marks: one small hand-drawn pixel leaf per stack (at most ten), set in a
 * crescent on the near side of the target, at the surface the camera sees. A new stack's leaf flashes
 * moon-white for a moment; as the marks run out the leaves shrink away. A faint mint light lies under
 * the crescent, a little stronger with each stack.
 */
public final class ElfBladeMarkRenderer {
    /** A leaf, tip to the upper right: 0 moon white, 1 pale, 2 mint, 3 jade, 4 deep jade. */
    private static final String[] GLYPH = {"..21", ".320", "43.."};
    private static final float PX = 0.055f;
    private static final Map<Integer, int[]> SEEN = new HashMap<>();
    private static final Map<Integer, Double> CHANGED = new HashMap<>();

    private ElfBladeMarkRenderer() {}

    public static void onRenderLevel(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_ENTITIES) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || !Config.ENABLE_WEAPON_SPECIAL_EFFECTS.getAsBoolean()) return;
        var ids = ElfBladeMarkClientState.markedEntityIds();
        if (ids.isEmpty()) {
            SEEN.clear();
            CHANGED.clear();
            return;
        }
        float partial = event.getPartialTick().getGameTimeDeltaPartialTick(false);
        long tick = mc.level.getGameTime();
        double now = (tick + partial) * 50.0;
        var camera = event.getCamera();
        Vec3 cam = camera.getPosition();
        Vector3f right = new Vector3f(camera.getLeftVector()).negate(), up = new Vector3f(camera.getUpVector());
        Matrix4f m = event.getPoseStack().last().pose();
        var buffers = mc.renderBuffers().bufferSource();
        // Glows first, then the pixels: asking for another kind of buffer ends the one before it.
        var glow = buffers.getBuffer(SoftFx.Sprite.GLOW.add());
        java.util.List<Runnable> pixels = new java.util.ArrayList<>();
        for (int id : ids) {
            if (!(mc.level.getEntity(id) instanceof LivingEntity target) || !target.isAlive()
                    || target.distanceToSqr(cam) > 32 * 32) continue;
            var info = ElfBladeMarkClientState.getMarkInfo(id, tick);
            if (info == null || info.stacks <= 0) continue;
            int[] was = SEEN.get(id);
            if (was == null || was[0] != info.stacks) {
                if (was == null || info.stacks > was[0]) CHANGED.put(id, now);
                SEEN.put(id, new int[] {info.stacks});
            }
            var bounds = target.getBoundingBox().move(target.getPosition(partial).subtract(target.position()));
            Vec3 center = bounds.getCenter();
            Vec3 point = bounds.clip(cam, center).orElse(center).add(cam.subtract(center).normalize().scale(0.06));
            Vector3f c = new Vector3f((float) (point.x - cam.x), (float) (point.y - cam.y), (float) (point.z - cam.z));
            float fade = Math.min(1, (info.endTick - tick - partial) / 20f);
            if (fade <= 0) continue;
            int n = Math.min(10, info.stacks);
            double since = now - CHANGED.getOrDefault(id, -1e9);
            SoftFx.billboard(glow, m, c, right, up, 0.3f + 0.03f * n, 0, 0xC8F0C0, (0.12f + 0.02f * n) * fade);
            float px = PX * fade;
            for (int i = 0; i < n; i++) {
                // A crescent below and to both sides of the point, filling from its middle outward
                int slot = i == 0 ? 0 : (i % 2 == 1 ? (i + 1) / 2 : -(i / 2));
                double an = -Math.PI / 2 + slot * 0.42, r = 0.3;
                Vector3f at = new Vector3f(right).mul((float) (Math.cos(an) * r)).add(new Vector3f(up).mul((float) (Math.sin(an) * r * 0.8))).add(c);
                boolean fresh = i == n - 1 && since < 160;
                for (int row = 0; row < GLYPH.length; row++) {
                    for (int col = 0; col < 4; col++) {
                        char ch = GLYPH[row].charAt(col);
                        if (ch == '.') continue;
                        int k = fresh ? Math.min(1, ch - '0') : ch - '0';
                        Vector3f p = new Vector3f(right).mul((col - 1.5f) * px).add(new Vector3f(up).mul((1 - row) * px)).add(at);
                        int rgb = ElfPixels.PAL[k];
                        float size = px;
                        pixels.add(() -> PixelCanvas.square(buffers, m, p, right, up, size, rgb));
                    }
                }
            }
        }
        buffers.endBatch(SoftFx.Sprite.GLOW.add());
        if (!pixels.isEmpty()) {
            pixels.forEach(Runnable::run);
            buffers.endBatch(PixelCanvas.squares());
        }
        SEEN.keySet().retainAll(ids);
        CHANGED.keySet().retainAll(ids);
    }
}
