package com.stardew.craft.client.cutscene;

import com.mojang.math.Axis;
import com.stardew.craft.StardewCraft;
import com.stardew.craft.cutscene.command.EventCommand;
import com.stardew.craft.cutscene.runtime.EventPlayer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.Sheets;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.client.model.data.ModelData;

@EventBusSubscriber(modid = StardewCraft.MODID, value = Dist.CLIENT)
public final class EmilyCampingTent {
    private static final Vec3 CENTRE = new Vec3(-228, 68, 16.35);
    private static final Vec3 BEDROLL_CENTRE = new Vec3(-230.75, 68, 17.9);
    private static final ModelResourceLocation BEDROLL = model("bedroll");
    private static final ModelResourceLocation CLOSED = model("tent_closed");
    private static final ModelResourceLocation OPEN = model("tent_open");
    private static final ModelResourceLocation FLAP = model("tent_flap");
    private static final int DOOR_TICKS = 9;
    private static float startOpening;
    private static boolean open;
    private static int doorStarted;
    private static int shakeStopped = -1;
    private static int shakeStarted = -1;

    private EmilyCampingTent() {}

    private static ModelResourceLocation model(String name) {
        return new ModelResourceLocation(ResourceLocation.fromNamespaceAndPath(
                StardewCraft.MODID, "event/emily_camp/" + name), "standalone");
    }

    private static float opening(float time) {
        float t = net.minecraft.util.Mth.clamp((time - doorStarted) / DOOR_TICKS, 0, 1);
        return net.minecraft.util.Mth.lerp(t * t * (3 - 2 * t), startOpening, open ? 1 : 0);
    }

    public record Cue(String action) implements EventCommand {
        @Override public void start(EventPlayer player) {
            switch (action) {
                case "pitch" -> {
                    open = false;
                    startOpening = 0;
                    doorStarted = player.presentationTick();
                    shakeStopped = -1;
                    shakeStarted = -1;
                    EmilyCampingFire.start(player);
                }
                case "close", "open" -> {
                    startOpening = opening(player.presentationTick());
                    open = action.equals("open");
                    doorStarted = player.presentationTick();
                }
                case "shake" -> { shakeStarted = player.presentationTick(); shakeStopped = -1; }
                case "still" -> shakeStopped = player.presentationTick();
                default -> throw new IllegalArgumentException("Unknown camping tent cue " + action);
            }
        }
        @Override public void tick(EventPlayer player) {}
        @Override public boolean isComplete() { return true; }
    }

    @SubscribeEvent public static void render(RenderLevelStageEvent event) {
        var story = EventPlayer.get();
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_ENTITIES || !story.isRunning()
                || !"emily_ten_hearts_camping".equals(story.currentEvent().id())) return;
        var mc = Minecraft.getInstance();
        if (mc.level == null) return;
        var pose = event.getPoseStack();
        var offset = CENTRE.subtract(event.getCamera().getPosition());
        var buffers = mc.renderBuffers().bufferSource();
        pose.pushPose();
        pose.translate(offset.x, offset.y, offset.z);
        pose.mulPose(Axis.YP.rotationDegrees(180));
        float time = story.presentationTick() + event.getPartialTick().getGameTimeDeltaPartialTick(false);
        if (shakeStarted >= 0) {
            float age = time - shakeStarted;
            float release = shakeStopped < 0 ? 1 : net.minecraft.util.Mth.clamp(1 - (time - shakeStopped) / 6, 0, 1);
            pose.mulPose(Axis.ZP.rotationDegrees((float) (1.25 * Math.sin(age * .53) * Math.exp(-age * .065) * release)));
        }
        pose.scale(2, 2, 2);
        pose.translate(-0.5, 0, -0.5);
        float aperture = opening(time);
        var renderer = mc.getBlockRenderer().getModelRenderer();
        int light = LevelRenderer.getLightColor(mc.level, BlockPos.containing(CENTRE).above().south());
        var fabric = buffers.getBuffer(Sheets.cutoutBlockSheet());
        renderer.renderModel(pose.last(), fabric, Blocks.AIR.defaultBlockState(),
                mc.getModelManager().getModel(aperture == 0 ? CLOSED : OPEN), 1, 1, 1,
                light, OverlayTexture.NO_OVERLAY, ModelData.EMPTY, RenderType.cutout());
        if (aperture > 0 && aperture < 1) {
            // The hem swings out while the cloth gathers under the tied roll.
            pose.pushPose();
            pose.translate(.5, 31.0 / 32, .5 - 23.0 / 32);
            pose.mulPose(Axis.XP.rotationDegrees((float) (12 * Math.sin(Math.PI * aperture))));
            pose.scale(1, 1 - aperture, 1);
            pose.translate(-.5, -31.0 / 32, -.5 + 23.0 / 32);
            renderer.renderModel(pose.last(), fabric, Blocks.AIR.defaultBlockState(), mc.getModelManager().getModel(FLAP),
                    1, 1, 1, light, OverlayTexture.NO_OVERLAY, ModelData.EMPTY, RenderType.cutout());
            pose.popPose();
        }
        pose.popPose();
        var rollOffset = BEDROLL_CENTRE.subtract(event.getCamera().getPosition());
        pose.pushPose();
        pose.translate(rollOffset.x, rollOffset.y, rollOffset.z);
        pose.mulPose(Axis.YP.rotationDegrees(180));
        pose.translate(-0.5, 0, -0.5);
        mc.getBlockRenderer().getModelRenderer().renderModel(pose.last(), buffers.getBuffer(Sheets.cutoutBlockSheet()),
                Blocks.AIR.defaultBlockState(), mc.getModelManager().getModel(BEDROLL), 1, 1, 1,
                LevelRenderer.getLightColor(mc.level, BlockPos.containing(BEDROLL_CENTRE)),
                OverlayTexture.NO_OVERLAY, ModelData.EMPTY, RenderType.cutout());
        pose.popPose();
        EmilyCampingFire.render(event, mc, buffers);
        buffers.endBatch(Sheets.cutoutBlockSheet());
    }
}
