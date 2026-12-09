package com.stardew.craft.client.weapon;

import com.stardew.craft.client.weapon.glow.LavaBrandPixels;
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
 * The molten brand on a target: the pixel fissure of {@link LavaBrandPixels} on the side facing
 * the viewer, with normal world occlusion, over a soft heat glow. It lands at the moment the
 * brand's cut reaches the target; heat makes it longer and hotter. Every burn pulses it and
 * sheds a drop and embers; the reverb's ignition makes every brand flare at once.
 */
public final class LavaKatanaMarkRenderer {
    private static final float BURN_MS = 500;
    /** When each mark was carved, and its last burn the server showed us. */
    private static final Map<Integer, Double> CARVED = new HashMap<>(), BURNED = new HashMap<>();
    private static final Map<Integer, LavaBrandPixels> PIXELS = new HashMap<>();
    private static double flaredAt = Double.NEGATIVE_INFINITY;
    private static net.minecraft.client.multiplayer.ClientLevel level;

    private LavaKatanaMarkRenderer() {}

    /** The brand lands on {@code entityId} at {@code atMs}; it is carved from then. */
    public static void carve(int entityId, double atMs) {
        CARVED.put(entityId, atMs);
    }

    public static void burn(int entityId, double atMs) {
        BURNED.put(entityId, atMs);
    }

    /** Every brand flares together, as the reverb ignites. */
    public static void flareAll(double atMs) {
        flaredAt = atMs;
    }

    public static void onRenderLevel(RenderLevelStageEvent event) {
        Minecraft mc = Minecraft.getInstance();
        if (level != mc.level) {
            PIXELS.values().forEach(LavaBrandPixels::close);
            PIXELS.clear();
            CARVED.clear();
            BURNED.clear();
            level = mc.level;
        }
        if (mc.level == null) return;
        float partial = event.getPartialTick().getGameTimeDeltaPartialTick(false);
        double now = (mc.level.getGameTime() + partial) * 50.0;
        var ids = LavaKatanaMarkClientState.markedEntityIds();
        // A carve can arrive just before the mark itself; keep it a moment before giving up on it.
        CARVED.entrySet().removeIf(entry -> !ids.contains(entry.getKey()) && now - entry.getValue() > 1000);
        BURNED.keySet().removeIf(id -> !ids.contains(id));
        PIXELS.entrySet().removeIf(entry -> {
            if (ids.contains(entry.getKey())) return false;
            entry.getValue().close();
            return true;
        });
        if (ids.isEmpty()) return;
        var camera = event.getCamera();
        Vec3 eye = camera.getPosition();
        Vector3f right = new Vector3f(camera.getLeftVector()).negate(), up = new Vector3f(camera.getUpVector());
        Matrix4f m = event.getPoseStack().last().pose();
        var buffers = mc.renderBuffers().bufferSource();
        long tick = mc.level.getGameTime();
        for (int id : ids) {
            if (!(mc.level.getEntity(id) instanceof LivingEntity target) || !target.isAlive()
                    || target.distanceToSqr(eye) > 32 * 32 || !LavaKatanaMarkClientState.isMarked(id, tick)) continue;
            // A mark first seen without a landing (joined mid-burn, or the brand was out of view) is already cut.
            double carved = CARVED.computeIfAbsent(id, key -> now - 1000);
            if (now < carved) continue;
            Vec3 body = target.getPosition(partial).add(0, target.getBbHeight() * 0.6, 0);
            Vec3 toEye = eye.subtract(body).normalize().scale(target.getBbWidth() * 0.52 + 0.05);
            Vec3 face = body.add(toEye).subtract(eye);
            Vector3f c = new Vector3f((float) face.x, (float) face.y, (float) face.z);
            int heat = Math.max(1, Math.min(5, LavaKatanaMarkClientState.getHeat(id)));
            int remaining = LavaKatanaMarkClientState.remainingTicks(id, tick);
            float expire = remaining * 50 < LavaBrandPixels.EXPIRE_MS ? LavaBrandPixels.EXPIRE_MS - remaining * 50 : -1;
            float age = (float) (now - carved), burnAge = burnAge(id, now, carved);
            float flare = now - flaredAt < 600 ? (float) Math.exp(-(now - flaredAt) / 200) : 0;
            float swell = Math.max(flare, burnAge < BURN_MS ? (float) Math.exp(-burnAge / 140) * 0.6f : 0);
            float scale = Math.max(0.75f, Math.min(1.3f, target.getBbHeight() / 1.8f));
            // Light under the pixels: smooth, and dying with the brand.
            float light = (0.22f + 0.05f * heat + 0.3f * swell) * (expire < 0 ? 1 : 1 - expire / LavaBrandPixels.EXPIRE_MS)
                    * Math.min(1, age / 120);
            SoftFx.billboard(buffers.getBuffer(SoftFx.Sprite.GLOW.add()), m, c, right, up,
                    (0.45f + 0.05f * heat) * scale * (1 + 0.25f * swell), 0, 0xFF6A1C, light);
            // Flare from the reverb shows as a burn on every brand.
            float pulse = flare > 0.05f ? (float) (now - flaredAt) : burnAge;
            PIXELS.computeIfAbsent(id, key -> new LavaBrandPixels(key * 31 + 7)).render(buffers, m,
                    new Vector3f(c).add(new Vector3f(c).normalize(-0.01f)), right, up, scale, age, heat, pulse, expire);
        }
        buffers.endBatch(SoftFx.Sprite.GLOW.add());
    }

    /** Milliseconds since the last burn: the one the server showed, or else the burn rhythm counted from the carve. */
    private static float burnAge(int id, double now, double carved) {
        Double shown = BURNED.get(id);
        if (shown != null && now - shown < BURN_MS + 100) return (float) (now - shown);
        double since = now - carved - 300;
        return since < 0 ? Float.POSITIVE_INFINITY : (float) (since % BURN_MS);
    }
}
