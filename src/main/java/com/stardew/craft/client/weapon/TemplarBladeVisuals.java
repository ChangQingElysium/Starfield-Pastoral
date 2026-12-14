package com.stardew.craft.client.weapon;

import com.stardew.craft.Config;
import com.stardew.craft.StardewCraft;
import com.stardew.craft.client.weapon.firstperson.TemplarBladeHands;
import com.stardew.craft.client.weapon.firstperson.ThirdPersonBlade;
import com.stardew.craft.client.weapon.glow.TemplarHitBurst;
import com.stardew.craft.client.weapon.glow.TemplarSkillFx;
import com.stardew.craft.combat.network.MeleeImpactPayload;
import com.stardew.craft.combat.network.TemplarMarkPayload;
import com.stardew.craft.combat.network.WeaponSkillAnimPayload;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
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
 * Hits and the two skills of the templar's blade. Presentation only: the server decides the vow,
 * the counter, every mark, share and verdict. Blade hits break into steel sparks and a gold
 * lozenge ({@link TemplarHitBurst}); the vow's shield and judgement's hanging swords are
 * {@link TemplarSkillFx}'s.
 */
@EventBusSubscriber(modid = StardewCraft.MODID, value = Dist.CLIENT)
public final class TemplarBladeVisuals {
    @Nullable private static ClientLevel activeLevel;

    private TemplarBladeVisuals() {}

    static double now(Minecraft mc) {
        return mc.level == null ? 0 : (mc.level.getGameTime() + com.stardew.craft.port.net.minecraft.client.DeltaTracker.client().getGameTimeDeltaPartialTick(false)) * 50.0;
    }

    public static void start(WeaponSkillAnimPayload payload) {
        var mc = Minecraft.getInstance();
        ensureLevel(mc.level);
        if (mc.level == null || mc.player == null) return;
        ThirdPersonBlade.skill(payload.casterEntityId(), payload.weaponId(), payload.skillId());
        if (payload.casterEntityId() == mc.player.getId()) TemplarBladeHands.skill(payload.skillId());
        Vec3 p = new Vec3(payload.originX(), payload.originY() + 1, payload.originZ());
        if (mc.player.distanceToSqr(p) > 48 * 48) return;
        double now = now(mc);
        int caster = payload.casterEntityId();
        switch (payload.skillId()) {
            case TemplarBladeHands.VOW -> {
                TemplarSkillFx.vow(caster, now);
                mc.level.playLocalSound(p.x, p.y, p.z, SoundEvents.ARMOR_EQUIP_IRON, SoundSource.PLAYERS, 0.8f, 0.85f, false);
                mc.level.playLocalSound(p.x, p.y, p.z, SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.PLAYERS, 0.4f, 1.5f, false);
            }
            case TemplarBladeHands.STRIKE -> {
                TemplarSkillFx.strike(caster, now);
                mc.level.playLocalSound(p.x, p.y, p.z, SoundEvents.PLAYER_ATTACK_SWEEP, SoundSource.PLAYERS, 0.5f, 0.85f, false);
                mc.level.playLocalSound(p.x, p.y, p.z, SoundEvents.AMETHYST_CLUSTER_BREAK, SoundSource.PLAYERS, 0.6f, 1.1f, false);
                mc.level.playLocalSound(p.x, p.y, p.z, SoundEvents.ANVIL_LAND, SoundSource.PLAYERS, 0.18f, 1.7f, false);
            }
            case TemplarBladeHands.END -> {
                TemplarSkillFx.end(caster, now);
                mc.level.playLocalSound(p.x, p.y, p.z, SoundEvents.ARMOR_EQUIP_CHAIN, SoundSource.PLAYERS, 0.5f, 1.2f, false);
            }
            case TemplarBladeHands.JUDGEMENT -> {
                TemplarSkillFx.judgementCast(caster, now);
                mc.level.playLocalSound(p.x, p.y, p.z, SoundEvents.BELL_BLOCK, SoundSource.PLAYERS, 0.4f, 0.7f, false);
                mc.level.playLocalSound(p.x, p.y, p.z, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 0.7f, 1.3f, false);
            }
            default -> {
            }
        }
    }

