package com.stardew.craft.client.weapon;

import com.stardew.craft.Config;
import com.stardew.craft.StardewCraft;
import com.stardew.craft.client.weapon.firstperson.BrokenTridentHands;
import com.stardew.craft.client.weapon.firstperson.ThirdPersonBlade;
import com.stardew.craft.client.weapon.glow.TridentHitBurst;
import com.stardew.craft.client.weapon.glow.TridentSkillFx;
import com.stardew.craft.combat.network.MeleeImpactPayload;
import com.stardew.craft.combat.network.TidePhasePayload;
import com.stardew.craft.combat.network.WeaponSkillAnimPayload;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector2f;
import org.joml.Vector3f;

/**
 * Hits and skills of the broken trident. Presentation only: the server decides every hit, the catch,
 * the pull and its strength. Hits are {@link TridentHitBurst}; the fish, the line, the streaks and the
 * drops are {@link TridentSkillFx}.
 */
@EventBusSubscriber(modid = StardewCraft.MODID, value = Dist.CLIENT)
public final class BrokenTridentVisuals {
    @Nullable private static ClientLevel activeLevel;
    private static int stabCount;
    private static double stabRunAt = Double.NEGATIVE_INFINITY;

    private BrokenTridentVisuals() {}

    private static double now(Minecraft mc) {
        return mc.level == null ? 0 : (mc.level.getGameTime() + mc.getTimer().getGameTimeDeltaPartialTick(false)) * 50.0;
    }

    /** A skill animation of the trident arrived for {@code payload}'s caster. */
    public static void start(WeaponSkillAnimPayload payload) {
        var mc = Minecraft.getInstance();
        ensureLevel(mc.level);
        if (mc.level == null || mc.player == null) return;
        ThirdPersonBlade.skill(payload.casterEntityId(), payload.weaponId(), payload.skillId());
        boolean own = payload.casterEntityId() == mc.player.getId();
        if (own) BrokenTridentHands.skill(payload.skillId());
        Vec3 p = new Vec3(payload.originX(), payload.originY() + 1, payload.originZ());
        if (mc.player.distanceToSqr(p) > 48 * 48) return;
        double now = now(mc);
        if (MeleeWeaponVisuals.TIDE_READY.equals(payload.skillId())) {
            stabCount = 0;
            stabRunAt = now;
            if (own && Config.ENABLE_WEAPON_SPECIAL_EFFECTS.getAsBoolean()) TridentSkillFx.ready(now);
        } else if (MeleeWeaponVisuals.TIDE_REEL.equals(payload.skillId())) {
            // A quick thrust; with a catch on the fork the fish goes first.
            mc.level.playLocalSound(p.x, p.y, p.z, SoundEvents.TRIDENT_THROW.value(), SoundSource.PLAYERS, 0.4f, 1.3f, false);
            if (own && Config.ENABLE_WEAPON_SPECIAL_EFFECTS.getAsBoolean()) TridentSkillFx.reelCast(now);
        }
    }

    /** The reel pulled its target (sent to everyone near either end). */
    public static void reel(TidePhasePayload p) {
        var mc = Minecraft.getInstance();
        ensureLevel(mc.level);
        if (mc.level == null || mc.player == null || !Config.ENABLE_WEAPON_SPECIAL_EFFECTS.getAsBoolean()) return;
        TridentSkillFx.reelPull(p.casterId(), p.from(), p.empowered(), now(mc));
    }

