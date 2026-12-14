package com.stardew.craft.client.weapon;

import com.stardew.craft.Config;
import com.stardew.craft.StardewCraft;
import com.stardew.craft.client.weapon.firstperson.CrystalDaggerHands;
import com.stardew.craft.client.weapon.firstperson.ThirdPersonBlade;
import com.stardew.craft.client.weapon.glow.CrystalHitBurst;
import com.stardew.craft.client.weapon.glow.CrystalSkillFx;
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
 * Hits and the skill of the crystal dagger. Presentation only: the server decides the stab, the
 * move to the target, every layer and every burst. Hits pop crystal ({@link CrystalHitBurst}); the
 * layers round the hand, the burst's shards and the stab's path are {@link CrystalSkillFx}'s; the
 * layers sit on the blade in first person ({@link CrystalDaggerHands}).
 */
@EventBusSubscriber(modid = StardewCraft.MODID, value = Dist.CLIENT)
public final class CrystalDaggerVisuals {
    @Nullable private static ClientLevel activeLevel;

    private CrystalDaggerVisuals() {}

    static double now(Minecraft mc) {
        return mc.level == null ? 0 : (mc.level.getGameTime() + com.stardew.craft.port.net.minecraft.client.DeltaTracker.client().getGameTimeDeltaPartialTick(false)) * 50.0;
    }

    /** The crystal layer's clip; the stab's path starts where the caster stood. */
    public static void start(WeaponSkillAnimPayload payload) {
        var mc = Minecraft.getInstance();
        ensureLevel(mc.level);
        if (mc.level == null || mc.player == null) return;
        ThirdPersonBlade.skill(payload.casterEntityId(), payload.weaponId(), payload.skillId());
        if (payload.casterEntityId() == mc.player.getId()) CrystalDaggerHands.skill(payload.skillId());
        Vec3 from = new Vec3(payload.originX(), payload.originY(), payload.originZ());
        if (Config.ENABLE_WEAPON_SPECIAL_EFFECTS.get() && mc.player.distanceToSqr(from) < 48 * 48)
            CrystalSkillFx.stab(mc.level, payload.casterEntityId(), from, now(mc));
    }

    /** The local blade's layers broke (from {@link CrystalVenomVisuals#crystalBurst}). */
    public static void burst() {
        var mc = Minecraft.getInstance();
        ensureLevel(mc.level);
        if (mc.level == null) return;
        CrystalSkillFx.burst(now(mc));
    }

    /** A confirmed hit: a blade hit, the layer stab or the burst. */
    static void impact(MeleeImpactPayload payload, Vec3 point) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null) return;
        ensureLevel(mc.level);
        boolean own = payload.casterId() == mc.player.getId();
        double now = now(mc);
        CrystalHitBurst.Kind board = payload.kind() == MeleeImpactPayload.Kind.CRYSTAL_LAYER ? CrystalHitBurst.Kind.LAYER
                : payload.kind() == MeleeImpactPayload.Kind.CRYSTAL_BURST ? CrystalHitBurst.Kind.BURST : CrystalHitBurst.Kind.CUT;
        CrystalDaggerHands.Contact contact = null;
        double at = now;
        if (board == CrystalHitBurst.Kind.CUT) {
            ThirdPersonBlade.hit(payload.casterId());
            contact = own ? CrystalDaggerHands.contact("", payload.critical()) : null;
            at = now + (contact != null ? contact.delay() : 0);
        } else if (board == CrystalHitBurst.Kind.LAYER) {
            contact = own ? CrystalDaggerHands.contact(CrystalDaggerHands.LAYER, payload.critical()) : null;
            at = now + (contact != null ? contact.delay() : 0);
        }
        if (!Config.ENABLE_WEAPON_SPECIAL_EFFECTS.get()) return;
        if (board == CrystalHitBurst.Kind.BURST) CrystalSkillFx.burstAt(mc.level, point, now);
        var camera = mc.gameRenderer.getMainCamera();
        Vector3f right = new Vector3f(camera.getLeftVector()).negate(), up = new Vector3f(camera.getUpVector());
        Vector2f screen = contact != null ? contact.screen() : new Vector2f(-0.8f, -0.6f);
        Vector3f cut = right.mul(screen.x).add(up.mul(screen.y)).normalize();
        CrystalHitBurst.spawn(point, at, cut, payload.gameTick() * 31 + payload.targetId() + board.ordinal() * 7,
                own && board == CrystalHitBurst.Kind.CUT, payload.critical(), board);
    }

    @SubscribeEvent
    public static void render(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_PARTICLES) return;
        Minecraft mc = Minecraft.getInstance();
        ensureLevel(mc.level);
        if (mc.level == null || !Config.ENABLE_WEAPON_SPECIAL_EFFECTS.get()) return;
        float partial = event.getPartialTick();
        double now = (mc.level.getGameTime() + partial) * 50.0;
        // The layer count is the server's, kept by the client state; follow it every frame
        int stacks = mc.player != null && CrystalDaggerHands.isSword(mc.player.getMainHandItem())
                ? CrystalDaggerLayerClientState.getStacks(mc.player) : 0;
        CrystalSkillFx.layers(mc.level, stacks, now);
        var buffers = mc.renderBuffers().bufferSource();
        var camera = event.getCamera();
        CrystalSkillFx.render(event.getPoseStack(), buffers, camera, mc.level, now, partial);
        CrystalHitBurst.renderWorld(event.getPoseStack(), buffers, camera, now, CrystalDaggerHands.drawsHand());
    }

    private static void ensureLevel(@Nullable ClientLevel level) {
        if (activeLevel == level) return;
        activeLevel = level;
        CrystalSkillFx.clear();
        CrystalHitBurst.clear();
    }
}
