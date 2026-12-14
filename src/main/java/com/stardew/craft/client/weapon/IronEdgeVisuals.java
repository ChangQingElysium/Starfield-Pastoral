package com.stardew.craft.client.weapon;

import com.stardew.craft.Config;
import com.stardew.craft.StardewCraft;
import com.stardew.craft.client.weapon.firstperson.IronEdgeHands;
import com.stardew.craft.client.weapon.firstperson.ThirdPersonBlade;
import com.stardew.craft.client.weapon.glow.ForgedHitBurst;
import com.stardew.craft.client.weapon.glow.IronEdgeFx;
import com.stardew.craft.combat.network.GuardSpineStatePayload;
import com.stardew.craft.combat.network.MeleeImpactPayload;
import com.stardew.craft.combat.network.WeaponSkillAnimPayload;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import com.stardew.craft.port.net.neoforged.fml.common.EventBusSubscriber;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4f;
import org.joml.Vector2f;
import org.joml.Vector3f;

/**
 * Hits and the steel spine fury of the iron edge. Presentation only: the server owns the stance, the hit it takes,
 * and the strike. The stance state itself is {@link GuardSpineVisuals}'; the spine plates and the hot blade are
 * {@link IronEdgeFx}'s; hits are {@link ForgedHitBurst}'s.
 */
@EventBusSubscriber(modid = StardewCraft.MODID, value = Dist.CLIENT)
public final class IronEdgeVisuals {
    @Nullable private static ClientLevel activeLevel;

    private IronEdgeVisuals() {}

    static double now(Minecraft mc) {
        return mc.level == null ? 0 : (mc.level.getGameTime() + com.stardew.craft.port.net.minecraft.client.DeltaTracker.client().getGameTimeDeltaPartialTick(false)) * 50.0;
    }

    /** A steel spine animation arrived: the brace, or the server's word on a strike the click already swung. */
    public static void start(WeaponSkillAnimPayload payload) {
        GuardSpineVisuals.start(payload);
        var mc = Minecraft.getInstance();
        ensureLevel(mc.level);
        if (mc.level == null || mc.player == null || !IronEdgeHands.BRACE.equals(payload.skillId())) return;
        ThirdPersonBlade.skill(payload.casterEntityId(), payload.weaponId(), payload.skillId());
        if (payload.casterEntityId() == mc.player.getId()) IronEdgeHands.skill(payload.skillId());
        if (!Config.ENABLE_WEAPON_SPECIAL_EFFECTS.get()) return;
        var caster = mc.level.getEntity(payload.casterEntityId());
        if (caster != null) IronEdgeFx.brace(mc.level, caster.position(), caster.getId(), now(mc));
    }

    /** The stance changed: struck while braced heats the blade. */
    public static void phase(GuardSpineStatePayload payload) {
        var mc = Minecraft.getInstance();
        ensureLevel(mc.level);
        if (mc.level == null || payload.phase() != GuardSpineStatePayload.CHARGED || !Config.ENABLE_WEAPON_SPECIAL_EFFECTS.get()) return;
        var actor = mc.level.getEntity(payload.actor());
        if (actor != null) IronEdgeFx.heat(mc.level, actor.position(), actor.getId(), now(mc));
    }

    /** The held blade is being drawn: paint the stance over it. */
    public static void blade(Matrix4f itemTransform, LivingEntity holder, MultiBufferSource buffers) {
        if (!Config.ENABLE_WEAPON_SPECIAL_EFFECTS.get()) return;
        int phase = GuardSpineVisuals.bladePhase(holder);
        IronEdgeFx.blade(itemTransform, buffers, holder.getId(), phase, now(Minecraft.getInstance()));
    }

    /** A confirmed hit: a blade hit, or the strike. */
    static void impact(MeleeImpactPayload payload, Vec3 point) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null) return;
        ensureLevel(mc.level);
        boolean own = payload.casterId() == mc.player.getId();
        double now = now(mc);
        ForgedHitBurst.Kind board = payload.kind() == MeleeImpactPayload.Kind.SPINE_STRIKE ? ForgedHitBurst.Kind.FURY
                : payload.kind() == MeleeImpactPayload.Kind.SPINE_WEAK ? ForgedHitBurst.Kind.WEAK : ForgedHitBurst.Kind.CUT;
        ThirdPersonBlade.hit(payload.casterId());
        IronEdgeHands.Contact contact = own ? IronEdgeHands.contact(board == ForgedHitBurst.Kind.FURY ? IronEdgeHands.FURY
                : board == ForgedHitBurst.Kind.WEAK ? IronEdgeHands.WEAK : "", payload.critical()) : null;
        double at = now + (contact != null ? contact.delay() : 0);
        if (!Config.ENABLE_WEAPON_SPECIAL_EFFECTS.get()) return;
        if (board != ForgedHitBurst.Kind.CUT) {
            var target = mc.level.getEntity(payload.targetId());
            var caster = mc.level.getEntity(payload.casterId());
            Vec3 feet = target != null ? target.position() : point.add(0, -1, 0);
            Vec3 from = caster != null ? caster.position() : feet.subtract(mc.player.getLookAngle());
            IronEdgeFx.strike(mc.level, feet, feet.subtract(from), board == ForgedHitBurst.Kind.FURY, payload.casterId(), at);
        }
        var camera = mc.gameRenderer.getMainCamera();
        Vector3f right = new Vector3f(camera.getLeftVector()).negate(), up = new Vector3f(camera.getUpVector());
        Vector2f screen = contact != null ? contact.screen() : new Vector2f(-0.7f, -0.7f);
        Vector3f cut = right.mul(screen.x).add(up.mul(screen.y)).normalize();
        ForgedHitBurst.spawn(point, at, cut, payload.gameTick() * 31 + payload.targetId() + board.ordinal() * 7,
                own && board == ForgedHitBurst.Kind.CUT, payload.critical(), board);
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
        IronEdgeFx.render(event.getPoseStack(), buffers, camera, mc.level, now, partial);
        ForgedHitBurst.renderWorld(event.getPoseStack(), buffers, camera, now, IronEdgeHands.drawsHand());
    }

    private static void ensureLevel(@Nullable ClientLevel level) {
        if (activeLevel == level) return;
        activeLevel = level;
        IronEdgeFx.clear();
        ForgedHitBurst.clear();
    }
}
