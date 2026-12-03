package com.stardew.craft.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.stardew.craft.blockentity.ModBlockEntities;
import com.stardew.craft.communitycenter.block.CinemaProjectorBlock;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.Sheets;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import com.stardew.craft.port.net.neoforged.fml.common.EventBusSubscriber;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.client.event.ModelEvent;

@EventBusSubscriber(modid = "stardewcraft", value = Dist.CLIENT, bus = EventBusSubscriber.Bus.MOD)
public final class CinemaProjectorReelRenderer implements BlockEntityRenderer<CinemaProjectorBlock.Reel> {
    private static final ModelResourceLocation MODEL = new ModelResourceLocation(
            new ResourceLocation("stardewcraft", "block/cinema/projector_reel"), "standalone");

    public CinemaProjectorReelRenderer(BlockEntityRendererProvider.Context context) {}

    @SubscribeEvent public static void models(ModelEvent.RegisterAdditional event) { event.register(MODEL); }

    @SubscribeEvent public static void register(EntityRenderersEvent.RegisterRenderers event) {
        event.registerBlockEntityRenderer(ModBlockEntities.CINEMA_PROJECTOR_REEL.get(), CinemaProjectorReelRenderer::new);
    }

    @Override public void render(CinemaProjectorBlock.Reel reel, float partial, PoseStack pose,
                                 MultiBufferSource buffers, int light, int overlay) {
        var client = Minecraft.getInstance();
        pose.pushPose();
        pose.rotateAround(Axis.YP.rotationDegrees(180 - reel.getBlockState().getValue(CinemaProjectorBlock.FACING).toYRot()),
                .5f, 0, .5f);
        pose.rotateAround(Axis.XP.rotationDegrees(CinemaProjection.reelAngle(reel, partial)),
                13f / 16, 6.5f / 16, 9.5f / 16);
        client.getBlockRenderer().getModelRenderer().renderModel(pose.last(), buffers.getBuffer(Sheets.solidBlockSheet()),
                null, client.getModelManager().getModel(MODEL), 1, 1, 1, light, overlay);
        pose.popPose();
    }
}
