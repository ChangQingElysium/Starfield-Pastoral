package com.stardew.craft.client.weapon;

import com.stardew.craft.Config;
import com.stardew.craft.StardewCraft;
import com.stardew.craft.client.weapon.firstperson.InfinityDaggerHands;
import com.stardew.craft.client.weapon.glow.InfinityDaggerFx;
import com.stardew.craft.client.weapon.glow.InfinityDaggerHitBurst;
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
 * Hits and skill starts of the infinity dagger. Presentation only: the server decides every hit, the
 * mark and the leap. Each hit opens space where it lands ({@link InfinityDaggerHitBurst}); the nails,
 * the rift, the mark crystal and the crystal coffin are drawn by {@link InfinityDaggerFx}.
 */
@EventBusSubscriber(modid = StardewCraft.MODID, value = Dist.CLIENT)
public final class InfinityDaggerVisuals {
    @Nullable private static ClientLevel activeLevel;

    private InfinityDaggerVisuals() {}

    private static double now(Minecraft mc) {
        return mc.level == null ? 0 : (mc.level.getGameTime() + com.stardew.craft.port.net.minecraft.client.DeltaTracker.client().getGameTimeDeltaPartialTick(false)) * 50.0;
    }

    /** A skill animation of the dagger arrived for {@code payload}'s caster. */
    public static void start(WeaponSkillAnimPayload payload) {
        var mc = Minecraft.getInstance();
        ensureLevel(mc.level);
        if (mc.level == null || mc.player == null) return;
        if (payload.casterEntityId() == mc.player.getId()) InfinityDaggerHands.skill(payload.skillId());
    }

    /** A confirmed hit of the dagger: a basic cut or stab, a stab of the singularity stab, or the backstab's. */
    static void impact(MeleeImpactPayload payload, Vec3 point) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null) return;
        ensureLevel(mc.level);
        boolean stab = payload.kind() == MeleeImpactPayload.Kind.INFINITY_STAB, back = payload.kind() == MeleeImpactPayload.Kind.INFINITY_BACK;
        String clip = stab ? InfinityDaggerHands.STAB_CLIP : back ? InfinityDaggerHands.LEAP_CLIP : "";
        boolean own = payload.casterId() == mc.player.getId();
        InfinityDaggerHands.Contact contact = own ? InfinityDaggerHands.contact(clip, payload.critical()) : null;
        double now = now(mc), at = now + (contact == null ? 0 : contact.delay());
        if (stab) InfinityDaggerFx.stabHit(payload.casterId(), payload.targetId());
        if (back) InfinityDaggerFx.backHit(payload.casterId(), payload.targetId());
        if (!Config.ENABLE_WEAPON_SPECIAL_EFFECTS.get()) return;
        int strike = stab ? InfinityDaggerFx.stabCount(payload.casterId(), payload.targetId()) - 1 : 0;
        if (stab && contact != null && contact.strike() >= 0) strike = contact.strike();
        var camera = mc.gameRenderer.getMainCamera();
        Vector3f right = new Vector3f(camera.getLeftVector()).negate(), up = new Vector3f(camera.getUpVector());
        Vector2f screen = contact != null ? contact.screen() : new Vector2f(-0.3f, -0.95f);
        Vector3f cut = right.mul(screen.x).add(up.mul(screen.y)).normalize();
        boolean big = back || stab && strike >= 3;
        InfinityDaggerHitBurst.spawn(point, at, cut, payload.gameTick() * 31 + payload.targetId(), own, payload.critical(), big,
                stab && strike < 3);
    }

    @SubscribeEvent
    public static void render(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_PARTICLES) return;
        Minecraft mc = Minecraft.getInstance();
        ensureLevel(mc.level);
        if (mc.level == null || !Config.ENABLE_WEAPON_SPECIAL_EFFECTS.get()) return;
        double now = (mc.level.getGameTime() + event.getPartialTick()) * 50.0;
        InfinityDaggerHitBurst.renderWorld(event.getPoseStack(), mc.renderBuffers().bufferSource(), event.getCamera(), now,
                InfinityDaggerHands.drawsHand());
    }

    private static void ensureLevel(@Nullable ClientLevel level) {
        if (activeLevel == level) return;
        activeLevel = level;
        InfinityDaggerHitBurst.clear();
    }
}
