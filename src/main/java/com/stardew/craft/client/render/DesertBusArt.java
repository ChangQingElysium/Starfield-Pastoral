package com.stardew.craft.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.stardew.craft.block.ModBlocks;
import com.stardew.craft.client.TemporaryGuiVisibility;
import com.stardew.craft.client.renderer.entity.EventPlayerActorRenderer;
import com.stardew.craft.cutscene.runtime.EventCameraController;
import com.stardew.craft.cutscene.runtime.EventPlayerActorEntity;
import com.stardew.craft.cutscene.runtime.EventScreenFade;
import com.stardew.craft.desert.BusLayout;
import com.stardew.craft.entity.ModEntities;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraftforge.client.event.RenderPlayerEvent;
import net.minecraftforge.client.event.InputEvent;
import net.minecraftforge.client.event.MovementInputUpdateEvent;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import com.stardew.craft.core.ModDimensions;
import com.stardew.craft.cutscene.runtime.EventPlayer;
import com.stardew.craft.desert.DesertBusRepair;
import com.stardew.craft.sound.ModSounds;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import com.stardew.craft.port.net.neoforged.fml.common.EventBusSubscriber;
import com.stardew.craft.port.net.neoforged.neoforge.client.event.ClientTickEvent;
import net.minecraftforge.client.event.RenderLevelStageEvent;

/** BusStop draws the same parked vehicle before and after the vault repair. */
@EventBusSubscriber(modid = "stardewcraft", value = Dist.CLIENT)
public final class DesertBusArt {
    private static final Vec3 HUB = BusLayout.world(BusLayout.TOWN, 60, 11, 63);
    private static final Vec3 REAR_HUB = BusLayout.world(BusLayout.TOWN, 156, 11, 63);
    private static final BlockPos WORK_LIGHT = new BlockPos(-59, 65, -62);
    private static final BlockState WORK_LIGHT_STATE = Blocks.LIGHT.defaultBlockState();
    private static ClientLevel workLightLevel;
    private static ClientLevel departureLevel;
    private static int remaining;
    private static int departureLength;

    private static BlockPos stop;
    private static EventPlayerActorEntity passenger;
    private static Vec3[] stairs;
    private static int arrivalTicks;
    private static final int[] STEP_TICKS = {9, 17, 23, 26, 29, 36};

    private DesertBusArt() {}

    /** The rider and the moving vehicle exist only for the passenger watching this trip. */
    public static void depart(int ticks, boolean outbound) {
        finishShot();
        var mc = Minecraft.getInstance();
        stop = outbound ? BusLayout.TOWN : BusLayout.DESERT;
        arrivalTicks = 0;
        if (mc.level == null || mc.player == null || mc.level.dimension() != ModDimensions.STARDEW_VALLEY
                || !mc.level.getBlockState(stop).is(ModBlocks.BUS.get()) || EventCameraController.isActive()
                || EventPlayer.get().isRunning() || !stop.closerToCenterThan(mc.player.position(), 16)) return;
        departureLength = ticks;
        remaining = ticks;
        startPassenger(mc, true);
        EventCameraController.setPosition(stop.getX() - 6.6, 67.2, stop.getZ() + 9.4, -148, 9);
    }

    private static void startPassenger(Minecraft mc, boolean boarding) {
        departureLevel = mc.level;
        stairs = BusLayout.steps(stop);
        passenger = new EventPlayerActorEntity(ModEntities.EVENT_PLAYER_ACTOR.get(), mc.level);
        // The client actor meets the real player at the curb. Never push the local player off the landing.
        passenger.noPhysics = true;
        passenger.setSkinSourcePlayerId(mc.player.getUUID());
        passenger.setSlimSkinModel(EventPlayerActorRenderer.isSlimSkin(mc.player.getUUID()));
        for (EquipmentSlot slot : EquipmentSlot.values()) passenger.setItemSlot(slot, mc.player.getItemBySlot(slot).copy());
        passenger.setId(-0x425553);
        float yaw = boarding ? 180 : 0;
        var start = boarding ? stairs[0].add(0, 0, 1) : stairs[stairs.length - 1];
        passenger.moveTo(start.x, start.y, start.z, yaw, 0);
        passenger.setYHeadRot(yaw);
        passenger.setYBodyRot(yaw);
        passenger.setWalking(true);
        mc.level.putNonPlayerEntity(passenger.getId(), passenger);
        TemporaryGuiVisibility.acquire(TemporaryGuiVisibility.Owner.BUS_RIDE);
    }