    /** A confirmed hit of the trident: a basic thrust or swing, a stab of the fish catch, or the reel's hook. */
    static void impact(MeleeImpactPayload payload, Vec3 point, boolean first) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null) return;
        ensureLevel(mc.level);
        ThirdPersonBlade.hit(payload.casterId());
        boolean stab = payload.kind() == MeleeImpactPayload.Kind.TIDE_STAB, reel = payload.kind() == MeleeImpactPayload.Kind.TIDE_REEL;
        String clip = stab ? BrokenTridentHands.STAB_CLIP : reel ? BrokenTridentHands.REEL_CLIP : "";
        boolean own = payload.casterId() == mc.player.getId();
        BrokenTridentHands.Contact contact = own ? BrokenTridentHands.contact(clip, payload.critical()) : null;
        double now = now(mc), at = now + (contact == null ? 0 : contact.delay());
        int strike = 0;
        if (stab) {
            if (now - stabRunAt > 900) {
                stabCount = 0;
                stabRunAt = now;
            }
            strike = contact != null && contact.strike() >= 0 ? contact.strike() : Math.min(2, stabCount);
            stabCount++;
        }
        if (first) sounds(mc, payload, point, stab, reel, strike);
        if (!Config.ENABLE_WEAPON_SPECIAL_EFFECTS.getAsBoolean()) return;
        var camera = mc.gameRenderer.getMainCamera();
        Vector3f right = new Vector3f(camera.getLeftVector()).negate(), up = new Vector3f(camera.getUpVector());
        Vector2f screen = contact != null ? contact.screen() : new Vector2f(-0.3f, -0.95f);
        Vector3f cut = right.mul(screen.x).add(up.mul(screen.y)).normalize();
        // Thrusts: the spear, the catch's stabs and the reel; the scoop and the slap rake.
        boolean thrust = stab || reel || contact == null || "spear".equals(contact.clip());
        boolean big = reel || stab && strike >= 2;
        TridentHitBurst.spawn(point, at, cut, payload.gameTick() * 31 + payload.targetId(), own, payload.critical(), big, thrust);
        Entity target = mc.level.getEntity(payload.targetId());
        if (target == null) return;
        if (stab && own) TridentSkillFx.stab(target, point, at);
        if (reel) TridentSkillFx.reelHit(payload.casterId(), target, at, own);
    }

    private static void sounds(Minecraft mc, MeleeImpactPayload payload, Vec3 point, boolean stab, boolean reel, int strike) {
        var level = mc.level;
        if (stab) {
            // Each stab a small splash, a step higher each time.
            level.playLocalSound(point.x, point.y, point.z, SoundEvents.FISHING_BOBBER_SPLASH, SoundSource.PLAYERS, 0.3f,
                    1.0f + 0.15f * strike, false);
            level.playLocalSound(point.x, point.y, point.z, SoundEvents.TRIDENT_HIT, SoundSource.PLAYERS, 0.25f, 1.5f, false);
        } else if (reel) {
            level.playLocalSound(point.x, point.y, point.z, SoundEvents.TRIDENT_HIT, SoundSource.PLAYERS, 0.6f, 1.0f, false);
        } else {
            level.playLocalSound(point.x, point.y, point.z, SoundEvents.TRIDENT_HIT, SoundSource.PLAYERS, 0.3f, 1.35f, false);
            level.playLocalSound(point.x, point.y, point.z, SoundEvents.GENERIC_SPLASH, SoundSource.PLAYERS, 0.15f, 1.7f, false);
            if (payload.critical()) level.playLocalSound(point.x, point.y, point.z, SoundEvents.PLAYER_ATTACK_CRIT,
                    SoundSource.PLAYERS, 0.25f, 1.3f, false);
        }
    }

    @SubscribeEvent
    public static void render(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_PARTICLES) return;
        Minecraft mc = Minecraft.getInstance();
        ensureLevel(mc.level);
        if (mc.level == null || !Config.ENABLE_WEAPON_SPECIAL_EFFECTS.getAsBoolean()) return;
        float partial = event.getPartialTick().getGameTimeDeltaPartialTick(false);
        double now = (mc.level.getGameTime() + partial) * 50.0;
        var buffers = mc.renderBuffers().bufferSource();
        TridentSkillFx.render(event.getPoseStack(), buffers, event.getCamera(), mc.level, now, partial);
        TridentHitBurst.renderWorld(event.getPoseStack(), buffers, event.getCamera(), now, BrokenTridentHands.drawsHand());
    }

    private static void ensureLevel(@Nullable ClientLevel level) {
        if (activeLevel == level) return;
        activeLevel = level;
        TridentSkillFx.clear();
        TridentHitBurst.clear();
    }
}
