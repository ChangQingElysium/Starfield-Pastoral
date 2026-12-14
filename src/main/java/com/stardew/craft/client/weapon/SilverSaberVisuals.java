package com.stardew.craft.client.weapon;

import com.stardew.craft.Config;
import com.stardew.craft.StardewCraft;
import com.stardew.craft.client.weapon.firstperson.SilverSaberHands;
import com.stardew.craft.client.weapon.firstperson.ThirdPersonBlade;
import com.stardew.craft.client.weapon.glow.SilverHitBurst;
import com.stardew.craft.client.weapon.glow.SilverSkillFx;
import com.stardew.craft.combat.network.MeleeImpactPayload;
import com.stardew.craft.combat.network.PirateSilverEffectPayload;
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
 * Hits and the silver foldback of the silver saber. Presentation only: the server decides the blink, the window,
 * the return and the hits. Hits are {@link SilverHitBurst}'s; the pocket watch and the dial ticks are
 * {@link SilverSkillFx}'s.
 */
@EventBusSubscriber(modid = StardewCraft.MODID, value = Dist.CLIENT)
public final class SilverSaberVisuals {
    @Nullable private static ClientLevel activeLevel;

    private SilverSaberVisuals() {}

    static double now(Minecraft mc) {
        return mc.level == null ? 0 : (mc.level.getGameTime() + com.stardew.craft.port.net.minecraft.client.DeltaTracker.client().getGameTimeDeltaPartialTick(false)) * 50.0;
    }

    /** A foldback action is played: the clip. The blink, window and dash arrive as {@link #effect}. */
    public static void start(WeaponSkillAnimPayload payload) {
        var mc = Minecraft.getInstance();
        ensureLevel(mc.level);
        if (mc.level == null || mc.player == null) return;
        ThirdPersonBlade.skill(payload.casterEntityId(), payload.weaponId(), payload.skillId());
        if (payload.casterEntityId() == mc.player.getId()) SilverSaberHands.skill(payload.skillId());
    }

    /** The server's foldback events: the blink, the window opening and closing, the empty dash. */
    public static void effect(PirateSilverEffectPayload p) {
        var mc = Minecraft.getInstance();
        ensureLevel(mc.level);
        if (mc.level == null) return;
        double now = now(mc);
        switch (p.phase()) {
            case ANCHOR -> SilverSkillFx.anchor(mc.level, p.caster(), p.from(), p.duration(), now);
            case END -> SilverSkillFx.end(mc.level, p.caster(), now);
            case BLINK -> {
                if (Config.ENABLE_WEAPON_SPECIAL_EFFECTS.get()) SilverSkillFx.blink(mc.level, p.caster(), p.from(), p.to(), now);
            }
            case DASH -> {
                if (Config.ENABLE_WEAPON_SPECIAL_EFFECTS.get()) SilverSkillFx.dash(mc.level, p.caster(), p.from(), p.duration(), now);
            }
            default -> {}
        }
    }

    /** A confirmed hit: a saber hit or a foldback strike. */
    static void impact(MeleeImpactPayload payload, Vec3 point) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null) return;
        ensureLevel(mc.level);
        boolean own = payload.casterId() == mc.player.getId();
        double now = now(mc);
        SilverHitBurst.Kind board = payload.kind() == MeleeImpactPayload.Kind.SILVER_HIT ? SilverHitBurst.Kind.FOLD : SilverHitBurst.Kind.CUT;
        if (board == SilverHitBurst.Kind.CUT) ThirdPersonBlade.hit(payload.casterId());
        SilverSaberHands.Contact contact = own ? SilverSaberHands.contact(board == SilverHitBurst.Kind.FOLD ? SilverSaberHands.OUT : "", payload.critical()) : null;
        double at = now + (contact != null ? contact.delay() : 0);
        if (!Config.ENABLE_WEAPON_SPECIAL_EFFECTS.get()) return;
        if (board == SilverHitBurst.Kind.FOLD) {
            var action = WeaponSkillAnimationClient.getWorldAction(payload.casterId());
            String id = contact != null ? contact.clip()
                    : action != null && Math.abs(action.startGameTick() - payload.gameTick()) <= 2 ? action.skillId() : "";
            boolean cross = id.endsWith("_return") || id.endsWith("_stay");
            SilverSkillFx.hit(point, at, cross, (int) (payload.gameTick() * 31 + payload.targetId()));
        }
        var camera = mc.gameRenderer.getMainCamera();
        Vector3f right = new Vector3f(camera.getLeftVector()).negate(), up = new Vector3f(camera.getUpVector());
        Vector2f screen = contact != null ? contact.screen() : new Vector2f(-0.8f, -0.6f);
        Vector3f cut = right.mul(screen.x).add(up.mul(screen.y)).normalize();
        SilverHitBurst.spawn(point, at, cut, payload.gameTick() * 31 + payload.targetId() + board.ordinal() * 7,
                own && board == SilverHitBurst.Kind.CUT, payload.critical(), board);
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
        SilverSkillFx.render(event.getPoseStack(), buffers, camera, mc.level, now, partial);
        SilverHitBurst.renderWorld(event.getPoseStack(), buffers, camera, now, SilverSaberHands.drawsHand());
    }

    private static void ensureLevel(@Nullable ClientLevel level) {
        if (activeLevel == level) return;
        activeLevel = level;
        SilverSkillFx.clear();
        SilverHitBurst.clear();
    }
}
