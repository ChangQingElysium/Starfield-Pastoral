package com.stardew.craft.client.weapon;

import com.stardew.craft.Config;
import com.stardew.craft.StardewCraft;
import com.stardew.craft.client.weapon.firstperson.GalaxyDaggerHands;
import com.stardew.craft.client.weapon.firstperson.GalaxyDaggerSkillHud;
import com.stardew.craft.client.weapon.firstperson.ThirdPersonBlade;
import com.stardew.craft.client.weapon.glow.GalaxyDaggerHitBurst;
import com.stardew.craft.client.weapon.glow.GalaxyDaggerSkillFx;
import com.stardew.craft.combat.network.GalaxyPhasePayload;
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
 * Hits and skills of the galaxy dagger. Presentation only: the server decides every hit, the mark
 * and the leap. Hits are star bursts ({@link GalaxyDaggerHitBurst}); the star nails, the star mark
 * and the star leap are drawn by {@link GalaxyDaggerSkillFx}.
 */
@EventBusSubscriber(modid = StardewCraft.MODID, value = Dist.CLIENT)
public final class GalaxyDaggerVisuals {
    @Nullable private static ClientLevel activeLevel;

    private GalaxyDaggerVisuals() {}

    private static double now(Minecraft mc) {
        return mc.level == null ? 0 : (mc.level.getGameTime() + com.stardew.craft.port.net.minecraft.client.DeltaTracker.client().getGameTimeDeltaPartialTick(false)) * 50.0;
    }

    /** A skill animation of the dagger arrived for {@code payload}'s caster. */
    public static void start(WeaponSkillAnimPayload payload) {
        var mc = Minecraft.getInstance();
        ensureLevel(mc.level);
        if (mc.level == null || mc.player == null) return;
        ThirdPersonBlade.skill(payload.casterEntityId(), payload.weaponId(), payload.skillId());
        if (payload.casterEntityId() == mc.player.getId()) GalaxyDaggerHands.skill(payload.skillId());
        Vec3 p = new Vec3(payload.originX(), payload.originY() + 1, payload.originZ());
        if (mc.player.distanceToSqr(p) > 48 * 48) return;
        if (MeleeWeaponVisuals.GALAXY_STAB.equals(payload.skillId())) {
            // A thin, quick thrust and a glassy tick as the nail goes in.
            mc.level.playLocalSound(p.x, p.y, p.z, SoundEvents.PLAYER_ATTACK_SWEEP, SoundSource.PLAYERS, 0.3f, 1.65f, false);
            mc.level.playLocalSound(p.x, p.y, p.z, SoundEvents.AMETHYST_BLOCK_HIT, SoundSource.PLAYERS, 0.45f, 1.5f, false);
        } else if (MeleeWeaponVisuals.GALAXY_READY.equals(payload.skillId())) {
            mc.level.playLocalSound(p.x, p.y, p.z, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 0.5f, 1.4f, false);
        }
    }

    /** The star leap moved its caster from {@code from} to {@code to}. */
    public static void leap(GalaxyPhasePayload payload) {
        var mc = Minecraft.getInstance();
        ensureLevel(mc.level);
        if (mc.level == null || mc.player == null) return;
        double now = now(mc);
        if (payload.casterId() == mc.player.getId()) GalaxyDaggerSkillHud.leap(now);
        if (!Config.ENABLE_WEAPON_SPECIAL_EFFECTS.get()) return;
        GalaxyDaggerSkillFx.leap(payload.casterId(), payload.from(), payload.to(), now);
    }

    /** A confirmed hit of the dagger: a basic stab, a stab of the thrust, or the leap's. */
    static void impact(MeleeImpactPayload payload, Vec3 point) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null) return;
        ensureLevel(mc.level);
        ThirdPersonBlade.hit(payload.casterId());
        boolean stab = payload.kind() == MeleeImpactPayload.Kind.GALAXY_STAB, leap = payload.kind() == MeleeImpactPayload.Kind.GALAXY_LEAP;
        String clip = stab ? GalaxyDaggerHands.STAB_CLIP : leap ? GalaxyDaggerHands.LEAP_CLIP : "";
        boolean own = payload.casterId() == mc.player.getId();
        GalaxyDaggerHands.Contact contact = own ? GalaxyDaggerHands.contact(clip, payload.critical()) : null;
        double now = now(mc), at = now + (contact == null ? 0 : contact.delay());
        if (!Config.ENABLE_WEAPON_SPECIAL_EFFECTS.get()) return;
        Entity target = mc.level.getEntity(payload.targetId());
        int strike = 0;
        if (stab && target != null) strike = GalaxyDaggerSkillFx.stabCount(payload.casterId(), target.getId(), at);
        if (stab && contact != null && contact.strike() >= 0) strike = contact.strike();
        var camera = mc.gameRenderer.getMainCamera();
        Vector3f right = new Vector3f(camera.getLeftVector()).negate(), up = new Vector3f(camera.getUpVector());
        Vector2f screen = contact != null ? contact.screen() : new Vector2f(-0.3f, -0.95f);
        Vector3f cut = right.mul(screen.x).add(up.mul(screen.y)).normalize();
        boolean big = leap || stab && strike >= 2;
        GalaxyDaggerHitBurst.spawn(point, at, cut, payload.gameTick() * 31 + payload.targetId(), own, payload.critical(), big,
                stab && strike < 2);
        if (target == null) return;
        if (stab) GalaxyDaggerSkillFx.stab(payload.casterId(), target, mc.level.getEntity(payload.casterId()), at);
        else if (leap) GalaxyDaggerSkillFx.leapHit(payload.casterId(), target, point, now);
    }

    @SubscribeEvent
    public static void render(RenderLevelStageEvent event) {
        boolean post = event.getStage() == RenderLevelStageEvent.Stage.AFTER_WEATHER;
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_PARTICLES && !post) return;
        Minecraft mc = Minecraft.getInstance();
        ensureLevel(mc.level);
        if (mc.level == null || !Config.ENABLE_WEAPON_SPECIAL_EFFECTS.get()) return;
        double now = (mc.level.getGameTime() + event.getPartialTick()) * 50.0;
        if (post) {
            GalaxyDaggerSkillFx.renderPost(event.getCamera(), new org.joml.Matrix4f(event.getPoseStack().last().pose()), event.getProjectionMatrix(), now);
            return;
        }
        var buffers = mc.renderBuffers().bufferSource();
        GalaxyDaggerSkillFx.render(event.getPoseStack(), buffers, event.getCamera(), mc.level, now);
        GalaxyDaggerHitBurst.renderWorld(event.getPoseStack(), buffers, event.getCamera(), now, GalaxyDaggerHands.drawsHand());
    }

    private static void ensureLevel(@Nullable ClientLevel level) {
        if (activeLevel == level) return;
        activeLevel = level;
        GalaxyDaggerSkillFx.clear();
        GalaxyDaggerHitBurst.clear();
    }
}
