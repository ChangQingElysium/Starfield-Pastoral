package com.stardew.craft.client.weapon;

import com.stardew.craft.Config;
import com.stardew.craft.StardewCraft;
import com.stardew.craft.client.weapon.firstperson.NeptuneGlaiveHands;
import com.stardew.craft.client.weapon.firstperson.ThirdPersonBlade;
import com.stardew.craft.client.weapon.glow.NeptuneHitBurst;
import com.stardew.craft.client.weapon.glow.NeptuneSkillFx;
import com.stardew.craft.combat.network.MeleeImpactPayload;
import com.stardew.craft.combat.network.TidePhasePayload;
import com.stardew.craft.combat.network.WeaponSkillAnimPayload;
import com.stardew.craft.combat.skill.WeaponGroundContact;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector2f;
import org.joml.Vector3f;

/**
 * Hits and skills of Neptune's glaive. Presentation only: the server decides every hit, the mark,
 * where the anchor lands and whom it hauls. Hits are splashes ({@link NeptuneHitBurst}); the tide
 * mark and the anchor are drawn by {@link NeptuneSkillFx}.
 */
@EventBusSubscriber(modid = StardewCraft.MODID, value = Dist.CLIENT)
public final class NeptuneGlaiveVisuals {
    @Nullable private static ClientLevel activeLevel;
    @Nullable private static Vector3f lastThrow;

    private NeptuneGlaiveVisuals() {}

    private static double now(Minecraft mc) {
        return mc.level == null ? 0 : (mc.level.getGameTime() + mc.getTimer().getGameTimeDeltaPartialTick(false)) * 50.0;
    }

    /** A skill of the glaive began for {@code payload}'s caster. */
    public static void start(WeaponSkillAnimPayload payload) {
        var mc = Minecraft.getInstance();
        ensureLevel(mc.level);
        if (mc.level == null || mc.player == null) return;
        ThirdPersonBlade.skill(payload.casterEntityId(), payload.weaponId(), payload.skillId());
        if (payload.casterEntityId() == mc.player.getId()) NeptuneGlaiveHands.skill(payload.skillId());
        Vec3 p = new Vec3(payload.originX(), payload.originY() + 1, payload.originZ());
        if (mc.player.distanceToSqr(p) > 48 * 48) return;
        var level = mc.level;
        boolean mark = MeleeWeaponVisuals.TIDE_MARK.equals(payload.skillId());
        // The thrust flicking the thread; or the anchor hurled on its chain.
        level.playLocalSound(p.x, p.y, p.z, SoundEvents.TRIDENT_THROW.value(), SoundSource.PLAYERS, mark ? 0.45f : 0.9f,
                mark ? 1.3f : 0.75f, false);
        if (!mark) level.playLocalSound(p.x, p.y, p.z, SoundEvents.CHAIN_PLACE, SoundSource.PLAYERS, 0.8f, 0.8f, false);
        double yaw = Math.toRadians(payload.yaw());
        lastThrow = new Vector3f((float) -Math.sin(yaw), 0, (float) Math.cos(yaw));
        if (mark) NeptuneSkillFx.markCast(payload.casterEntityId(), now(mc));
    }

    /** The anchor landed, or hauled the marked target in. */
    public static void phase(TidePhasePayload p) {
        var mc = Minecraft.getInstance();
        ensureLevel(mc.level);
        if (mc.level == null || mc.player == null || mc.player.distanceToSqr(p.to()) > 48 * 48) return;
        if (!Config.ENABLE_WEAPON_SPECIAL_EFFECTS.getAsBoolean()) return;
        double now = now(mc);
        if (p.phase() == TidePhasePayload.Phase.ANCHOR) {
            var hit = WeaponGroundContact.find(mc.level, mc.player, p.to());
            Vec3 ground = hit == null ? p.to() : hit.getLocation();
            Vector3f fwd = lastThrow != null ? new Vector3f(lastThrow) : horizontal(p.to().subtract(mc.player.position()));
            NeptuneSkillFx.anchorLanded(mc.level, ground, fwd, now);
        } else {
            NeptuneSkillFx.transfer(mc.level, p.from(), p.to(), p.empowered(), now);
        }
    }

    private static Vector3f horizontal(Vec3 v) {
        Vector3f f = new Vector3f((float) v.x, 0, (float) v.z);
        return f.lengthSquared() < 1e-6f ? new Vector3f(0, 0, -1) : f.normalize();
    }

    /** A confirmed hit of the glaive: a basic cut, the mark's thrust, the anchor's blow or a marked bonus. */
    static void impact(MeleeImpactPayload payload, Vec3 point) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null) return;
        ensureLevel(mc.level);
        ThirdPersonBlade.hit(payload.casterId());
        boolean own = payload.casterId() == mc.player.getId();
        boolean basic = payload.kind() == MeleeImpactPayload.Kind.SWORD;
        NeptuneGlaiveHands.Contact contact = own && basic ? NeptuneGlaiveHands.contact("", payload.critical()) : null;
        boolean big = !basic || contact != null && "crash".equals(contact.clip());
        double at = now(mc) + (contact == null ? 0 : contact.delay());
        if (!Config.ENABLE_WEAPON_SPECIAL_EFFECTS.getAsBoolean()) return;
        var camera = mc.gameRenderer.getMainCamera();
        Vector3f right = new Vector3f(camera.getLeftVector()).negate(), up = new Vector3f(camera.getUpVector());
        Vector2f screen = contact != null ? contact.screen() : new Vector2f(-0.8f, -0.6f);
        Vector3f cut = right.mul(screen.x).add(up.mul(screen.y)).normalize();
        NeptuneHitBurst.spawn(point, at, cut, payload.gameTick() * 31 + payload.targetId(), own, payload.critical(), big);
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
        NeptuneSkillFx.render(event.getPoseStack(), buffers, camera, mc.level, now);
        NeptuneHitBurst.renderWorld(event.getPoseStack(), buffers, camera, now, NeptuneGlaiveHands.drawsHand());
    }

    /** The tide rings, drawn with the entities they follow. */
    static void renderMarks(RenderLevelStageEvent event) {
        Minecraft mc = Minecraft.getInstance();
        ensureLevel(mc.level);
        if (mc.level == null || !Config.ENABLE_WEAPON_SPECIAL_EFFECTS.getAsBoolean()) return;
        float partial = event.getPartialTick().getGameTimeDeltaPartialTick(false);
        double now = (mc.level.getGameTime() + partial) * 50.0;
        NeptuneSkillFx.renderMarks(event.getPoseStack(), mc.renderBuffers().bufferSource(), event.getCamera(), mc.level, now, partial);
    }

    private static void ensureLevel(@Nullable ClientLevel level) {
        if (activeLevel == level) return;
        activeLevel = level;
        lastThrow = null;
        NeptuneSkillFx.clear();
        NeptuneHitBurst.clear();
    }
}
