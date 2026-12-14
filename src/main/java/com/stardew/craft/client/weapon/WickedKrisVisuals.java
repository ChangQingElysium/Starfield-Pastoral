package com.stardew.craft.client.weapon;

import com.stardew.craft.Config;
import com.stardew.craft.StardewCraft;
import com.stardew.craft.client.weapon.firstperson.ThirdPersonBlade;
import com.stardew.craft.client.weapon.firstperson.WickedKrisHands;
import com.stardew.craft.client.weapon.glow.VenomHitBurst;
import com.stardew.craft.client.weapon.glow.VenomSkillFx;
import com.stardew.craft.combat.network.MeleeImpactPayload;
import com.stardew.craft.combat.network.WeaponSkillAnimPayload;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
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
 * Hits and skills of the wicked kris. Presentation only: the server decides who the ripple poisons,
 * where the nest sits, every poison tick and the burst. Hits are bites and venom
 * ({@link VenomHitBurst}); the ripple's rings and darting snakes, the nest's coil and the ring that
 * counts down its fuse, and the burst's striking snakes are {@link VenomSkillFx}'s.
 */
@EventBusSubscriber(modid = StardewCraft.MODID, value = Dist.CLIENT)
public final class WickedKrisVisuals {
    @Nullable private static ClientLevel activeLevel;

    private WickedKrisVisuals() {}

    static double now(Minecraft mc) {
        return mc.level == null ? 0 : (mc.level.getGameTime() + com.stardew.craft.port.net.minecraft.client.DeltaTracker.client().getGameTimeDeltaPartialTick(false)) * 50.0;
    }

    /** A skill's clip; the ripple spreads from the caster's feet. */
    public static void start(WeaponSkillAnimPayload payload) {
        var mc = Minecraft.getInstance();
        ensureLevel(mc.level);
        if (mc.level == null || mc.player == null) return;
        ThirdPersonBlade.skill(payload.casterEntityId(), payload.weaponId(), payload.skillId());
        if (payload.casterEntityId() == mc.player.getId()) WickedKrisHands.skill(payload.skillId());
        Vec3 from = new Vec3(payload.originX(), payload.originY(), payload.originZ());
        var caster = mc.level.getEntity(payload.casterEntityId());
        if (caster != null) from = caster.position();
        if (WickedKrisHands.RIPPLE.equals(payload.skillId()) && Config.ENABLE_WEAPON_SPECIAL_EFFECTS.get()
                && mc.player.distanceToSqr(from) < 48 * 48)
            VenomSkillFx.ripple(mc.level, payload.casterEntityId(), from, now(mc));
    }

    /** A confirmed hit: a blade hit, the ripple, a poison tick, the nest stab or its burst. */
    static void impact(MeleeImpactPayload payload, Vec3 point) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null) return;
        ensureLevel(mc.level);
        boolean own = payload.casterId() == mc.player.getId();
        double now = now(mc);
        var k = payload.kind();
        VenomHitBurst.Kind board = k == MeleeImpactPayload.Kind.VENOM_RIPPLE ? VenomHitBurst.Kind.RIPPLE
                : k == MeleeImpactPayload.Kind.VENOM_DOT ? VenomHitBurst.Kind.DOT
                : k == MeleeImpactPayload.Kind.VENOM_NEST ? VenomHitBurst.Kind.NEST
                : k == MeleeImpactPayload.Kind.VENOM_BURST ? VenomHitBurst.Kind.BURST : VenomHitBurst.Kind.CUT;
        WickedKrisHands.Contact contact = null;
        double at = now;
        if (board == VenomHitBurst.Kind.CUT) {
            ThirdPersonBlade.hit(payload.casterId());
            contact = own ? WickedKrisHands.contact("", payload.critical()) : null;
            at = now + (contact != null ? contact.delay() : 0);
        } else if (board == VenomHitBurst.Kind.NEST) {
            contact = own ? WickedKrisHands.contact(WickedKrisHands.NEST, payload.critical()) : null;
            at = now + (contact != null ? contact.delay() : 0);
        }
        if (!Config.ENABLE_WEAPON_SPECIAL_EFFECTS.get()) return;
        var target = mc.level.getEntity(payload.targetId());
        if (target != null) {
            if (board == VenomHitBurst.Kind.RIPPLE) at = now + VenomSkillFx.rippleHit(mc.level, payload.casterId(), target, now);
            else if (board == VenomHitBurst.Kind.NEST) VenomSkillFx.nest(mc.level, payload.casterId(), target, at);
            else if (board == VenomHitBurst.Kind.BURST) VenomSkillFx.burstHit(mc.level, payload.casterId(), target, now);
        }
        var camera = mc.gameRenderer.getMainCamera();
        Vector3f right = new Vector3f(camera.getLeftVector()).negate(), up = new Vector3f(camera.getUpVector());
        Vector2f screen = contact != null ? contact.screen() : new Vector2f(-0.8f, 0.6f);
        Vector3f cut = right.mul(screen.x).add(up.mul(screen.y)).normalize();
        VenomHitBurst.spawn(point, at, cut, payload.gameTick() * 31 + payload.targetId() + board.ordinal() * 7,
                own && board == VenomHitBurst.Kind.CUT, payload.critical(), board);
    }

    @SubscribeEvent
    public static void render(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_PARTICLES) return;
        Minecraft mc = Minecraft.getInstance();
        ensureLevel(mc.level);
        if (mc.level == null || !Config.ENABLE_WEAPON_SPECIAL_EFFECTS.get()) return;
        float partial = event.getPartialTick();
        double now = (mc.level.getGameTime() + partial) * 50.0;
        // Targets the local player has poisoned drip venom (the server tells only the owner)
        if (WickedKrisPoisonClientState.trackedTargetCount() > 0) {
            int n = 0;
            for (var entity : mc.level.entitiesForRendering()) {
                if (!(entity instanceof LivingEntity target) || !target.isAlive()) continue;
                if (WickedKrisPoisonClientState.visualStatus(target.getUUID(), mc.level.getGameTime()) == null) continue;
                VenomSkillFx.poisoned(target, now, partial);
                if (++n >= 32) break;
            }
        }
        var buffers = mc.renderBuffers().bufferSource();
        var camera = event.getCamera();
        VenomSkillFx.render(event.getPoseStack(), buffers, camera, mc.level, now, partial);
        VenomHitBurst.renderWorld(event.getPoseStack(), buffers, camera, now, WickedKrisHands.drawsHand());
    }

    private static void ensureLevel(@Nullable ClientLevel level) {
        if (activeLevel == level) return;
        activeLevel = level;
        VenomSkillFx.clear();
        VenomHitBurst.clear();
    }
}
