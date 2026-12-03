package com.stardew.craft.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.stardew.craft.block.ModBlocks;
import com.stardew.craft.client.ClientPlayerDataCache;
import com.stardew.craft.communitycenter.state.CCStoryFlags;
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

/** The authored wheel group is shared by the detached, fitted and rolling states. */
@EventBusSubscriber(modid = "stardewcraft", value = Dist.CLIENT)
public final class DesertBusArt {
    private static final Vec3 HUB = new Vec3(-61.5, 64.5, -63.15625);
    private static final String ROADSIDE_WHEEL = "轮组-40-43";
    private static final BlockPos WORK_LIGHT = new BlockPos(-61, 65, -61);
    private static final BlockState WORK_LIGHT_STATE = Blocks.LIGHT.defaultBlockState();
    private static ClientLevel workLightLevel;
    private static final int SEATED = 100;
    private static final int TEST = 145;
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
        if (departing()) return 5F * ease(departureTick(partial), 29, 54);
        return DesertBusRepair.isScene(sceneId()) ? 1.6F * ease(age(partial), TEST, 196) : 0;
    }

    static void wheel(PoseStack pose, String group, float partial, float travel) {
        float spin = travel / .42F * Mth.RAD_TO_DEG;
        if (ROADSIDE_WHEEL.equals(group)) {
            String scene = sceneId();
            Vec3 offset = wheelOffset(age(partial), scene);
            pose.translate(offset.x, offset.y, offset.z);
            if (DesertBusRepair.isScene(scene)) spin += (float)((1.65 - offset.x) / .42 * Mth.RAD_TO_DEG);
        }
        if (spin == 0) return;
        // Both wheels on each axle share its center in the plane of rotation.
        double x = group.startsWith("轮组-40-") ? 40 / 16.0 : 104 / 16.0;
        pose.translate(x, .5, 0);
        pose.mulPose(Axis.ZP.rotationDegrees(spin));
        pose.translate(-x, -.5, 0);
    }

    private static Vec3 wheelOffset(float t, String scene) {
        if (!DesertBusRepair.isScene(scene)) {
            boolean ready = departing() || "sam_concert".equals(scene) || "shane_gridball_game".equals(scene)
                    || !ClientPlayerDataCache.isSynced()
                    || ClientPlayerDataCache.hasMailFlag(CCStoryFlags.CC_VAULT);
            return ready ? Vec3.ZERO : new Vec3(1.65, 0, 1.13);
        }
        if (t >= SEATED) return Vec3.ZERO;
        double along = ease(t, 16, 63);
        double inward = ease(t, 66, SEATED);
        double lift = DesertBusRepair.JUNIMO.equals(scene) ? .45 : .15;
        return new Vec3(1.65 * (1 - along), lift * Math.sin(inward * Math.PI), 1.13 * (1 - inward));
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
        float t = age(event.getPartialTick());
        Vec3 offset = wheelOffset(t, id);
        var pose = event.getPoseStack();
        var buffers = mc.renderBuffers().bufferSource();
        pose.pushPose();
        pose.translate(-camera.x, -camera.y, -camera.z);
        if (offset.lengthSqr() > 0) {
            MountainWorksite.drawStone(pose, buffers, Blocks.ANVIL.defaultBlockState(),
                    HUB.x + .36, 64, HUB.z - .24, 90, .72F, .57F, .63F);
        }
        if (DesertBusRepair.JOJA.equals(id)) {
            double retreat = ease(t, 67, 109);
            double grip = -.76 * (1 - ease(t, 61, 76));
            double step = t < 63 ? 1 - ease(t, 53, 63) : Math.sin(Math.PI * retreat);
            MountainWorksite.drawBusCrew(pose, buffers, HUB.x + .85 + offset.x + retreat * 1.9,
                    -62.02 + retreat * 1.45, 90 - 180 * ease(t, 66, 82),
                    t / 20, Mth.clamp((t - 87) / 20, 0, 1.13F),
                    grip, step, ease(t, 64, 86) * (1 - ease(t, 103, 117)), ease(t, 118, 143));
            MountainWorksite.drawStone(pose, buffers, Blocks.LANTERN.defaultBlockState(),
                    -59.5, 64, -62.6, 0, 1, 1, 1);
        }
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
                double x = HUB.x - .8 + i * .85;
                MinecartRepairArt.moveHelper("bus_helper_" + i, colors[i], new Vec3(x, 64, -60.0),
                        new Vec3(x, 64, -62.35 + (i % 2) * .42), t, 4 + i * 5, HUB);
            }
            if (t > 25 && t < SEATED && t % 4 == 0) {
                Vec3 rim = HUB.add(wheelOffset(t, id));
                mc.level.addParticle(ParticleTypes.END_ROD, rim.x, rim.y + .24, rim.z + .23, 0, .035, 0);
            }
        }
        if (t == 99) MountainWorksite.sound((DesertBusRepair.JOJA.equals(id) ? ModSounds.CLANK : ModSounds.JUNIMO_MEEP1).get(), HUB, .75F);
        if (t == TEST) MountainWorksite.sound(ModSounds.STADIUM_BUS_DRIVE_OFF.get(), HUB, .55F);
        if (t >= TEST - 8 && t < 180 && t % 5 == 0)
            mc.level.addParticle(ParticleTypes.SMOKE, -55.97 - travel(0), 64.42, -63.95, .045, .035, 0);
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
