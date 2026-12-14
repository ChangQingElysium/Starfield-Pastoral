package com.stardew.craft.client.weapon;

import com.stardew.craft.Config;
import com.stardew.craft.StardewCraft;
import com.stardew.craft.client.weapon.firstperson.ForestSwordHands;
import com.stardew.craft.client.weapon.firstperson.ThirdPersonBlade;
import com.stardew.craft.client.weapon.glow.ForestHitBurst;
import com.stardew.craft.client.weapon.glow.ForestSkillFx;
import com.stardew.craft.combat.network.MeleeImpactPayload;
import com.stardew.craft.combat.network.WeaponSkillAnimPayload;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import com.stardew.craft.port.net.neoforged.fml.common.EventBusSubscriber;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector2f;
import org.joml.Vector3f;

/**
 * Hits and the blessing of the forest sword. Presentation only: the server decides every hit, every
 * heal and when the blessing ends. Hits throw leaves ({@link ForestHitBurst}); the blessing's leaves
 * are {@link ForestSkillFx}'s. {@link GroveWeaponVisuals} still sorts the blessing's packets.
 */
@EventBusSubscriber(modid = StardewCraft.MODID, value = Dist.CLIENT)
public final class ForestSwordVisuals {
    @Nullable private static ClientLevel activeLevel;

    private ForestSwordVisuals() {}

    static double now(Minecraft mc) {
        return mc.level == null ? 0 : (mc.level.getGameTime() + com.stardew.craft.port.net.minecraft.client.DeltaTracker.client().getGameTimeDeltaPartialTick(false)) * 50.0;
    }

    /** The blessing's ready (the clip starts) or its release (the cut). */
    public static void start(WeaponSkillAnimPayload payload) {
        var mc = Minecraft.getInstance();
        ensureLevel(mc.level);
        if (mc.level == null || mc.player == null) return;
        ThirdPersonBlade.skill(payload.casterEntityId(), payload.weaponId(), payload.skillId());
        if (payload.casterEntityId() == mc.player.getId()) ForestSwordHands.skill(payload.skillId());
        Vec3 p = new Vec3(payload.originX(), payload.originY() + 1, payload.originZ());
        if (mc.player.distanceToSqr(p) > 48 * 48 || !ForestSwordHands.BLESS.equals(payload.skillId())) return;
        // The cut: a lash through leaves.
        mc.level.playLocalSound(p.x, p.y, p.z, SoundEvents.PLAYER_ATTACK_SWEEP, SoundSource.PLAYERS, 0.35f, 1.15f, false);
        mc.level.playLocalSound(p.x, p.y, p.z, SoundEvents.AZALEA_LEAVES_HIT, SoundSource.PLAYERS, 0.6f, 0.9f, false);
    }

    /** The blessing began, healed or ended, as {@link GroveWeaponVisuals} has sorted it. */
    static void blessing(int caster, long castTick, ForestBlessingPhase phase, boolean empowered, int durationTicks) {
        var mc = Minecraft.getInstance();
        ensureLevel(mc.level);
        if (mc.level == null) return;
        double now = now(mc);
        switch (phase) {
            case START -> ForestSkillFx.start(caster, castTick, empowered, durationTicks * 50.0, now);
            case HEAL -> ForestSkillFx.heal(caster, empowered, now);
            case END -> ForestSkillFx.end(caster, castTick, now);
        }
    }

    enum ForestBlessingPhase { START, HEAL, END }

    /** A confirmed hit of the sword: a basic cut or the blessing's. */
    static void impact(MeleeImpactPayload payload, Vec3 point) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null) return;
        ensureLevel(mc.level);
        ThirdPersonBlade.hit(payload.casterId());
        boolean own = payload.casterId() == mc.player.getId();
        boolean basic = payload.kind() == MeleeImpactPayload.Kind.SWORD;
        ForestSwordHands.Contact contact = own
                ? ForestSwordHands.contact(basic ? "" : ForestSwordHands.BLESS_CLIP, payload.critical() || !basic) : null;
        boolean big = !basic || contact != null && "fall".equals(contact.clip());
        double at = now(mc) + (contact == null ? 0 : contact.delay());
        if (!Config.ENABLE_WEAPON_SPECIAL_EFFECTS.get()) return;
        var camera = mc.gameRenderer.getMainCamera();
        Vector3f right = new Vector3f(camera.getLeftVector()).negate(), up = new Vector3f(camera.getUpVector());
        Vector2f screen = contact != null ? contact.screen() : new Vector2f(-0.8f, -0.6f);
        Vector3f cut = right.mul(screen.x).add(up.mul(screen.y)).normalize();
        ForestHitBurst.spawn(point, at, cut, payload.gameTick() * 31 + payload.targetId(), own, payload.critical(), big);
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
        ForestSkillFx.render(event.getPoseStack(), buffers, camera, mc.level, now, partial);
        ForestHitBurst.renderWorld(event.getPoseStack(), buffers, camera, now, ForestSwordHands.drawsHand());
    }

    private static void ensureLevel(@Nullable ClientLevel level) {
        if (activeLevel == level) return;
        activeLevel = level;
        ForestSkillFx.clear();
        ForestHitBurst.clear();
    }
}
