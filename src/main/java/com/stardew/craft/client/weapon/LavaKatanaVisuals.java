package com.stardew.craft.client.weapon;

import com.stardew.craft.Config;
import com.stardew.craft.StardewCraft;
import com.stardew.craft.combat.network.LavaKatanaImpactPayload;
import com.stardew.craft.combat.network.WeaponSkillAnimPayload;
import com.stardew.craft.client.weapon.firstperson.LavaKatanaHands;
import com.stardew.craft.client.weapon.glow.LavaBrandLine;
import com.stardew.craft.client.weapon.glow.LavaDetonation;
import com.stardew.craft.client.weapon.glow.LavaHitBurst;
import com.stardew.craft.item.weapon.IStardewWeapon;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import com.stardew.craft.port.net.neoforged.fml.common.EventBusSubscriber;
import com.stardew.craft.port.net.neoforged.neoforge.client.event.ClientTickEvent;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import org.joml.Vector2f;
import org.joml.Vector3f;
import org.jetbrains.annotations.Nullable;

/** Lava Katana's short-lived, client-only performance: slash, confirmed impact and heat. */
@EventBusSubscriber(modid = StardewCraft.MODID, value = Dist.CLIENT)
public final class LavaKatanaVisuals {
    public static final String SWING = "lava_katana_swing";
    public static final String REVERB = "lava_katana_reverb";
    public static final String BRAND = "lava_katana_brand";
    private static final double RANGE_SQR = 48 * 48;
    private static final Map<Integer, Long> SWING_SOUNDS = new HashMap<>();
    private static final Map<Integer, Long> IMPACT_SOUNDS = new HashMap<>();
    private static ClientLevel activeLevel;
    private static long freezeUntil;
    private static long frozenStart;
    private static String frozenSkill;
    private static float frozenProgress;

    private LavaKatanaVisuals() {}

    public record Action(String skillId, long startTick, float progress) {}

    @Nullable
    public static Action action(LivingEntity entity, float partialTick) {
        if (!entity.isAlive() || !(entity.getMainHandItem().getItem() instanceof IStardewWeapon weapon)
                || !"lava_katana".equals(weapon.getWeaponId())) {
            return null;
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || entity.level() != mc.level) {
            return null;
        }
        float skillProgress = WeaponSkillAnimationClient.getWorldActionProgress(entity.getId(), partialTick);
        WeaponSkillAnimPayload skill = WeaponSkillAnimationClient.getWorldAction(entity.getId());
        Action action;
        if (skillProgress >= 0 && skill != null) {
            if (!(BRAND.equals(skill.skillId()) || REVERB.equals(skill.skillId())) || !"lava_katana".equals(skill.weaponId())) {
                return null;
            }
            action = new Action(skill.skillId(), skill.startGameTick(), skillProgress);
        } else {
            float swing = entity.getAttackAnim(partialTick);
            if (swing <= 0 || entity.swingingArm != InteractionHand.MAIN_HAND) {
                return null;
            }
            action = new Action(SWING, mc.level.getGameTime() - Math.max(0, entity.swingTime), swing);
        }
        if (entity == mc.player && activeLevel == mc.level && Util.getMillis() < freezeUntil
                && action.startTick() == frozenStart && action.skillId().equals(frozenSkill)) {
            return new Action(action.skillId(), action.startTick(), frozenProgress);
        }
        return action;
    }

