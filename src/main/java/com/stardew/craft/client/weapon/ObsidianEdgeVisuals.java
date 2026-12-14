package com.stardew.craft.client.weapon;

import com.stardew.craft.Config;
import com.stardew.craft.StardewCraft;
import com.stardew.craft.client.weapon.firstperson.ObsidianEdgeHands;
import com.stardew.craft.client.weapon.firstperson.ThirdPersonBlade;
import com.stardew.craft.client.weapon.glow.ObsidianCrackFx;
import com.stardew.craft.client.weapon.glow.ObsidianHitBurst;
import com.stardew.craft.combat.network.MeleeImpactPayload;
import com.stardew.craft.combat.network.ObsidianCrackPayload;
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
 * Hits and skills of the obsidian edge. Presentation only: the server decides the resonance charge,
 * the crack's line, its pulse and every hit. Blade hits break glass ({@link ObsidianHitBurst}); the
 * crack across the ground and its spikes are {@link ObsidianCrackFx}'s; the charge shows on the blade
 * in first person ({@link ObsidianEdgeHands}).
 */
@EventBusSubscriber(modid = StardewCraft.MODID, value = Dist.CLIENT)
public final class ObsidianEdgeVisuals {
    @Nullable private static ClientLevel activeLevel;

    private ObsidianEdgeVisuals() {}

    static double now(Minecraft mc) {
        return mc.level == null ? 0 : (mc.level.getGameTime() + com.stardew.craft.port.net.minecraft.client.DeltaTracker.client().getGameTimeDeltaPartialTick(false)) * 50.0;
    }

    /** The crack's clip: the blade raised and driven into the ground. */
    public static void start(WeaponSkillAnimPayload payload) {
        var mc = Minecraft.getInstance();
        ensureLevel(mc.level);
        if (mc.level == null || mc.player == null) return;
        ThirdPersonBlade.skill(payload.casterEntityId(), payload.weaponId(), payload.skillId());
        if (payload.casterEntityId() == mc.player.getId()) ObsidianEdgeHands.skill(payload.skillId());
    }

    /** The server's crack events (from {@link ObsidianCrackEffectClient}). */
    public static void crack(ObsidianCrackPayload p) {
        var mc = Minecraft.getInstance();
        ensureLevel(mc.level);
        if (mc.level == null || mc.player == null || mc.player.distanceToSqr(p.x(), p.y(), p.z()) > 64 * 64) return;
        if (!Config.ENABLE_WEAPON_SPECIAL_EFFECTS.get()) return;
        double now = now(mc);
        switch (p.phase()) {
            case ObsidianCrackPayload.START -> ObsidianCrackFx.start(mc.level, p.casterId(), new Vec3(p.x(), p.y(), p.z()), p.yaw(), p.length(), now);
            case ObsidianCrackPayload.PULSE -> ObsidianCrackFx.pulse(p.casterId(), now);
            default -> ObsidianCrackFx.cancel(p.casterId(), now);
        }
    }

    /** A confirmed hit: a basic cut, the resonance's extra blow, or the crack. */
    static void impact(MeleeImpactPayload payload, Vec3 point) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null) return;
        ensureLevel(mc.level);
        boolean own = payload.casterId() == mc.player.getId();
        double now = now(mc);
        var kind = payload.kind();
        ObsidianHitBurst.Kind board = kind == MeleeImpactPayload.Kind.OBSIDIAN_RESONANCE ? ObsidianHitBurst.Kind.RESONANCE
                : kind == MeleeImpactPayload.Kind.OBSIDIAN_CRACK ? ObsidianHitBurst.Kind.CRACK : ObsidianHitBurst.Kind.CUT;
        ObsidianEdgeHands.Contact contact = null;
        double at = now;
        if (board == ObsidianHitBurst.Kind.CUT) {
            ThirdPersonBlade.hit(payload.casterId());
            contact = own ? ObsidianEdgeHands.contact("", payload.critical()) : null;
            at = now + (contact != null ? contact.delay() : 0);
        } else if (board == ObsidianHitBurst.Kind.RESONANCE) {
            // The extra blow follows the cut that spent the charge
            at = now + 60;
        }
        if (!Config.ENABLE_WEAPON_SPECIAL_EFFECTS.get()) return;
        var camera = mc.gameRenderer.getMainCamera();
        Vector3f right = new Vector3f(camera.getLeftVector()).negate(), up = new Vector3f(camera.getUpVector());
        Vector2f screen = contact != null ? contact.screen() : new Vector2f(-0.8f, -0.6f);
        Vector3f cut = right.mul(screen.x).add(up.mul(screen.y)).normalize();
        ObsidianHitBurst.spawn(point, at, cut, payload.gameTick() * 31 + payload.targetId() + board.ordinal() * 7,
                own && board == ObsidianHitBurst.Kind.CUT, payload.critical(), board);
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
        ObsidianCrackFx.render(event.getPoseStack(), buffers, camera, mc.level, now);
        ObsidianHitBurst.renderWorld(event.getPoseStack(), buffers, camera, now, ObsidianEdgeHands.drawsHand());
    }

    private static void ensureLevel(@Nullable ClientLevel level) {
        if (activeLevel == level) return;
        activeLevel = level;
        ObsidianCrackFx.clear();
        ObsidianHitBurst.clear();
    }
}
