package com.stardew.craft.client.weapon;

import com.stardew.craft.Config;
import com.stardew.craft.StardewCraft;
import com.stardew.craft.client.weapon.firstperson.PirateSwordHands;
import com.stardew.craft.client.weapon.firstperson.ThirdPersonBlade;
import com.stardew.craft.client.weapon.glow.PlunderHitBurst;
import com.stardew.craft.client.weapon.glow.PlunderSkillFx;
import com.stardew.craft.combat.network.MeleeImpactPayload;
import com.stardew.craft.combat.network.WeaponSkillAnimPayload;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import com.stardew.craft.port.net.neoforged.fml.common.EventBusSubscriber;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector2f;
import org.joml.Vector3f;

/**
 * Hits and the desperate plunder of the pirate sword. Presentation only: the server decides the price, the hit, the
 * heal and the fury. Hits are {@link PlunderHitBurst}'s; the blood on the blade, the boarding hook, the coins and
 * the fury's hot edge are {@link PlunderSkillFx}'s.
 */
@EventBusSubscriber(modid = StardewCraft.MODID, value = Dist.CLIENT)
public final class PirateSwordVisuals {
    @Nullable private static ClientLevel activeLevel;

    private PirateSwordVisuals() {}

    static double now(Minecraft mc) {
        return mc.level == null ? 0 : (mc.level.getGameTime() + com.stardew.craft.port.net.minecraft.client.DeltaTracker.client().getGameTimeDeltaPartialTick(false)) * 50.0;
    }

    /** The plunder is cast: the clip and the price. */
    public static void start(WeaponSkillAnimPayload payload) {
        var mc = Minecraft.getInstance();
        ensureLevel(mc.level);
        if (mc.level == null || mc.player == null) return;
        ThirdPersonBlade.skill(payload.casterEntityId(), payload.weaponId(), payload.skillId());
        if (payload.casterEntityId() == mc.player.getId()) PirateSwordHands.skill(payload.skillId());
        if (!Config.ENABLE_WEAPON_SPECIAL_EFFECTS.get()) return;
        var caster = mc.level.getEntity(payload.casterEntityId());
        if (caster != null) PlunderSkillFx.cast(mc.level, caster, now(mc));
    }

    /** The plunder killed and the server healed: the coins come home. */
    public static void heal(int casterId) {
        var mc = Minecraft.getInstance();
        ensureLevel(mc.level);
        if (mc.level == null || !Config.ENABLE_WEAPON_SPECIAL_EFFECTS.get()) return;
        var caster = mc.level.getEntity(casterId);
        if (caster != null) PlunderSkillFx.heal(mc.level, caster, now(mc));
    }

    /** A confirmed hit: a blade hit or the plunder. */
    static void impact(MeleeImpactPayload payload, Vec3 point) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null) return;
        ensureLevel(mc.level);
        boolean own = payload.casterId() == mc.player.getId();
        double now = now(mc);
        PlunderHitBurst.Kind board = payload.kind() == MeleeImpactPayload.Kind.PIRATE_PLUNDER ? PlunderHitBurst.Kind.PLUNDER : PlunderHitBurst.Kind.CUT;
        if (board == PlunderHitBurst.Kind.CUT) ThirdPersonBlade.hit(payload.casterId());
        PirateSwordHands.Contact contact = own ? PirateSwordHands.contact(board == PlunderHitBurst.Kind.PLUNDER ? PirateSwordHands.PLUNDER : "",
                payload.critical()) : null;
        double at = now + (contact != null ? contact.delay() : 0);
        if (!Config.ENABLE_WEAPON_SPECIAL_EFFECTS.get()) return;
        if (payload.critical()) mc.level.playLocalSound(point.x, point.y, point.z, net.minecraft.sounds.SoundEvents.TRIDENT_HIT,
                net.minecraft.sounds.SoundSource.PLAYERS, 0.7f, 1.1f, false);
        if (board == PlunderHitBurst.Kind.PLUNDER) {
            var target = mc.level.getEntity(payload.targetId());
            var caster = mc.level.getEntity(payload.casterId());
            if (target != null && caster != null) PlunderSkillFx.blow(mc.level, caster, target, point, at);
        }
        var camera = mc.gameRenderer.getMainCamera();
        Vector3f right = new Vector3f(camera.getLeftVector()).negate(), up = new Vector3f(camera.getUpVector());
        Vector2f screen = contact != null ? contact.screen() : new Vector2f(-0.8f, -0.6f);
        Vector3f cut = right.mul(screen.x).add(up.mul(screen.y)).normalize();
        PlunderHitBurst.spawn(point, at, cut, payload.gameTick() * 31 + payload.targetId() + board.ordinal() * 7,
                own && board == PlunderHitBurst.Kind.CUT, payload.critical(), board);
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
        PlunderSkillFx.render(event.getPoseStack(), buffers, camera, mc.level, now, partial);
        PlunderHitBurst.renderWorld(event.getPoseStack(), buffers, camera, now, PirateSwordHands.drawsHand());
    }

    /** Third person, while a clip plays: blood and fury on the held blade ({@code item} is the item space as drawn). */
    public static void blade(org.joml.Matrix4f item, net.minecraft.world.entity.Entity holder, net.minecraft.client.renderer.MultiBufferSource buffers) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || !Config.ENABLE_WEAPON_SPECIAL_EFFECTS.get()) return;
        double now = now(mc);
        boolean fury = holder instanceof net.minecraft.world.entity.LivingEntity l && l.hasEffect(com.stardew.craft.effect.ModMobEffects.FURY.get());
        PlunderSkillFx.blade(buffers, item, new org.joml.Matrix4f(), PlunderSkillFx.castAge(holder.getId(), now), fury, now);
    }

    private static void ensureLevel(@Nullable ClientLevel level) {
        if (activeLevel == level) return;
        activeLevel = level;
        PlunderSkillFx.clear();
        PlunderHitBurst.clear();
    }
}