    private static void movePassenger(int t) {
        // Reach the curb as the leaves swing clear. Follow the same three treads as story actors.
        Vec3 feet = stairs[0].add(0, 0, 1);
        for (int i = 0; i < stairs.length; i++) {
            if (t < STEP_TICKS[i]) {
                int start = i == 0 ? 0 : STEP_TICKS[i - 1];
                feet = feet.lerp(stairs[i], (double) (t - start) / (STEP_TICKS[i] - start));
                break;
            }
            feet = stairs[i];
        }
        passenger.setPos(feet.add(-travel(0), 0, 0));
        if (remaining > 0 && t >= 36) {
            passenger.setWalking(false);
            float yaw = Math.max(90, 180 - 12 * (t - 36));
            passenger.setYRot(yaw);
            passenger.setYHeadRot(yaw);
            passenger.setYBodyRot(yaw);
        }
    }

    private static void finishShot() {
        if (passenger != null) {
            passenger.discard();
            passenger = null;
            if (!EventPlayer.get().isRunning()) EventCameraController.release();
            TemporaryGuiVisibility.release(TemporaryGuiVisibility.Owner.BUS_RIDE);
        }
        remaining = 0;
        departureLevel = null;
    }

    public static void arrive(int ticks) {
        finishShot();
        var mc = Minecraft.getInstance();
        if (mc.player != null && mc.level != null && mc.level.dimension() == ModDimensions.STARDEW_VALLEY) {
            stop = BusLayout.DESERT.closerToCenterThan(mc.player.position(), 12) ? BusLayout.DESERT : BusLayout.TOWN;
            if (!EventCameraController.isActive() && !EventPlayer.get().isRunning()
                    && stop.closerToCenterThan(mc.player.position(), 8)) {
                arrivalTicks = 42;
                startPassenger(mc, false);
                EventCameraController.setPosition(stop.getX() + 1.9, 66.8, stop.getZ() + 8.5, 148, 10);
            }
            // The arrival camera faces the bus, opposite to the player's eventual walking direction.
            EventScreenFade.holdForLanding(mc.level.dimension(), mc.player.blockPosition(), net.minecraft.core.Direction.NORTH);
        } else EventScreenFade.startFadeFromBlack(ticks);
    }

    public static boolean watchingRide() {
        return passenger != null && departureLevel == Minecraft.getInstance().level;
    }

    @SubscribeEvent public static void holdAtStop(MovementInputUpdateEvent event) {
        if (!watchingRide()) return;
        var input = event.getInput();
        input.forwardImpulse = input.leftImpulse = 0;
        input.jumping = false;
    }

    @SubscribeEvent public static void preventInteraction(InputEvent.InteractionKeyMappingTriggered event) {
        if (!watchingRide()) return;
        event.setSwingHand(false);
        event.setCanceled(true);
    }

    @SubscribeEvent public static void logout(ClientPlayerNetworkEvent.LoggingOut event) {
        finishShot();
        arrivalTicks = 0;
    }

    @SubscribeEvent public static void hideLocalBody(RenderPlayerEvent.Pre event) {
        if (watchingRide() && event.getEntity() == Minecraft.getInstance().player) event.setCanceled(true);
    }

    private static float departureTick(float partial) {
        return departureLength - remaining + partial;
    }

    static float door(BlockPos root, float partial) {
        if (!root.equals(stop)) return 0;
        if (arrivalTicks > 0) return ease(arrivalTicks - partial, 0, 12);
        if (!watchingRide() || remaining <= 0) return 0;
        float t = departureTick(partial);
        return ease(t, 0, 10) * (1 - ease(t, 33, 45));
    }

    static float travel(float partial) {
        return watchingRide() && remaining > 0 ? 7F * ease(departureTick(partial), 48, 80) : 0;
    }

    static float travel(BlockPos root, float partial) {
        return root.equals(stop) ? travel(partial) : 0;
    }

    static void rollWheel(PoseStack pose, double axleX, float travel) {
        // Bound the stepped tread at each angle to keep its sole on the asphalt.
        float angle = travel / (11F / 16);
        float c = Math.abs(Mth.cos(angle)), s = Math.abs(Mth.sin(angle));
        float extent = Math.max(Math.max(11*c + 6*s, 8*c + 9*s), 5*c + 11*s);
        float height = Math.max(Math.max(11*s + 6*c, 8*s + 9*c), 5*s + 11*c);
        pose.translate(axleX / 16, 11.0 / 16, 0);
        pose.scale(11 / extent, 11 / height, 1);
        pose.mulPose(Axis.ZP.rotation(angle));
        pose.translate(-axleX / 16, -11.0 / 16, 0);
    }

