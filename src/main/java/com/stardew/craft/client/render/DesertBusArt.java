package com.stardew.craft.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.stardew.craft.block.ModBlocks;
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
    private static final Vec3 HUB = new Vec3(-61.5, 64.5, -63.15625);
    private static final Vec3 REAR_HUB = HUB.add(4, 0, 0);
    private static final BlockPos WORK_LIGHT = new BlockPos(-61, 65, -61);
    private static final BlockState WORK_LIGHT_STATE = Blocks.LIGHT.defaultBlockState();
    private static ClientLevel workLightLevel;
    private static ClientLevel departureLevel;
    private static int remaining;
    private static int departureLength;

    private DesertBusArt() {}

    public static void depart(int ticks) {
        departureLevel = Minecraft.getInstance().level;
        departureLength = ticks;
        remaining = ticks;
    }

    private static boolean departing() {
        return remaining > 0 && departureLevel == Minecraft.getInstance().level;
    }

    private static float departureTick(float partial) {
        return departureLength - remaining + partial;
    }

    static float door(float partial) {
        if (!departing()) return 0;
        float t = departureTick(partial);
        return ease(t, 0, 8) * (1 - ease(t, 16, 25));
    }

    static float travel(float partial) {
        return departing() ? 5F * ease(departureTick(partial), 29, 54) : 0;
    }

    static void rollWheel(PoseStack pose, double axleX, float travel) {
        // The three tread bands are 16x8 in the middle and 10x4 above and below.
        // Fit their rotating silhouette to the one-block opening and keep the sole on the road.
        float angle = travel / .5F;
        float c = Math.abs(Mth.cos(angle)), s = Math.abs(Mth.sin(angle));
        float extentX = Math.max(8 * c + 4 * s, 5 * c + 8 * s);
        float extentY = Math.max(8 * s + 4 * c, 5 * s + 8 * c);
        pose.translate(axleX / 16, .5, 0);
        pose.scale(8 / extentX, 8 / extentY, 1);
        pose.mulPose(Axis.ZP.rotation(angle));
        pose.translate(-axleX / 16, -.5, 0);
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
                -59.5, 64, -62.6, 0, 1, 1, 1);
        pose.popPose();
    }

    @SubscribeEvent public static void tick(ClientTickEvent.Post event) {
        var mc = Minecraft.getInstance();
        if (departing()) remaining--;
        else {
            departureLevel = null;
            remaining = 0;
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
                double x = HUB.x - .5 + i * 1.65;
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
