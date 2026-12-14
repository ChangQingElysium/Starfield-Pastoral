package com.stardew.craft.client.weapon;

import com.stardew.craft.Config;
import com.stardew.craft.StardewCraft;
import com.stardew.craft.client.weapon.firstperson.InsectHands;
import com.stardew.craft.client.weapon.firstperson.ThirdPersonBlade;
import com.stardew.craft.client.weapon.glow.InsectHitBurst;
import com.stardew.craft.client.weapon.glow.InsectSkillFx;
import com.stardew.craft.combat.network.MeleeImpactPayload;
import com.stardew.craft.combat.network.WeaponSkillAnimPayload;
import java.util.HashMap;
import java.util.Map;
import java.util.function.Supplier;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import com.stardew.craft.port.net.neoforged.fml.common.EventBusSubscriber;
import com.stardew.craft.port.net.neoforged.neoforge.client.event.ClientTickEvent;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector2f;
import org.joml.Vector3f;

/**
 * The insect head's hits, eye stance and dash. Presentation only: the server owns the stance, its empowered hit and
 * the vulnerability it leaves, and every dash, its targets and whether it may go on. The swing is
 * {@link InsectHands}'; pixel boards are {@link InsectHitBurst}'s, the scythes and wings {@link InsectSkillFx}'s.
 */
@EventBusSubscriber(modid = StardewCraft.MODID, value = Dist.CLIENT)
public final class InsectHeadVisuals {
    /** Server values: the stance's 30 ticks, the vulnerability's 3 seconds, a dash's 5 ticks. */
    private static final float STANCE_MS = 1500, VULNERABLE_MS = 3000;
    /** A dash that follows another this soon is its next stage. */
    private static final long CHAIN_TICKS = 50;
    private static final Map<Integer, long[]> CHAINS = new HashMap<>();
    @Nullable private static ClientLevel activeLevel;
    private static boolean eyeOpen;

    private InsectHeadVisuals() {}

    static double now(Minecraft mc) {
        return mc.level == null ? 0 : (mc.level.getGameTime() + com.stardew.craft.port.net.minecraft.client.DeltaTracker.client().getGameTimeDeltaPartialTick(false)) * 50.0;
    }

    /** The stance's lift or a dash began. */
    public static void start(WeaponSkillAnimPayload payload) {
        var mc = Minecraft.getInstance();
        ensureLevel(mc.level);
        if (mc.level == null || mc.player == null || !InsectHands.isSkillId(payload.skillId())) return;
        ThirdPersonBlade.skill(payload.casterEntityId(), payload.weaponId(), payload.skillId());
        boolean own = payload.casterEntityId() == mc.player.getId();
        if (own) InsectHands.skill(payload.skillId());
        double now = now(mc);
        Vec3 origin = new Vec3(payload.originX(), payload.originY(), payload.originZ());
        if (InsectHands.STANCE.equals(payload.skillId())) {
            mc.level.playLocalSound(origin.x, origin.y + 1.2, origin.z, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 0.7f, 1.6f, false);
            mc.level.playLocalSound(origin.x, origin.y + 1.2, origin.z, SoundEvents.BEEHIVE_WORK, SoundSource.PLAYERS, 0.25f, 1.5f, false);
            if (!Config.ENABLE_WEAPON_SPECIAL_EFFECTS.get()) return;
            InsectSkillFx.raise(payload.casterEntityId(), now);
            if (own) {
                InsectHitBurst.eye(InsectHeadVisuals::bladeTip, now, STANCE_MS);
                eyeOpen = true;
            }
            return;
        }
        // A dash: count its stage, leave wings that follow the dasher for its five ticks
        long[] chain = CHAINS.computeIfAbsent(payload.casterEntityId(), k -> new long[] {Long.MIN_VALUE / 2, 0});
        chain[1] = payload.startGameTick() - chain[0] <= CHAIN_TICKS ? Math.min(3, chain[1] + 1) : 1;
        chain[0] = payload.startGameTick();
        mc.level.playLocalSound(origin.x, origin.y + 1, origin.z, SoundEvents.PHANTOM_FLAP, SoundSource.PLAYERS, 0.55f, 1.7f + 0.1f * chain[1], false);
        mc.level.playLocalSound(origin.x, origin.y + 1, origin.z, SoundEvents.PLAYER_ATTACK_SWEEP, SoundSource.PLAYERS, 0.35f, 1.4f, false);
        if (!Config.ENABLE_WEAPON_SPECIAL_EFFECTS.get()) return;
        double yaw = Math.toRadians(payload.yaw());
        Vector3f dir = new Vector3f((float) -Math.sin(yaw), 0, (float) Math.cos(yaw));
        int id = payload.casterEntityId();
        InsectSkillFx.wings(() -> {
            var lvl = Minecraft.getInstance().level;
            Entity e = lvl == null ? null : lvl.getEntity(id);
            if (e == null || !e.isAlive()) return null;
            return e.getPosition(com.stardew.craft.port.net.minecraft.client.DeltaTracker.client().getGameTimeDeltaPartialTick(false));
        }, now, dir, 1 + 0.15f * (chain[1] - 1), own);
    }

