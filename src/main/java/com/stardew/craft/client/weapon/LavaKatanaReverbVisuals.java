package com.stardew.craft.client.weapon;

import com.stardew.craft.Config;
import com.stardew.craft.StardewCraft;
import com.stardew.craft.client.weapon.firstperson.LavaKatanaHands;
import com.stardew.craft.client.weapon.glow.LavaDetonation;
import com.stardew.craft.client.weapon.glow.LavaHitBurst;
import com.stardew.craft.client.weapon.glow.PixelCanvas;
import com.stardew.craft.client.weapon.glow.SoftFx;
import com.stardew.craft.combat.network.LavaKatanaImpactPayload;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import com.stardew.craft.port.net.neoforged.fml.common.EventBusSubscriber;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/**
 * Molten Reverb as others see it and as it lands: the brands flare when it ignites, each burn
 * swells its brand and throws a few sparks, and at the close every brand goes off. While it
 * runs, embers rise from the caster's sword hand; in first person the blade's own heat shows
 * it instead.
 */
@EventBusSubscriber(modid = StardewCraft.MODID, value = Dist.CLIENT)
public final class LavaKatanaReverbVisuals {
    private static final Vector3f UP = new Vector3f(0, 1, 0);
    private static final Map<Integer, Long> DETONATION_SOUNDS = new HashMap<>();

    private LavaKatanaReverbVisuals() {}

