package com.stardew.craft.client.weapon;

import com.stardew.craft.Config;
import com.stardew.craft.StardewCraft;
import com.stardew.craft.client.weapon.firstperson.TemperedBroadswordHands;
import com.stardew.craft.client.weapon.firstperson.ThirdPersonBlade;
import com.stardew.craft.client.weapon.glow.ForgeHitBurst;
import com.stardew.craft.client.weapon.glow.ForgeSkillFx;
import com.stardew.craft.combat.network.BloodForgeEffectPayload;
import com.stardew.craft.combat.network.MeleeImpactPayload;
import com.stardew.craft.combat.network.TemperedRingPayload;
import com.stardew.craft.combat.network.WeaponSkillAnimPayload;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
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
 * Hits and skills of the tempered broadsword. Presentation only: the server decides the quench, its
 * delayed blast, the billets and the fire rings, and every hit. Blade hits strike sparks off hot
 * iron ({@link ForgeHitBurst}); the heat seam, the steam, the billets in flight and the fire rings
 * are {@link ForgeSkillFx}'s.
 */
@EventBusSubscriber(modid = StardewCraft.MODID, value = Dist.CLIENT)
public final class TemperedBroadswordVisuals {
    @Nullable private static ClientLevel activeLevel;

    private TemperedBroadswordVisuals() {}

    static double now(Minecraft mc) {
        return mc.level == null ? 0 : (mc.level.getGameTime() + mc.getTimer().getGameTimeDeltaPartialTick(false)) * 50.0;
    }

    /** The quench's and the billets' clips. */
    public static void start(WeaponSkillAnimPayload payload) {
        var mc = Minecraft.getInstance();
        ensureLevel(mc.level);
        if (mc.level == null || mc.player == null) return;
        ThirdPersonBlade.skill(payload.casterEntityId(), payload.weaponId(), payload.skillId());
        if (payload.casterEntityId() == mc.player.getId()) TemperedBroadswordHands.skill(payload.skillId());
        Entity caster = mc.level.getEntity(payload.casterEntityId());
        if (caster != null && caster.distanceToSqr(mc.player) < 48 * 48 && Config.ENABLE_WEAPON_SPECIAL_EFFECTS.getAsBoolean()) {
            if (TemperedBroadswordHands.BILLET.equals(payload.skillId())) ForgeSkillFx.fling(mc.level, caster, now(mc));
            else mc.level.playLocalSound(caster.getX(), caster.getY() + 1, caster.getZ(), net.minecraft.sounds.SoundEvents.PLAYER_ATTACK_SWEEP,
                    net.minecraft.sounds.SoundSource.PLAYERS, 0.45f, 0.8f, false);
        }
    }

    /** The server heated a quenched target, or let the heat go (from {@link BloodForgeVisuals}). */
    public static void heat(BloodForgeEffectPayload p) {
        var mc = Minecraft.getInstance();
        ensureLevel(mc.level);
        if (mc.level == null || mc.player == null || !Config.ENABLE_WEAPON_SPECIAL_EFFECTS.getAsBoolean()) return;
        if (p.phase() == BloodForgeEffectPayload.HEAT_END) ForgeSkillFx.heatEnd(p.targetId(), now(mc));
        else if (mc.player.distanceToSqr(p.x(), p.y(), p.z()) < 48 * 48) ForgeSkillFx.heat(mc.level, p.targetId(), p.durationTicks(), now(mc));
    }

    /** The server started or ended a fire ring (from {@link TemperedRingClient}). */
    public static void ring(TemperedRingPayload p) {
        var mc = Minecraft.getInstance();
        ensureLevel(mc.level);
        if (mc.level == null || mc.player == null || !Config.ENABLE_WEAPON_SPECIAL_EFFECTS.getAsBoolean()) return;
        if (p.duration() <= 0 || p.duration() > 40 || !Float.isFinite(p.radius()) || p.radius() <= 0 || p.radius() > 4) return;
        if (p.active() && mc.player.distanceToSqr(p.x(), p.y(), p.z()) > 48 * 48) return;
        ForgeSkillFx.ring(mc.level, p.id(), p.active(), new Vec3(p.x(), p.y(), p.z()), p.radius(), p.duration(), now(mc));
    }

    /** A billet entity is on screen (from its renderer). */
    public static void billet(Entity e) {
        var mc = Minecraft.getInstance();
        ensureLevel(mc.level);
        if (mc.level == null || !Config.ENABLE_WEAPON_SPECIAL_EFFECTS.getAsBoolean()) return;
        ForgeSkillFx.billet(e, now(mc));
    }

    /** A confirmed hit: a blade hit, the quench cut, the quench blast, a billet or the fire ring. */
    static void impact(MeleeImpactPayload payload, Vec3 point) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null) return;
        ensureLevel(mc.level);
        boolean own = payload.casterId() == mc.player.getId();
        double now = now(mc);
        ForgeHitBurst.Kind board = switch (payload.kind()) {
            case FORGE_QUENCH -> ForgeHitBurst.Kind.QUENCH;
            case FORGE_BLAST -> ForgeHitBurst.Kind.BLAST;
            case FORGE_BILLET -> ForgeHitBurst.Kind.BILLET;
            case FORGE_RING -> ForgeHitBurst.Kind.RING;
            default -> ForgeHitBurst.Kind.CUT;
        };
        TemperedBroadswordHands.Contact contact = null;
        double at = now;
        if (board == ForgeHitBurst.Kind.CUT) {
            ThirdPersonBlade.hit(payload.casterId());
            contact = own ? TemperedBroadswordHands.contact("", payload.critical()) : null;
            at = now + (contact != null ? contact.delay() : 0);
        } else if (board == ForgeHitBurst.Kind.QUENCH) {
            // The quench's damage lands at the cast; show it with the cut
            contact = own ? TemperedBroadswordHands.contact(TemperedBroadswordHands.QUENCH, payload.critical()) : null;
            at = now + (contact != null ? contact.delay() : 0);
        }
        if (!Config.ENABLE_WEAPON_SPECIAL_EFFECTS.getAsBoolean()) return;
        if (board == ForgeHitBurst.Kind.BLAST) ForgeSkillFx.blast(mc.level, payload.targetId(), point, now);
        var camera = mc.gameRenderer.getMainCamera();
        Vector3f right = new Vector3f(camera.getLeftVector()).negate(), up = new Vector3f(camera.getUpVector());
        Vector2f screen = contact != null ? contact.screen() : new Vector2f(-0.8f, -0.6f);
        Vector3f cut = right.mul(screen.x).add(up.mul(screen.y)).normalize();
        ForgeHitBurst.spawn(point, at, cut, payload.gameTick() * 31 + payload.targetId() + board.ordinal() * 7,
                own && board == ForgeHitBurst.Kind.CUT, payload.critical(), board);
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
        var camera = event.getCamera();
        ForgeSkillFx.render(event.getPoseStack(), buffers, camera, mc.level, now, partial);
        ForgeHitBurst.renderWorld(event.getPoseStack(), buffers, camera, now, TemperedBroadswordHands.drawsHand());
    }

    private static void ensureLevel(@Nullable ClientLevel level) {
        if (activeLevel == level) return;
        activeLevel = level;
        ForgeSkillFx.clear();
        ForgeHitBurst.clear();
    }
}