    /** The local player's blade tip in the world, while the hand is drawn. */
    @Nullable
    private static Vec3 bladeTip() {
        var mc = Minecraft.getInstance();
        Vector3f v = InsectHands.tipView(now(mc));
        if (v == null) return null;
        var camera = mc.gameRenderer.getMainCamera();
        Vector3f right = new Vector3f(camera.getLeftVector()).negate(), up = new Vector3f(camera.getUpVector());
        Vector3f back = new Vector3f(camera.getLookVector()).negate();
        Vector3f w = right.mul(v.x).add(up.mul(v.y)).add(back.mul(v.z));
        return camera.getPosition().add(w.x, w.y, w.z);
    }

    /** A confirmed hit: a blade hit, the stance's empowered hit or a dash hit. */
    static void impact(MeleeImpactPayload payload, Vec3 point) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null) return;
        ensureLevel(mc.level);
        boolean own = payload.casterId() == mc.player.getId();
        boolean eye = payload.kind() == MeleeImpactPayload.Kind.INSECT_EYE, dash = payload.kind() == MeleeImpactPayload.Kind.INSECT_DASH;
        double now = now(mc);
        ThirdPersonBlade.hit(payload.casterId());
        InsectHands.Contact contact = own ? InsectHands.contact(dash ? InsectHands.DASH : "", payload.critical()) : null;
        double at = now + (contact != null ? contact.delay() : 0);
        if (eye && own) {
            InsectHitBurst.closeEye(now);
            eyeOpen = false;
        }
        if (eye) InsectSkillFx.lower(payload.casterId(), now);
        if (!Config.ENABLE_WEAPON_SPECIAL_EFFECTS.get()) return;
        var camera = mc.gameRenderer.getMainCamera();
        Vector3f right = new Vector3f(camera.getLeftVector()).negate(), up = new Vector3f(camera.getUpVector());
        Vector2f screen = contact != null ? contact.screen() : new Vector2f(-0.7f, -0.7f);
        Vector3f cut = right.mul(screen.x).add(up.mul(screen.y)).normalize();
        long seed = payload.gameTick() * 31 + payload.targetId();
        if (!eye) {
            InsectHitBurst.spawn(point, at, cut, seed, own, payload.critical(), dash ? InsectHitBurst.Kind.SKIM : InsectHitBurst.Kind.BITE);
            return;
        }
        Entity target = mc.level.getEntity(payload.targetId());
        if (target == null) {
            InsectHitBurst.spawn(point, at, cut, seed, own, true, InsectHitBurst.Kind.EYE_FLASH);
            return;
        }
        AABB box = target.getBoundingBox();
        float half = (float) Math.max(box.getXsize(), box.getZsize()) / 2, h = (float) box.getYsize();
        int id = target.getId();
        // On the side of the box that faces the camera, so a big or a small target is closed on alike
        // Out past the arms that zombies hold forward, so the jaws are not swallowed by the body
        Supplier<Vec3> face = side(id, h * 0.58f, half + 0.5f);
        InsectSkillFx.strike(face, at, half * 1.5f + 0.25f);
        InsectHitBurst.spawn(face.get() != null ? face.get() : point, at + 60, cut, seed, own, true, InsectHitBurst.Kind.EYE_FLASH);
        InsectHitBurst.lattice(side(id, h * 0.5f, half + 0.06f), at + 120, VULNERABLE_MS, half * 0.95f, h * 0.5f * 0.95f, seed, own);
    }

    /** A point {@code height} blocks up the target's box, {@code out} blocks from its axis toward the camera; null once it is gone. */
    private static Supplier<Vec3> side(int id, float height, float out) {
        return () -> {
            var mc = Minecraft.getInstance();
            Entity e = mc.level == null ? null : mc.level.getEntity(id);
            if (e == null || !e.isAlive()) return null;
            Vec3 p = e.getPosition(com.stardew.craft.port.net.minecraft.client.DeltaTracker.client().getGameTimeDeltaPartialTick(false));
            Vec3 cam = mc.gameRenderer.getMainCamera().getPosition();
            double dx = cam.x - p.x, dz = cam.z - p.z, l = Math.max(1.0E-4, Math.hypot(dx, dz));
            return p.add(dx / l * out, height, dz / l * out);
        };
    }

    @SubscribeEvent
    public static void tick(ClientTickEvent.Post event) {
        var mc = Minecraft.getInstance();
        if (!eyeOpen || mc.player == null) return;
        if (!InsectEyeStanceClientState.isActive(mc.player)) {
            InsectHitBurst.closeEye(now(mc));
            InsectSkillFx.lower(mc.player.getId(), now(mc));
            eyeOpen = false;
        }
    }

    @SubscribeEvent
    public static void render(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_PARTICLES) return;
        Minecraft mc = Minecraft.getInstance();
        ensureLevel(mc.level);
        if (mc.level == null || !Config.ENABLE_WEAPON_SPECIAL_EFFECTS.get()) return;
        float partial = event.getPartialTick();
        double now = (mc.level.getGameTime() + partial) * 50.0;
        var buffers = mc.renderBuffers().bufferSource();
        InsectSkillFx.render(event.getPoseStack(), buffers, event.getCamera(), mc.level, partial, now);
        InsectHitBurst.renderWorld(event.getPoseStack(), buffers, event.getCamera(), now, InsectHands.drawsHand());
    }

    private static void ensureLevel(@Nullable ClientLevel level) {
        if (activeLevel == level) return;
        activeLevel = level;
        InsectHitBurst.clear();
        InsectSkillFx.clear();
        CHAINS.clear();
        eyeOpen = false;
    }
}