    public static void ignite(int casterId) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null || !(mc.level.getEntity(casterId) instanceof Player caster)
                || caster.distanceToSqr(mc.player) > 48 * 48) return;
        LavaKatanaMarkRenderer.flareAll(nowMs(mc, com.stardew.craft.port.net.minecraft.client.DeltaTracker.client().getGameTimeDeltaPartialTick(false)));
        Vec3 p = caster.position().add(0, 0.8, 0);
        sound(p, SoundEvents.FIRECHARGE_USE, 0.55f, 0.65f);
        sound(p, SoundEvents.BLAZE_SHOOT, 0.35f, 0.8f);
    }

    /** A burn during the reverb, or a brand going off as it closes. */
    public static void burst(LavaKatanaImpactPayload payload) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null) return;
        Vec3 point = new Vec3(payload.x(), payload.y(), payload.z());
        if (mc.player.distanceToSqr(point) > 48 * 48) return;
        double now = nowMs(mc, com.stardew.craft.port.net.minecraft.client.DeltaTracker.client().getGameTimeDeltaPartialTick(false));
        long seed = payload.gameTick() * 31 + payload.targetId();
        boolean effects = Config.ENABLE_WEAPON_SPECIAL_EFFECTS.get();
        if (payload.burn()) {
            LavaKatanaMarkRenderer.burn(payload.targetId(), now);
            sound(point, SoundEvents.LAVA_POP, 0.2f, 1.1f);
            if (effects) LavaHitBurst.spawn(point, now, 0.45f, new Vector3f(UP), seed, false, false);
            return;
        }
        int heat = LavaKatanaMarkClientState.getHeat(payload.targetId());
        net.minecraft.world.entity.Entity target = mc.level.getEntity(payload.targetId());
        double ground = target != null ? target.getY() : point.y - 0.9;
        if (!Long.valueOf(payload.gameTick()).equals(DETONATION_SOUNDS.put(payload.casterId(), payload.gameTick()))) {
            sound(point, SoundEvents.GENERIC_EXPLODE, 0.85f, 0.72f);
            sound(point, SoundEvents.FIRECHARGE_USE, 0.65f, 0.7f);
            if (payload.casterId() == mc.player.getId()) CameraShakeState.kick(0.14f, 3, 0.3f);
        }
        if (!effects) return;
        LavaDetonation.spawn(point, ground, now, heat > 0 ? heat : 3, seed);
    }

    @SubscribeEvent
    public static void render(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_PARTICLES) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null || !Config.ENABLE_WEAPON_SPECIAL_EFFECTS.get()) return;
        if (mc.level.getGameTime() % 200 == 0) {
            DETONATION_SOUNDS.keySet().removeIf(id -> mc.level.getEntity(id) == null);
        }
        var ids = LavaKatanaReverbClientState.activeCasterIds();
        if (ids.isEmpty()) return;
        float partial = event.getPartialTick();
        double now = nowMs(mc, partial);
        var camera = event.getCamera();
        Vec3 eye = camera.getPosition();
        Vector3f right = new Vector3f(camera.getLeftVector()).negate(), up = new Vector3f(camera.getUpVector());
        Matrix4f m = event.getPoseStack().last().pose();
        var buffers = mc.renderBuffers().bufferSource();
        var glow = buffers.getBuffer(SoftFx.Sprite.GLOW.add());
        for (int id : ids) {
            if (!(mc.level.getEntity(id) instanceof Player caster) || !caster.isAlive()
                    || caster.distanceToSqr(eye) > 32 * 32) continue;
            if (caster == mc.player && LavaKatanaHands.drawsHand()) continue;
            float elapsed = LavaKatanaReverbClientState.elapsedMs(id, partial);
            float progress = LavaKatanaReverbClientState.progress(id, partial);
            float fade = Math.min(1, elapsed / 300) * Math.min(1, (1 - progress) * 12);
            Vector3f hand = hand(caster, partial, eye);
            float swell = (float) Math.exp(-(elapsed % 500) / 150);
            SoftFx.billboard(glow, m, hand, right, up, 0.22f * (1 + 0.25f * swell), 0, 0xFF7A1A,
                    (0.2f + 0.15f * swell) * fade);
            for (int j = 0; j < 7; j++) {
                float cycle = (float) ((now + j * 800.0 / 7) / 800.0);
                int round = (int) Math.floor(cycle);
                float f = cycle - round;
                float side = hash(id, j, round) - 0.5f, depth = hash(id, j, round + 7919) - 0.5f;
                Vector3f p = new Vector3f(right).mul(side * 0.2f * (0.4f + f)).add(new Vector3f(0, 0.55f * f, 0))
                        .add(new Vector3f(right).cross(up).mul(depth * 0.15f)).add(hand);
                // Pixel embers: one texel of the item grain, cooling as they rise and blinking out
                // one by one as the window closes.
                if (f > 0.92f || hash(id, j, round + 31) > fade) continue;
                boolean flicker = Math.sin(now * 0.045 + j * 1.7) < 0;
                int colour = (f < 0.3f ? 2 : f < 0.6f ? 5 : 7) + (flicker ? 1 : 0);
                PixelCanvas.dot(buffers, m, p, right, up, (f < 0.25f ? 1.5f : 1) / PixelCanvas.TEXELS_PER_BLOCK, colour);
            }
        }
        buffers.endBatch(SoftFx.Sprite.GLOW.add());
        buffers.endBatch(PixelCanvas.dots());
    }

    /** Roughly where the sword hand is, relative to the eye. */
    private static Vector3f hand(Player caster, float partial, Vec3 eye) {
        double yaw = Math.toRadians(net.minecraft.util.Mth.rotLerp(partial, caster.yBodyRotO, caster.yBodyRot));
        float side = caster.getMainArm() == HumanoidArm.RIGHT ? 1 : -1;
        Vec3 forward = new Vec3(-Math.sin(yaw), 0, Math.cos(yaw)), rightOfBody = new Vec3(-Math.cos(yaw), 0, -Math.sin(yaw));
        Vec3 p = caster.getPosition(partial).add(0, caster.getBbHeight() * 0.58, 0)
                .add(rightOfBody.scale(0.38 * side)).add(forward.scale(0.35)).subtract(eye);
        return new Vector3f((float) p.x, (float) p.y, (float) p.z);
    }

    private static double nowMs(Minecraft mc, float partial) {
        return mc.level == null ? 0 : (mc.level.getGameTime() + partial) * 50.0;
    }

    private static float hash(int a, int b, int c) {
        int x = a * 0x9E3779B9 ^ b * 0x85EBCA6B ^ c * 0xC2B2AE35;
        x ^= x >>> 15;
        x *= 0x2C1B3C6D;
        x ^= x >>> 12;
        return (x & 0xFFFFFF) / (float) 0x1000000;
    }

    private static void sound(Vec3 point, net.minecraft.sounds.SoundEvent sound, float volume, float pitch) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level != null) mc.level.playLocalSound(point.x, point.y, point.z, sound,
                SoundSource.PLAYERS, volume, pitch, false);
    }
}