    public static void startBrand(WeaponSkillAnimPayload payload) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return;
        ensureLevel(mc.level);
        // Before the impact that follows in the same tick, so the hit can find the cut it belongs to.
        if (mc.player != null && payload.casterEntityId() == mc.player.getId()) LavaKatanaHands.startSkill(BRAND);
        com.stardew.craft.client.weapon.firstperson.ThirdPersonBlade.skill(payload.casterEntityId(), "lava_katana", BRAND);
        playRelease(new Vec3(payload.originX(), payload.originY() + 1, payload.originZ()), true);
    }

    public static void startReverb(WeaponSkillAnimPayload payload) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return;
        ensureLevel(mc.level);
        if (mc.player != null && payload.casterEntityId() == mc.player.getId()) LavaKatanaHands.startSkill(REVERB);
        com.stardew.craft.client.weapon.firstperson.ThirdPersonBlade.skill(payload.casterEntityId(), "lava_katana", REVERB);
    }

    @SubscribeEvent
    public static void tick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        ensureLevel(mc.level);
        if (mc.level == null || mc.player == null || mc.isPaused()) return;
        long now = mc.level.getGameTime();
        SWING_SOUNDS.entrySet().removeIf(entry -> now - entry.getValue() > 20);
        IMPACT_SOUNDS.entrySet().removeIf(entry -> mc.level.getEntity(entry.getKey()) == null);
        for (var player : mc.level.players()) {
            if (player.distanceToSqr(mc.player) > RANGE_SQR) continue;
            Action action = action(player, 1);
            if (action == null || !SWING.equals(action.skillId())) continue;
            if (!Long.valueOf(action.startTick()).equals(SWING_SOUNDS.get(player.getId()))) {
                SWING_SOUNDS.put(player.getId(), action.startTick());
                playRelease(player.position().add(0, 1, 0), false);
            }
        }
    }

    public static void impact(LavaKatanaImpactPayload payload) {
        if (payload.finisher() || payload.burn()) {
            LavaKatanaReverbVisuals.burst(payload);
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null) return;
        ensureLevel(mc.level);
        Vec3 point = new Vec3(payload.x(), payload.y(), payload.z());
        if (mc.player.distanceToSqr(point) > RANGE_SQR) return;
        com.stardew.craft.client.weapon.firstperson.ThirdPersonBlade.hit(payload.casterId());
        boolean firstSound = !Long.valueOf(payload.gameTick()).equals(IMPACT_SOUNDS.get(payload.casterId()));
        IMPACT_SOUNDS.put(payload.casterId(), payload.gameTick());
        boolean own = payload.casterId() == mc.player.getId();
        // The server settles the hit at the click; the effects wait for the blade to get there.
        float delay = own ? LavaKatanaHands.contactDelay() : payload.brand() ? LavaKatanaHands.skillContact(BRAND) : 0;
        if (own) LavaKatanaHands.hitStop(payload.critical());
        if (firstSound) {
            mc.level.playLocalSound(point.x, point.y, point.z,
                    payload.brand() ? SoundEvents.ANVIL_LAND
                            : payload.critical() ? SoundEvents.PLAYER_ATTACK_CRIT : SoundEvents.TRIDENT_HIT,
                    SoundSource.PLAYERS, payload.brand() ? 0.45f : 0.48f,
                    payload.critical() ? 0.82f : 1.3f, false);
            mc.level.playLocalSound(point.x, point.y, point.z, SoundEvents.LAVA_POP,
                    SoundSource.PLAYERS, payload.brand() ? 0.65f : 0.32f, 0.85f, false);
        }
        if (firstSound && payload.casterId() == mc.player.getId()) {
            Action current = action(mc.player, com.stardew.craft.port.net.minecraft.client.DeltaTracker.client().getGameTimeDeltaPartialTick(false));
            if (current != null && (payload.brand() == BRAND.equals(current.skillId()))
                    && Math.abs(payload.gameTick() - current.startTick()) <= 2) {
                frozenStart = current.startTick();
                frozenSkill = current.skillId();
                frozenProgress = current.progress();
                freezeUntil = Util.getMillis() + (payload.critical() || payload.brand() ? 45 : 22);
                CameraShakeState.kick(payload.brand() ? 0.16f : payload.critical() ? 0.12f : 0.055f,
                        2, payload.brand() ? 0.8f : 0.25f);
            }
        }
        double now = (mc.level.getGameTime() + com.stardew.craft.port.net.minecraft.client.DeltaTracker.client().getGameTimeDeltaPartialTick(false)) * 50.0;
        if (payload.brand()) LavaKatanaMarkRenderer.carve(payload.targetId(), now + delay);
        if (!Config.ENABLE_WEAPON_SPECIAL_EFFECTS.get()) return;
        // The burst flares along the cut: the local player's own cut as it crossed the screen,
        // otherwise a forehand diagonal.
        var camera = mc.gameRenderer.getMainCamera();
        Vector3f right = new Vector3f(camera.getLeftVector()).negate(), up = new Vector3f(camera.getUpVector());
        Vector2f screen = payload.casterId() == mc.player.getId() ? LavaKatanaHands.cutOnScreen() : null;
        if (screen == null) screen = new Vector2f(-0.8f, -0.6f);
        Vector3f cut = right.mul(screen.x).add(up.mul(screen.y)).normalize();
        boolean reverb = mc.level.getEntity(payload.casterId()) instanceof net.minecraft.world.entity.player.Player caster
                && LavaKatanaReverbClientState.isActive(caster);
        LavaHitBurst.spawn(point, now + delay,
                payload.brand() ? 1.3f : payload.critical() ? 1.15f : reverb ? 1.1f : 1.0f, cut,
                payload.gameTick() * 31 + payload.targetId(), own, payload.critical() || payload.brand());
        if (payload.brand() && mc.level.getEntity(payload.casterId()) instanceof LivingEntity caster) {
            org.joml.Vector3f tip = own && LavaKatanaHands.drawsHand() ? LavaKatanaHands.tipAtContact() : null;
            LavaBrandLine.spawn(point, swordHand(caster), tip, now + delay);
        }
    }

    /** Roughly where a caster's blade tip is at the end of a forehand cut. */
    private static Vec3 swordHand(LivingEntity caster) {
        Vec3 look = caster.getLookAngle();
        Vec3 side = look.cross(new Vec3(0, 1, 0));
        if (side.lengthSqr() < 1.0E-6) side = new Vec3(1, 0, 0);
        side = side.normalize().scale(caster.getMainArm() == net.minecraft.world.entity.HumanoidArm.RIGHT ? 0.35 : -0.35);
        return caster.getEyePosition().add(look.scale(0.9)).add(side).add(0, -0.3, 0);
    }

    private static void playRelease(Vec3 position, boolean brand) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null || mc.player.distanceToSqr(position) > RANGE_SQR) return;
        mc.level.playLocalSound(position.x, position.y, position.z,
                SoundEvents.FIRECHARGE_USE,
                SoundSource.PLAYERS, brand ? 0.6f : 0.16f, brand ? 1.25f : 1.75f, false);
    }

    @SubscribeEvent
    public static void render(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_PARTICLES) return;
        Minecraft mc = Minecraft.getInstance();
        ensureLevel(mc.level);
        if (mc.level == null || !Config.ENABLE_WEAPON_SPECIAL_EFFECTS.get()) return;
        LavaKatanaMarkRenderer.onRenderLevel(event);
        // The pose stack holds the view rotation only; bursts place themselves relative to the eye.
        double now = (mc.level.getGameTime() + event.getPartialTick()) * 50.0;
        var buffers = mc.renderBuffers().bufferSource();
        LavaDetonation.renderWorld(event.getPoseStack(), buffers, event.getCamera(), now);
        LavaBrandLine.renderWorld(event.getPoseStack(), buffers, event.getCamera(), now);
        LavaHitBurst.renderWorld(event.getPoseStack(), buffers, event.getCamera(), now, LavaKatanaHands.drawsHand());
    }

    private static void ensureLevel(@Nullable ClientLevel level) {
        if (activeLevel == level) return;
        LavaHitBurst.clear();
        LavaBrandLine.clear();
        LavaDetonation.clear();
        SWING_SOUNDS.clear();
        IMPACT_SOUNDS.clear();
        freezeUntil = 0;
        frozenSkill = null;
        activeLevel = level;
    }
}
