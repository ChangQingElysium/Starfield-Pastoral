package com.stardew.craft.client.weapon;

import com.stardew.craft.Config;
import com.stardew.craft.StardewCraft;
import com.stardew.craft.client.weapon.firstperson.OssifiedBladeHands;
import com.stardew.craft.client.weapon.firstperson.ThirdPersonBlade;
import com.stardew.craft.client.weapon.glow.OssifiedSkillFx;
import com.stardew.craft.client.weapon.glow.OssifiedHitBurst;
import com.stardew.craft.combat.network.MeleeImpactPayload;
import com.stardew.craft.combat.network.OssifiedExecutionCirclePayload;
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
 * Hits and skills of the ossified blade. Presentation only: the server decides the mark, its bonus
 * blow, the execution circle and its pulses. Blade hits hack bone ({@link OssifiedHitBurst}); the
 * mark's notches and the execution's rib cage are {@link OssifiedSkillFx}'s.
 */
@EventBusSubscriber(modid = StardewCraft.MODID, value = Dist.CLIENT)
public final class OssifiedBladeVisuals {
    @Nullable private static ClientLevel activeLevel;

    private OssifiedBladeVisuals() {}

    static double now(Minecraft mc) {
        return mc.level == null ? 0 : (mc.level.getGameTime() + com.stardew.craft.port.net.minecraft.client.DeltaTracker.client().getGameTimeDeltaPartialTick(false)) * 50.0;
    }

    /** The mark's and the execution's clips. */
    public static void start(WeaponSkillAnimPayload payload) {
        var mc = Minecraft.getInstance();
        ensureLevel(mc.level);
        if (mc.level == null || mc.player == null) return;
        ThirdPersonBlade.skill(payload.casterEntityId(), payload.weaponId(), payload.skillId());
        if (payload.casterEntityId() == mc.player.getId()) OssifiedBladeHands.skill(payload.skillId());
    }

    /** The server marked a target (from {@link OssifiedMarkClientState}). */
    public static void mark(int target, int durationTicks) {
        var mc = Minecraft.getInstance();
        ensureLevel(mc.level);
        if (mc.level == null) return;
        OssifiedSkillFx.mark(target, durationTicks, now(mc));
    }

    /** The server's execution circle events (from {@link OssifiedExecutionCircleEffectClient}). */
    public static void circle(OssifiedExecutionCirclePayload p) {
        var mc = Minecraft.getInstance();
        ensureLevel(mc.level);
        if (mc.level == null || mc.player == null || mc.player.distanceToSqr(p.x(), p.y(), p.z()) > 64 * 64) return;
        if (!Config.ENABLE_WEAPON_SPECIAL_EFFECTS.get()) return;
        double now = now(mc);
        switch (p.phase()) {
            case OssifiedExecutionCirclePayload.START -> OssifiedSkillFx.circle(mc.level, p.casterId(), new Vec3(p.x(), p.y(), p.z()), p.radius(), p.durationTicks(), now);
            case OssifiedExecutionCirclePayload.PULSE -> OssifiedSkillFx.pulse(p.casterId(), now);
            default -> OssifiedSkillFx.end(p.casterId(), now);
        }
    }

    /** A confirmed hit: a basic cut, the mark's bonus blow, or an execution pulse. */
    static void impact(MeleeImpactPayload payload, Vec3 point) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null) return;
        ensureLevel(mc.level);
        boolean own = payload.casterId() == mc.player.getId();
        double now = now(mc);
        var kind = payload.kind();
        OssifiedHitBurst.Kind board = kind == MeleeImpactPayload.Kind.OSSIFIED_BONUS ? OssifiedHitBurst.Kind.BONUS
                : kind == MeleeImpactPayload.Kind.OSSIFIED_PULSE ? OssifiedHitBurst.Kind.PULSE : OssifiedHitBurst.Kind.CUT;
        OssifiedBladeHands.Contact contact = null;
        double at = now;
        if (board == OssifiedHitBurst.Kind.CUT) {
            ThirdPersonBlade.hit(payload.casterId());
            contact = own ? OssifiedBladeHands.contact("", payload.critical()) : null;
            at = now + (contact != null ? contact.delay() : 0);
        } else if (board == OssifiedHitBurst.Kind.BONUS) {
            // The extra blow follows the crit that spent the mark
            at = now + 60;
            OssifiedSkillFx.spend(payload.targetId(), at);
        } else {
            at = now + OssifiedSkillFx.pulseLag(payload.casterId(), now);
        }
        if (!Config.ENABLE_WEAPON_SPECIAL_EFFECTS.get()) return;
        var camera = mc.gameRenderer.getMainCamera();
        Vector3f right = new Vector3f(camera.getLeftVector()).negate(), up = new Vector3f(camera.getUpVector());
        Vector2f screen = contact != null ? contact.screen() : new Vector2f(-0.8f, -0.6f);
        Vector3f cut = right.mul(screen.x).add(up.mul(screen.y)).normalize();
        OssifiedHitBurst.spawn(point, at, cut, payload.gameTick() * 31 + payload.targetId() + board.ordinal() * 7,
                own && board == OssifiedHitBurst.Kind.CUT, payload.critical(), board);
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
        OssifiedSkillFx.render(event.getPoseStack(), buffers, camera, mc.level, now);
        OssifiedHitBurst.renderWorld(event.getPoseStack(), buffers, camera, now, OssifiedBladeHands.drawsHand());
    }

    private static void ensureLevel(@Nullable ClientLevel level) {
        if (activeLevel == level) return;
        activeLevel = level;
        OssifiedSkillFx.clear();
        OssifiedHitBurst.clear();
    }
}
