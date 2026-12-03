package com.stardew.craft.client.cutscene;

import com.stardew.craft.StardewCraft;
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
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import com.stardew.craft.port.net.neoforged.fml.common.EventBusSubscriber;
import net.minecraftforge.client.event.ModelEvent;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.client.model.data.ModelData;

/** Scene-owned Java block geometry. No permanent blocks or inventory items are created. */
@EventBusSubscriber(modid = StardewCraft.MODID, value = Dist.CLIENT)
public final class SamBeachStage {
    private static final ModelResourceLocation MODEL = new ModelResourceLocation(
            new ResourceLocation(StardewCraft.MODID, "event/sam_three_hearts/beach_toys"), "standalone");
    private static Vec3 origin;

    private SamBeachStage() {}

    public static void place(boolean visible, Vec3 position) {
        origin = visible ? position : null;
    }

    @SubscribeEvent
    public static void render(RenderLevelStageEvent event) {
        if (origin == null || event.getStage() != RenderLevelStageEvent.Stage.AFTER_ENTITIES) return;
        var story = EventPlayer.get();
        if (!story.isRunning() || !"sam_shore_three_hearts".equals(story.currentEvent().id())) {
            origin = null;
            return;
        }
        var mc = Minecraft.getInstance();
        if (mc.level == null) return;
        var offset = origin.subtract(event.getCamera().getPosition());
        var pose = event.getPoseStack();
        pose.pushPose();
        pose.translate(offset.x, offset.y, offset.z);
        var buffers = mc.renderBuffers().bufferSource();
        mc.getBlockRenderer().getModelRenderer().renderModel(pose.last(),
                buffers.getBuffer(Sheets.cutoutBlockSheet()), Blocks.SAND.defaultBlockState(),
                mc.getModelManager().getModel(MODEL), 1, 1, 1,
                LevelRenderer.getLightColor(mc.level, BlockPos.containing(origin).above()),
                OverlayTexture.NO_OVERLAY, ModelData.EMPTY, RenderType.cutout());
        pose.popPose();
    }

    @EventBusSubscriber(modid = StardewCraft.MODID, bus = EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
    public static final class Models {
        @SubscribeEvent public static void register(ModelEvent.RegisterAdditional event) {
            event.register(MODEL);
        }
    }
}
