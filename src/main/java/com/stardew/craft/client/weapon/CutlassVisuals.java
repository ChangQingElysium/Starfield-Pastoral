package com.stardew.craft.client.weapon;

import com.stardew.craft.Config;
import com.stardew.craft.StardewCraft;
import com.stardew.craft.client.weapon.firstperson.CutlassHands;
import com.stardew.craft.client.weapon.firstperson.ThirdPersonBlade;
import com.stardew.craft.client.weapon.glow.CurlWaveFx;
import com.stardew.craft.client.weapon.glow.WaneHitBurst;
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
 * Hits and the crescent slash of the cutlass. Presentation only: the server decides the sweep, its reach and the
 * hits. Hits are {@link WaneHitBurst}'s; the curling wave, its drops and foam are {@link CurlWaveFx}'s.
 */
@EventBusSubscriber(modid = StardewCraft.MODID, value = Dist.CLIENT)
public final class CutlassVisuals {
    @Nullable private static ClientLevel activeLevel;

    private CutlassVisuals() {}

    static double now(Minecraft mc) {
        return mc.level == null ? 0 : (mc.level.getGameTime() + com.stardew.craft.port.net.minecraft.client.DeltaTracker.client().getGameTimeDeltaPartialTick(false)) * 50.0;
    }

    /** The crescent slash is cast: the clip, and the wave that rises on the third tick. */
    public static void start(WeaponSkillAnimPayload payload) {
        var mc = Minecraft.getInstance();
        ensureLevel(mc.level);
        if (mc.level == null || mc.player == null) return;
        ThirdPersonBlade.skill(payload.casterEntityId(), payload.weaponId(), payload.skillId());
        if (payload.casterEntityId() == mc.player.getId()) CutlassHands.skill(payload.skillId());
        if (!Config.ENABLE_WEAPON_SPECIAL_EFFECTS.get()) return;
        var caster = mc.level.getEntity(payload.casterEntityId());
        if (caster != null) CurlWaveFx.cast(mc.level, caster, now(mc));
    }

    /** The server cut the slash short. */
    public static void cancel(int casterId) {
        var mc = Minecraft.getInstance();
        if (mc.level != null) CurlWaveFx.cancel(casterId, now(mc));
    }

    /** A confirmed hit: a blade hit or the crescent slash. */
    static void impact(MeleeImpactPayload payload, Vec3 point) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null) return;
        ensureLevel(mc.level);
        boolean own = payload.casterId() == mc.player.getId();
        double now = now(mc);
        WaneHitBurst.Kind board = payload.kind() == MeleeImpactPayload.Kind.CRESCENT_SLASH ? WaneHitBurst.Kind.CRESCENT : WaneHitBurst.Kind.CUT;
        if (board == WaneHitBurst.Kind.CUT) ThirdPersonBlade.hit(payload.casterId());
        CutlassHands.Contact contact = own ? CutlassHands.contact(board == WaneHitBurst.Kind.CRESCENT ? CutlassHands.CRESCENT : "",
                payload.critical()) : null;
        double at = now + (contact != null ? contact.delay() : 0);
        if (!Config.ENABLE_WEAPON_SPECIAL_EFFECTS.get()) return;
        if (board == WaneHitBurst.Kind.CRESCENT) CurlWaveFx.hit(point, at, (int) (payload.gameTick() * 31 + payload.targetId()));
        var camera = mc.gameRenderer.getMainCamera();
        Vector3f right = new Vector3f(camera.getLeftVector()).negate(), up = new Vector3f(camera.getUpVector());
        Vector2f screen = contact != null ? contact.screen() : new Vector2f(-0.9f, -0.3f);
        Vector3f cut = right.mul(screen.x).add(up.mul(screen.y)).normalize();
        WaneHitBurst.spawn(point, at, cut, payload.gameTick() * 31 + payload.targetId() + board.ordinal() * 7,
                own && board == WaneHitBurst.Kind.CUT, payload.critical(), board);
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
        CurlWaveFx.render(event.getPoseStack(), buffers, camera, mc.level, now);
        WaneHitBurst.renderWorld(event.getPoseStack(), buffers, camera, now, CutlassHands.drawsHand());
    }

    private static void ensureLevel(@Nullable ClientLevel level) {
        if (activeLevel == level) return;
        activeLevel = level;
        CurlWaveFx.clear();
        WaneHitBurst.clear();
    }
}
