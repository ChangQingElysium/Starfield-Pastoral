package com.stardew.craft.client.weapon;

import com.stardew.craft.Config;
import com.stardew.craft.StardewCraft;
import com.stardew.craft.client.weapon.firstperson.CarvingKnifeHands;
import com.stardew.craft.client.weapon.glow.CarveMarks;
import com.stardew.craft.client.weapon.glow.KnifeHitBurst;
import com.stardew.craft.combat.network.MeleeImpactPayload;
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
 * Hits and carve marks of the carving knife. Presentation only: the server decides every hit,
 * and the sounds and camera kick stay with {@link MeleeWeaponVisuals}. The local player's hits
 * wait for the blade to reach the target and hold the hand for their hit-stop.
 */
@EventBusSubscriber(modid = StardewCraft.MODID, value = Dist.CLIENT)
public final class CarvingKnifeVisuals {
    @Nullable private static ClientLevel activeLevel;

    private CarvingKnifeVisuals() {}

    /** A confirmed hit of the carving knife: basic stabs and cut, or a strike of the thrust skill. */
    static void impact(MeleeImpactPayload payload, Vec3 point) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null) return;
        ensureLevel(mc.level);
        com.stardew.craft.client.weapon.firstperson.ThirdPersonBlade.hit(payload.casterId());
        boolean own = payload.casterId() == mc.player.getId();
        boolean bonus = payload.kind() == MeleeImpactPayload.Kind.BONUS_THRUST;
        boolean skill = bonus || payload.kind() == MeleeImpactPayload.Kind.THRUST;
        CarvingKnifeHands.Contact contact = own ? CarvingKnifeHands.contact(skill ? bonus ? "bar" : "slash" : "",
                payload.critical()) : null;
        double now = (mc.level.getGameTime() + com.stardew.craft.port.net.minecraft.client.DeltaTracker.client().getGameTimeDeltaPartialTick(false)) * 50.0;
        double at = now + (contact == null ? 0 : contact.delay());
        if (skill) CarveMarks.carve(payload.casterId(), payload.targetId(), point, at, bonus, own);
        if (!Config.ENABLE_WEAPON_SPECIAL_EFFECTS.get()) return;
        // The flash lies along the blow as it crossed the screen; for others, a forehand diagonal.
        var camera = mc.gameRenderer.getMainCamera();
        Vector3f right = new Vector3f(camera.getLeftVector()).negate(), up = new Vector3f(camera.getUpVector());
        Vector2f screen = contact == null ? new Vector2f(-0.8f, -0.6f) : contact.screen();
        Vector3f cut = right.mul(screen.x).add(up.mul(screen.y)).normalize();
        boolean stab = contact != null ? contact.stab() : payload.kind() != MeleeImpactPayload.Kind.BONUS_THRUST;
        KnifeHitBurst.spawn(point, at, cut, payload.gameTick() * 31 + payload.targetId(), own,
                !bonus && stab, bonus || payload.critical(), skill && !bonus);
    }

    @SubscribeEvent
    public static void render(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_PARTICLES) return;
        Minecraft mc = Minecraft.getInstance();
        ensureLevel(mc.level);
        if (mc.level == null || !Config.ENABLE_WEAPON_SPECIAL_EFFECTS.get()) return;
        double now = (mc.level.getGameTime() + event.getPartialTick()) * 50.0;
        var buffers = mc.renderBuffers().bufferSource();
        boolean inHand = CarvingKnifeHands.drawsHand();
        CarveMarks.renderWorld(event.getPoseStack(), buffers, event.getCamera(), now, inHand);
        KnifeHitBurst.renderWorld(event.getPoseStack(), buffers, event.getCamera(), now, inHand);
    }

    private static void ensureLevel(@Nullable ClientLevel level) {
        if (activeLevel == level) return;
        KnifeHitBurst.clear();
        CarveMarks.clear();
        activeLevel = level;
    }
}
