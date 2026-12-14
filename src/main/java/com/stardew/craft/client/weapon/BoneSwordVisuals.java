package com.stardew.craft.client.weapon;

import com.stardew.craft.Config;
import com.stardew.craft.StardewCraft;
import com.stardew.craft.client.weapon.firstperson.BoneSwordHands;
import com.stardew.craft.client.weapon.firstperson.ThirdPersonBlade;
import com.stardew.craft.client.weapon.glow.BoneHitBurst;
import com.stardew.craft.client.weapon.glow.BoneShackleFx;
import com.stardew.craft.combat.network.BoneFractureTracePayload;
import com.stardew.craft.combat.network.MeleeImpactPayload;
import com.stardew.craft.combat.network.WeaponSkillAnimPayload;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import com.stardew.craft.port.net.neoforged.fml.common.EventBusSubscriber;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector2f;
import org.joml.Vector3f;

/**
 * Hits and bone fracture of the bone sword. Presentation only: the server owns the target, the damage and the
 * weakening, and says how long it holds. The swing is {@link BoneSwordHands}'; hits and the shatter are
 * {@link BoneHitBurst}'s; the shackle locked round the target's feet is {@link BoneShackleFx}'s.
 */
@EventBusSubscriber(modid = StardewCraft.MODID, value = Dist.CLIENT)
public final class BoneSwordVisuals {
    @Nullable private static ClientLevel activeLevel;

    private BoneSwordVisuals() {}

    static double now(Minecraft mc) {
        return mc.level == null ? 0 : (mc.level.getGameTime() + com.stardew.craft.port.net.minecraft.client.DeltaTracker.client().getGameTimeDeltaPartialTick(false)) * 50.0;
    }

    /** Bone fracture began: the swing, and its whip through the air. */
    public static void start(WeaponSkillAnimPayload payload) {
        var mc = Minecraft.getInstance();
        ensureLevel(mc.level);
        if (mc.level == null || mc.player == null || !BoneSwordHands.isSkillId(payload.skillId())) return;
        ThirdPersonBlade.skill(payload.casterEntityId(), payload.weaponId(), payload.skillId());
        if (payload.casterEntityId() == mc.player.getId()) BoneSwordHands.skill(payload.skillId());
        mc.level.playLocalSound(payload.originX(), payload.originY() + 0.8, payload.originZ(), SoundEvents.PLAYER_ATTACK_SWEEP,
                SoundSource.PLAYERS, 0.4f, 1.2f, false);
    }

    /** The server's word that the fracture holds on a target, or that it is over. */
    public static void trace(BoneFractureTracePayload p) {
        var mc = Minecraft.getInstance();
        ensureLevel(mc.level);
        if (mc.level == null || mc.player == null || !Config.ENABLE_WEAPON_SPECIAL_EFFECTS.get()) return;
        double now = now(mc);
        if (p.remaining() <= 0) {
            BoneShackleFx.release(p.target(), now);
            return;
        }
        if (!(mc.level.getEntity(p.target()) instanceof LivingEntity target) || !target.isAlive()
                || target.distanceToSqr(mc.player) > 32 * 32) return;
        // The local player's own fracture lands at its contact frame: clap the shackle shut then
        double start = now + (target.distanceToSqr(mc.player) < 7 * 7 ? BoneSwordHands.fractureDelay() : 0);
        BoneShackleFx.hold(target, start, now + Math.min(80, p.remaining()) * 50.0, now);
    }

    /** A confirmed hit: a blade hit, or the fracture's bite. */
    static void impact(MeleeImpactPayload payload, Vec3 point) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null) return;
        ensureLevel(mc.level);
        boolean own = payload.casterId() == mc.player.getId();
        boolean skill = payload.kind() == MeleeImpactPayload.Kind.BONE_FRACTURE;
        double now = now(mc);
        ThirdPersonBlade.hit(payload.casterId());
        BoneSwordHands.Contact contact = own ? BoneSwordHands.contact(skill ? BoneSwordHands.FRACTURE : "", payload.critical()) : null;
        double at = now + (contact != null ? contact.delay() : 0);
        if (!Config.ENABLE_WEAPON_SPECIAL_EFFECTS.get()) return;
        var camera = mc.gameRenderer.getMainCamera();
        Vector3f right = new Vector3f(camera.getLeftVector()).negate(), up = new Vector3f(camera.getUpVector());
        Vector2f screen = contact != null ? contact.screen() : new Vector2f(0.75f, -0.66f);
        Vector3f cut = right.mul(screen.x).add(up.mul(screen.y)).normalize();
        BoneHitBurst.spawn(point, at, cut, payload.gameTick() * 31 + payload.targetId() + (skill ? 7 : 0),
                own && !skill, payload.critical(), skill ? BoneHitBurst.Kind.SHATTER : BoneHitBurst.Kind.CUT);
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
        var camera = event.getCamera();
        BoneShackleFx.render(event.getPoseStack(), buffers, camera, mc.level, partial, now);
        BoneHitBurst.renderWorld(event.getPoseStack(), buffers, camera, now, BoneSwordHands.drawsHand());
    }

    private static void ensureLevel(@Nullable ClientLevel level) {
        if (activeLevel == level) return;
        activeLevel = level;
        BoneShackleFx.clear();
        BoneHitBurst.clear();
    }
}
