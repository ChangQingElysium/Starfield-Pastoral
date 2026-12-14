package com.stardew.craft.client.weapon;

import com.stardew.craft.Config;
import com.stardew.craft.StardewCraft;
import com.stardew.craft.client.weapon.firstperson.FemurHands;
import com.stardew.craft.client.weapon.glow.FemurGround;
import com.stardew.craft.client.weapon.glow.FemurHitBurst;
import com.stardew.craft.combat.network.MeleeImpactPayload;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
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
 * Hits and the slam's ground of the femur. Presentation only: the server decides every hit and
 * whether the slam touched ground; the sounds stay with {@link MeleeWeaponVisuals}. The local
 * player's hits wait for the bone to reach the target and hold the hand for their hit-stop; the
 * slam shakes the view a little when it meets the ground and more when it hits.
 */
@EventBusSubscriber(modid = StardewCraft.MODID, value = Dist.CLIENT)
public final class FemurVisuals {
    @Nullable private static ClientLevel activeLevel;

    private FemurVisuals() {}

    /** A confirmed hit of the femur: a basic smash or backswing, or one target of the slam. */
    static void impact(MeleeImpactPayload payload, Vec3 point) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null) return;
        ensureLevel(mc.level);
        com.stardew.craft.client.weapon.firstperson.ThirdPersonBlade.hit(payload.casterId());
        boolean own = payload.casterId() == mc.player.getId();
        boolean slam = payload.kind() == MeleeImpactPayload.Kind.SLAM;
        FemurHands.Contact contact = own ? FemurHands.contact(slam, payload.critical()) : null;
        double now = now(mc);
        double at = now + (contact == null ? 0 : contact.delay());
        if (own && slam) CameraShakeState.kick(0.35f, 4, 0.75f);
        if (!Config.ENABLE_WEAPON_SPECIAL_EFFECTS.get()) return;
        // The flash lies across the blow as it crossed the screen; for others, a forehand smash,
        // or the slam's sweep from right to left.
        var camera = mc.gameRenderer.getMainCamera();
        Vector3f right = new Vector3f(camera.getLeftVector()).negate(), up = new Vector3f(camera.getUpVector());
        Vector2f screen = contact != null ? contact.screen() : slam ? new Vector2f(-1, 0) : new Vector2f(-0.8f, -0.6f);
        Vector3f cut = right.mul(screen.x).add(up.mul(screen.y)).normalize();
        FemurHitBurst.spawn(point, at, cut, payload.gameTick() * 31 + payload.targetId(), own,
                payload.critical() && !slam, slam);
    }

    /** The slam met the ground at {@code point}, 0.85 blocks ahead of the caster's feet. */
    static void ground(MeleeImpactPayload payload, Vec3 point) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null) return;
        ensureLevel(mc.level);
        boolean own = payload.casterId() == mc.player.getId();
        if (own) CameraShakeState.kick(0.2f, 3, 0);
        if (!Config.ENABLE_WEAPON_SPECIAL_EFFECTS.get()) return;
        Entity caster = mc.level.getEntity(payload.casterId());
        Vec3 look = caster == null ? new Vec3(0, 0, 1) : Vec3.directionFromRotation(0, caster.getYRot());
        Vector3f forward = new Vector3f((float) look.x, 0, (float) look.z).normalize();
        Vec3 center = new Vec3(point.x - forward.x * 0.85, point.y, point.z - forward.z * 0.85);
        double now = now(mc);
        FemurGround.spawn(center, forward, own ? FemurHands.sweepStart(now) : now, groundColour(mc.level, point));
    }

    private static int groundColour(ClientLevel level, Vec3 top) {
        BlockPos pos = BlockPos.containing(top.x, top.y - 0.05, top.z);
        return level.getBlockState(pos).getMapColor(level, pos).col;
    }

    @SubscribeEvent
    public static void render(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_PARTICLES) return;
        Minecraft mc = Minecraft.getInstance();
        ensureLevel(mc.level);
        if (mc.level == null || mc.player == null || !Config.ENABLE_WEAPON_SPECIAL_EFFECTS.get()) return;
        float partial = event.getPartialTick();
        double now = (mc.level.getGameTime() + partial) * 50.0;
        var buffers = mc.renderBuffers().bufferSource();
        var camera = event.getCamera();
        FemurGround.render(event.getPoseStack(), buffers, camera, now);
        FemurHitBurst.renderWorld(event.getPoseStack(), buffers, camera, now, FemurHands.drawsHand());
        // While our slam charges, a few squares of the ground rise at the feet.
        float t = FemurHands.drawsHand() ? FemurHands.slamTime(now) : -1;
        if (t >= 0 && t < 1420 && mc.player.onGround()) {
            Vec3 feet = mc.player.getPosition(partial), eye = camera.getPosition();
            Vec3 look = Vec3.directionFromRotation(0, mc.player.getViewYRot(partial));
            BlockPos below = BlockPos.containing(feet.x, feet.y - 0.05, feet.z);
            int ground = mc.level.getBlockState(below).getMapColor(mc.level, below).col;
            Matrix4f m = event.getPoseStack().last().pose();
            FemurGround.chargeDust(buffers, m, new Vector3f((float) (feet.x - eye.x), (float) (feet.y - eye.y),
                            (float) (feet.z - eye.z)), new Vector3f((float) look.x, 0, (float) look.z).normalize(),
                    new Vector3f(camera.getLeftVector()).negate(), new Vector3f(camera.getUpVector()), t, 1000,
                    FemurGround.shades(ground));
        }
    }

    private static double now(Minecraft mc) {
        return (mc.level.getGameTime() + com.stardew.craft.port.net.minecraft.client.DeltaTracker.client().getGameTimeDeltaPartialTick(false)) * 50.0;
    }

    private static void ensureLevel(@Nullable ClientLevel level) {
        if (activeLevel == level) return;
        FemurHitBurst.clear();
        FemurGround.clear();
        activeLevel = level;
    }
}
