package com.stardew.craft.client.festival;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.stardew.craft.StardewCraft;
import com.stardew.craft.cutscene.runtime.EventPlayer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.Sheets;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ModelEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;

/** The four catches appear on the ice only during winter8's afterIceFishing scene. */
@EventBusSubscriber(modid = StardewCraft.MODID, value = Dist.CLIENT)
public final class IceFishingCatchScene {
    private record Catch(BlockPos foot, double periodTicks) {
        // Source coordinates mark the top of a 16×32 sprite. Its lower tile rests on the ice.
        Catch(int sourceX, int sourceY, int frameMillis) {
            this(new BlockPos(sourceX - 181, 64, sourceY + 1 + 22), 3 * frameMillis / 50.0);
        }
    }

    private static final Catch[] CATCHES = {
            new Catch(68, 30, 500), new Catch(74, 30, 510),
            new Catch(67, 36, 490), new Catch(76, 35, 500)
    };
    private static final ModelResourceLocation BOX = model("box");
    private static final ModelResourceLocation REAR_TAIL = model("rear_tail");
    private static final ModelResourceLocation FRONT_TAIL = model("front_tail");

    private static ModelResourceLocation model(String part) {
        return ModelResourceLocation.standalone(ResourceLocation.fromNamespaceAndPath(
                StardewCraft.MODID, "event/ice_fishing_catch/" + part));
    }

    @EventBusSubscriber(modid = StardewCraft.MODID, bus = EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
    public static final class Models {
        @SubscribeEvent public static void register(ModelEvent.RegisterAdditional event) {
            event.register(BOX);
            event.register(REAR_TAIL);
            event.register(FRONT_TAIL);
        }
    }

    @SubscribeEvent public static void render(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_ENTITIES) return;
        var scene = EventPlayer.get();
        if (!scene.isRunning() || !"festival_of_ice_award".equals(scene.currentEvent().id())
                || scene.getActor("fake_player") == null) return;
        var mc = Minecraft.getInstance();
        if (mc.level == null) return;
        var pose = event.getPoseStack();
        var eye = event.getCamera().getPosition();
        var buffers = mc.renderBuffers().bufferSource();
        double ticks = mc.level.getGameTime() + event.getPartialTick().getGameTimeDeltaPartialTick(false);
        for (var catchBox : CATCHES) {
            BlockPos foot = catchBox.foot();
            int light = LevelRenderer.getLightColor(mc.level, foot);
            double phase = 2 * Math.PI * (ticks % catchBox.periodTicks()) / catchBox.periodTicks();
            pose.pushPose();
            pose.translate(foot.getX() + 1 - eye.x, foot.getY() - eye.y, foot.getZ() + 1 - eye.z);
            pose.mulPose(Axis.YP.rotationDegrees(180));
            draw(BOX, pose, buffers, light);
            tail(REAR_TAIL, 10.7, 9.931, 12.196, -9 * Math.cos(phase), pose, buffers, light);
            tail(FRONT_TAIL, 5, 11, 5, 4 * Math.cos(phase + .55), pose, buffers, light);
            pose.popPose();
        }
        buffers.endBatch(Sheets.cutoutBlockSheet());
    }

    private static void tail(ModelResourceLocation part, double x, double y, double z, double angle,
                             PoseStack pose, MultiBufferSource buffers, int light) {
        pose.pushPose();
        pose.translate(x / 16, y / 16, z / 16);
        pose.mulPose(Axis.XP.rotationDegrees((float) angle));
        pose.translate(-x / 16, -y / 16, -z / 16);
        draw(part, pose, buffers, light);
        pose.popPose();
    }

    private static void draw(ModelResourceLocation part, PoseStack pose, MultiBufferSource buffers, int light) {
        var mc = Minecraft.getInstance();
        mc.getBlockRenderer().getModelRenderer().renderModel(pose.last(), buffers.getBuffer(Sheets.cutoutBlockSheet()),
                null, mc.getModelManager().getModel(part), 1, 1, 1, light, OverlayTexture.NO_OVERLAY);
    }
}
