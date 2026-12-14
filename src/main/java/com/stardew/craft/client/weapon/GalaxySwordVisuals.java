package com.stardew.craft.client.weapon;

import com.stardew.craft.Config;
import com.stardew.craft.StardewCraft;
import com.stardew.craft.client.weapon.firstperson.GalaxySwordHands;
import com.stardew.craft.client.weapon.firstperson.ThirdPersonBlade;
import com.stardew.craft.client.weapon.glow.GalaxyHitBurst;
import com.stardew.craft.client.weapon.glow.GalaxyShockPost;
import com.stardew.craft.client.weapon.glow.GalaxySwordSkillFx;
import com.stardew.craft.combat.network.MeleeImpactPayload;
import com.stardew.craft.combat.network.WeaponSkillAnimPayload;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import com.stardew.craft.port.net.neoforged.fml.common.EventBusSubscriber;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector2f;
import org.joml.Vector3f;

/**
 * Hits and skills of the galaxy sword. Presentation only: the server decides every hit, the dash
 * and when the stars strike. Hits are eclipses ({@link GalaxyHitBurst}); the star-rail and the
 * judgement are drawn by {@link GalaxySwordSkillFx}, timed from the cast.
 */
@EventBusSubscriber(modid = StardewCraft.MODID, value = Dist.CLIENT)
public final class GalaxySwordVisuals {
    @Nullable private static ClientLevel activeLevel;

    private GalaxySwordVisuals() {}

    /** A skill of the sword began for {@code payload}'s caster. */
    public static void start(WeaponSkillAnimPayload payload) {
        var mc = Minecraft.getInstance();
        ensureLevel(mc.level);
        if (mc.level == null || mc.player == null) return;
        ThirdPersonBlade.skill(payload.casterEntityId(), payload.weaponId(), payload.skillId());
        if (payload.casterEntityId() == mc.player.getId()) GalaxySwordHands.skill(payload.skillId());
        Vec3 p = new Vec3(payload.originX(), payload.originY() + 1, payload.originZ());
        if (mc.player.distanceToSqr(p) > 48 * 48) return;
        boolean rail = MeleeWeaponVisuals.GALAXY_RIFT.equals(payload.skillId());
        var level = mc.level;
        if (rail) {
            // A heavy rush of air and a low tear as the night opens behind.
            level.playLocalSound(p.x, p.y, p.z, SoundEvents.TRIDENT_RIPTIDE_3, SoundSource.PLAYERS, 0.9f, 0.7f, false);
            level.playLocalSound(p.x, p.y, p.z, SoundEvents.FIRECHARGE_USE /* PORT(1.20.1): no breeze sounds before 1.20.5 */, SoundSource.PLAYERS, 0.7f, 0.55f, false);
            level.playLocalSound(p.x, p.y, p.z, SoundEvents.PLAYER_ATTACK_SWEEP, SoundSource.PLAYERS, 0.5f, 0.5f, false);
        } else {
            // The blade splits the sky: a deep boom and the rift grinding open.
            level.playLocalSound(p.x, p.y, p.z, SoundEvents.WARDEN_SONIC_BOOM, SoundSource.PLAYERS, 0.9f, 0.5f, false);
            level.playLocalSound(p.x, p.y, p.z, SoundEvents.END_PORTAL_SPAWN, SoundSource.PLAYERS, 0.45f, 0.6f, false);
            level.playLocalSound(p.x, p.y, p.z, SoundEvents.BEACON_ACTIVATE, SoundSource.PLAYERS, 0.8f, 0.5f, false);
        }
        if (!Config.ENABLE_WEAPON_SPECIAL_EFFECTS.get()) return;
        Entity caster = mc.level.getEntity(payload.casterEntityId());
        Vec3 eye = caster != null ? caster.getEyePosition() : p.add(0, 0.62, 0);
        double now = (mc.level.getGameTime() + com.stardew.craft.port.net.minecraft.client.DeltaTracker.client().getGameTimeDeltaPartialTick(false)) * 50.0;
        if (rail && caster != null) GalaxySwordSkillFx.rail(caster, eye, payload.yaw(), now);
        // The stars land on the server's strikes, so the judgement runs from the server's cast, not from when it was heard.
        else if (caster != null) GalaxySwordSkillFx.judgement(caster, eye, payload.yaw(), Math.min(now, payload.startGameTick() * 50.0),
                payload.seed());
    }

    /** A confirmed hit of the sword: a basic cut, the star-rail's or the judgement's. */
    static void impact(MeleeImpactPayload payload, Vec3 point) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null) return;
        ensureLevel(mc.level);
        ThirdPersonBlade.hit(payload.casterId());
        boolean skill = payload.kind() != MeleeImpactPayload.Kind.SWORD;
        String clip = payload.kind() == MeleeImpactPayload.Kind.GALAXY_RIFT ? GalaxySwordHands.RIFT_CLIP
                : payload.kind() == MeleeImpactPayload.Kind.GALAXY_JUDGEMENT ? GalaxySwordHands.JUDGEMENT_CLIP : "";
        boolean own = payload.casterId() == mc.player.getId();
        GalaxySwordHands.Contact contact = own ? GalaxySwordHands.contact(clip, payload.critical()) : null;
        double now = (mc.level.getGameTime() + com.stardew.craft.port.net.minecraft.client.DeltaTracker.client().getGameTimeDeltaPartialTick(false)) * 50.0;
        double at = now + (contact == null ? 0 : contact.delay());
        if (!Config.ENABLE_WEAPON_SPECIAL_EFFECTS.get()) return;
        // The eclipse lies along the blow as it crossed the screen; for others a forehand diagonal.
        var camera = mc.gameRenderer.getMainCamera();
        Vector3f right = new Vector3f(camera.getLeftVector()).negate(), up = new Vector3f(camera.getUpVector());
        Vector2f screen = contact != null ? contact.screen() : new Vector2f(-0.8f, -0.6f);
        Vector3f cut = right.mul(screen.x).add(up.mul(screen.y)).normalize();
        GalaxyHitBurst.spawn(point, at, cut, payload.gameTick() * 31 + payload.targetId(), own, payload.critical(), skill);
    }

    @SubscribeEvent
    public static void render(RenderLevelStageEvent event) {
        boolean shock = event.getStage() == RenderLevelStageEvent.Stage.AFTER_WEATHER;
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_PARTICLES && !shock) return;
        Minecraft mc = Minecraft.getInstance();
        ensureLevel(mc.level);
        if (mc.level == null || !Config.ENABLE_WEAPON_SPECIAL_EFFECTS.get()) return;
        float partial = event.getPartialTick();
        double now = (mc.level.getGameTime() + partial) * 50.0;
        if (shock) {
            if (Config.ENABLE_WEAPON_POST_EFFECTS.get()) GalaxyShockPost.render(event.getCamera(), new org.joml.Matrix4f(event.getPoseStack().last().pose()),
                    event.getProjectionMatrix(), GalaxySwordSkillFx.shocks(now));
            return;
        }
        var buffers = mc.renderBuffers().bufferSource();
        var camera = event.getCamera();
        GalaxySwordSkillFx.render(event.getPoseStack(), buffers, camera, mc.level, now);
        GalaxyHitBurst.renderWorld(event.getPoseStack(), buffers, camera, now, GalaxySwordHands.drawsHand());
    }

    private static void ensureLevel(@Nullable ClientLevel level) {
        if (activeLevel == level) return;
        activeLevel = level;
        GalaxySwordSkillFx.clear();
        GalaxyHitBurst.clear();
    }
}