    /** A mark the server sent (from {@link TemplarMarkClientState}). */
    public static void mark(TemplarMarkPayload p) {
        var mc = Minecraft.getInstance();
        ensureLevel(mc.level);
        if (mc.level == null) return;
        TemplarSkillFx.mark(p.casterId(), p.entityId(), p.durationTicks(), now(mc));
    }

    /** A share of the caster's damage, or the verdict, landed on {@code entityId}. */
    public static void judgementImpact(int entityId, boolean settlement) {
        var mc = Minecraft.getInstance();
        ensureLevel(mc.level);
        if (mc.level == null || mc.player == null || !(mc.level.getEntity(entityId) instanceof LivingEntity target)) return;
        if (!Config.ENABLE_WEAPON_SPECIAL_EFFECTS.get()) return;
        double now = now(mc);
        Vec3 c = target.getBoundingBox().getCenter();
        if (settlement) {
            TemplarSkillFx.settle(mc.level, entityId, now);
            TemplarHitBurst.spawn(c, now + 90, new Vector3f(0, -1, 0), (long) now * 13 + entityId, false, true,
                    TemplarHitBurst.Kind.VERDICT);
        } else {
            TemplarSkillFx.share(entityId, now);
            mc.level.playLocalSound(c.x, c.y, c.z, SoundEvents.CHAIN_HIT, SoundSource.PLAYERS, 0.6f, 0.8f, false);
            mc.level.playLocalSound(c.x, c.y, c.z, SoundEvents.AMETHYST_BLOCK_HIT, SoundSource.PLAYERS, 0.4f, 0.9f, false);
            TemplarHitBurst.spawn(c, now + 80, new Vector3f(0, -1, 0), (long) now * 7 + entityId, false, false, TemplarHitBurst.Kind.SHARE);
        }
    }

    /** A confirmed hit of the templar's blade: a basic cut or the vow's counter. */
    static void impact(MeleeImpactPayload payload, Vec3 point) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null) return;
        ensureLevel(mc.level);
        boolean own = payload.casterId() == mc.player.getId();
        double now = now(mc);
        ThirdPersonBlade.hit(payload.casterId());
        boolean strike = payload.kind() == MeleeImpactPayload.Kind.TEMPLAR_STRIKE;
        TemplarBladeHands.Contact contact = own ? TemplarBladeHands.contact(strike ? TemplarBladeHands.STRIKE : "",
                payload.critical() || strike) : null;
        double at = now + (contact != null ? contact.delay() : 0);
        if (!Config.ENABLE_WEAPON_SPECIAL_EFFECTS.get()) return;
        var camera = mc.gameRenderer.getMainCamera();
        Vector3f right = new Vector3f(camera.getLeftVector()).negate(), up = new Vector3f(camera.getUpVector());
        Vector2f screen = contact != null ? contact.screen() : new Vector2f(-0.8f, -0.6f);
        Vector3f cut = right.mul(screen.x).add(up.mul(screen.y)).normalize();
        TemplarHitBurst.spawn(point, at, cut, payload.gameTick() * 31 + payload.targetId(), own && !strike, payload.critical(),
                strike ? TemplarHitBurst.Kind.STRIKE : TemplarHitBurst.Kind.CUT);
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
        TemplarSkillFx.render(event.getPoseStack(), buffers, camera, mc.level, now, partial);
        TemplarHitBurst.renderWorld(event.getPoseStack(), buffers, camera, now, TemplarBladeHands.drawsHand());
    }

    private static void ensureLevel(@Nullable ClientLevel level) {
        if (activeLevel == level) return;
        activeLevel = level;
        TemplarSkillFx.clear();
        TemplarHitBurst.clear();
    }
}