    private static float ease(float t, int start, int end) {
        float f = Mth.clamp((t - start) / (end - start), 0, 1);
        return f * f * (3 - 2 * f);
    }

    private static String sceneId() {
        var event = EventPlayer.get().currentEvent();
        return event == null ? "" : event.id();
    }

    private static float age(float partial) {
        return EventPlayer.get().presentationTick() + partial;
    }

    @SubscribeEvent public static void draw(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_ENTITIES) return;
        var mc = Minecraft.getInstance();
        if (mc.level == null || mc.level.dimension() != ModDimensions.STARDEW_VALLEY
                || !mc.level.getBlockState(DesertBusRepair.BUS).is(ModBlocks.BUS.get())) return;
        var camera = event.getCamera().getPosition();
        if (camera.distanceToSqr(HUB) > 32 * 32) return;
        String id = sceneId();
        if (!DesertBusRepair.JOJA.equals(id)) return;
        float t = age(event.getPartialTick());
        var pose = event.getPoseStack();
        var buffers = mc.renderBuffers().bufferSource();
        pose.pushPose();
        pose.translate(-camera.x, -camera.y, -camera.z);
        MountainWorksite.drawBusCrew(pose, buffers, HUB, REAR_HUB, t / 20);
        MountainWorksite.drawStone(pose, buffers, Blocks.LANTERN.defaultBlockState(),
                -58.5, 64, -62.5, 0, 1, 1, 1);
        pose.popPose();
    }

    @SubscribeEvent public static void tick(ClientTickEvent.Post event) {
        var mc = Minecraft.getInstance();
        if (passenger != null && (!watchingRide() || mc.player == null || EventPlayer.get().isRunning())) {
            finishShot();
            arrivalTicks = 0;
        }
        if (remaining > 0) {
            if (--remaining == 0) finishShot();
            else movePassenger(departureLength - remaining);
        } else if (arrivalTicks > 0 && !EventScreenFade.isHidingGui()) {
            // Reverse the stair path, then return control as the doors shut behind the rider.
            if (--arrivalTicks == 12) finishShot();
            else if (passenger != null) movePassenger(Math.max(9, arrivalTicks - 6));
        }
        String id = sceneId();
        boolean repair = mc.level != null && mc.level.dimension() == ModDimensions.STARDEW_VALLEY
                && DesertBusRepair.isScene(id);
        syncWorkLight(mc.level, repair);
        if (!repair) return;
        int t = EventPlayer.get().presentationTick();
        if (DesertBusRepair.JUNIMO.equals(id)) {
            int[] colors = {0x62ae4e, 0xee8ebe, 0xf0c953, 0x68b9da};
            for (int i = 0; i < colors.length; i++) {
                double x = HUB.x + i * 2;
                Vec3 target = new Vec3(x, HUB.y, HUB.z + .28);
                MinecartRepairArt.moveHelper("bus_helper_" + i, colors[i], new Vec3(x, 64, -60.0),
                        new Vec3(x, 64, -62.1 + (i % 2) * .3), t, 4 + i * 5, target);
                if (t >= 24 && t < 194 && (t + i * 3) % 11 == 0)
                    mc.level.addParticle(ParticleTypes.END_ROD, x, 64.6, -62.3, 0, .027, -.035);
            }
            if (t % 10 == 0) MountainWorksite.sound(ModSounds.JUNIMO_MEEP1.get(), HUB, .55F);
        } else {
            // Night-work contacts at 0.59 s in the 1.13 s loop. Offset the two crews.
            if (t >= 12 && (t - 11.8) % 22.6 < 1)
                MountainWorksite.sound(ModSounds.CLANK.get(), HUB, .65F);
            if (t >= 5 && (t - 4.8) % 22.6 < 1)
                MountainWorksite.sound(ModSounds.CLANK.get(), REAR_HUB, .50F);
        }
    }

    private static void syncWorkLight(ClientLevel level, boolean repair) {
        if (workLightLevel != null && (!repair || level != workLightLevel)) {
            if (workLightLevel.hasChunkAt(WORK_LIGHT) && workLightLevel.getBlockState(WORK_LIGHT) == WORK_LIGHT_STATE)
                workLightLevel.setBlock(WORK_LIGHT, Blocks.AIR.defaultBlockState(), 3);
            workLightLevel = null;
        }
        if (repair && workLightLevel == null && level.hasChunkAt(WORK_LIGHT) && level.isEmptyBlock(WORK_LIGHT)) {
            level.setBlock(WORK_LIGHT, WORK_LIGHT_STATE, 3);
            workLightLevel = level;
        }
    }

}
