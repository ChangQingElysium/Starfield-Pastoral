package com.stardew.craft.client.weapon;

import com.stardew.craft.Config;
import com.stardew.craft.StardewCraft;
import com.stardew.craft.client.weapon.firstperson.FalchionHands;
import com.stardew.craft.client.weapon.firstperson.ThirdPersonBlade;
import com.stardew.craft.client.weapon.glow.TemperHitBurst;
import com.stardew.craft.combat.network.MeleeImpactPayload;
import com.stardew.craft.combat.network.WeaponSkillAnimPayload;
import java.util.HashMap;
import java.util.Map;
import java.util.function.Supplier;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import com.stardew.craft.port.net.neoforged.fml.common.EventBusSubscriber;
import com.stardew.craft.port.net.neoforged.neoforge.client.event.ClientTickEvent;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector2f;
import org.joml.Vector3f;

/**
 * The steel falchion's hits and skill starts. Presentation only: the server owns the carving line, the echo's trace,
 * who steps on them, the bleed and the burst. The swing is {@link FalchionHands}'; pixel boards are
 * {@link TemperHitBurst}'s; the marks on the ground and the echo's standing blades are
 * {@link SteelFalchionLineEffectClient}'s.
 */
@EventBusSubscriber(modid = StardewCraft.MODID, value = Dist.CLIENT)
public final class SteelFalchionVisuals {
    @Nullable private static ClientLevel activeLevel;

    private SteelFalchionVisuals() {}

    static double now(Minecraft mc) {
        return mc.level == null ? 0 : (mc.level.getGameTime() + com.stardew.craft.port.net.minecraft.client.DeltaTracker.client().getGameTimeDeltaPartialTick(false)) * 50.0;
    }

    /** The carving chop or the echo's turn of the blade began. */
    public static void start(WeaponSkillAnimPayload payload) {
        var mc = Minecraft.getInstance();
        ensureLevel(mc.level);
        if (mc.level == null || mc.player == null || !FalchionHands.isSkillId(payload.skillId())) return;
        ThirdPersonBlade.skill(payload.casterEntityId(), payload.weaponId(), payload.skillId());
        if (payload.casterEntityId() == mc.player.getId()) FalchionHands.skill(payload.skillId());
        Vec3 o = new Vec3(payload.originX(), payload.originY(), payload.originZ());
        if (FalchionHands.LINE.equals(payload.skillId())) {
            // Steel scraping into the ground
            mc.level.playLocalSound(o.x, o.y, o.z, SoundEvents.GRINDSTONE_USE, SoundSource.PLAYERS, 0.35f, 1.7f, false);
            mc.level.playLocalSound(o.x, o.y, o.z, SoundEvents.ANVIL_PLACE, SoundSource.PLAYERS, 0.2f, 1.9f, false);
        } else {
            mc.level.playLocalSound(o.x, o.y + 1, o.z, SoundEvents.ARMOR_EQUIP_IRON, SoundSource.PLAYERS, 0.7f, 1.3f, false);
        }
    }

    /** A confirmed hit: a blade hit, a tick of the line's bleed or the echo's burst. */
    static void impact(MeleeImpactPayload payload, Vec3 point) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null) return;
        ensureLevel(mc.level);
        boolean own = payload.casterId() == mc.player.getId();
        var kind = payload.kind();
        boolean dot = kind == MeleeImpactPayload.Kind.FALCHION_DOT, burst = kind == MeleeImpactPayload.Kind.FALCHION_BURST;
        double now = now(mc);
        if (!dot && !burst) ThirdPersonBlade.hit(payload.casterId());
        FalchionHands.Contact contact = own && !dot && !burst ? FalchionHands.contact("", payload.critical()) : null;
        double at = now + (contact != null ? contact.delay() : 0);
        if (!Config.ENABLE_WEAPON_SPECIAL_EFFECTS.get()) return;
        var camera = mc.gameRenderer.getMainCamera();
        Vector3f right = new Vector3f(camera.getLeftVector()).negate(), up = new Vector3f(camera.getUpVector());
        Vector2f screen = contact != null ? contact.screen() : new Vector2f(-0.7f, -0.7f);
        Vector3f cut = right.mul(screen.x).add(up.mul(screen.y)).normalize();
        long seed = payload.gameTick() * 31 + payload.targetId();
        TemperHitBurst.Kind k = dot ? TemperHitBurst.Kind.DOT : burst ? TemperHitBurst.Kind.BURST
                : payload.critical() ? TemperHitBurst.Kind.CRIT : TemperHitBurst.Kind.CUT;
        // The bleed and the burst are not the player's swing: draw them in the world even for the local player
        TemperHitBurst.spawn(point, at, cut, seed, own && !dot && !burst, k);
    }

    @SubscribeEvent
    public static void render(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_PARTICLES) return;
        Minecraft mc = Minecraft.getInstance();
        ensureLevel(mc.level);
        if (mc.level == null || !Config.ENABLE_WEAPON_SPECIAL_EFFECTS.get()) return;
        float partial = event.getPartialTick();
        double now = (mc.level.getGameTime() + partial) * 50.0;
        TemperHitBurst.renderWorld(event.getPoseStack(), mc.renderBuffers().bufferSource(), event.getCamera(), now,
                FalchionHands.drawsHand());
    }

    private static void ensureLevel(@Nullable ClientLevel level) {
        if (activeLevel == level) return;
        activeLevel = level;
        TemperHitBurst.clear();
    }
}
