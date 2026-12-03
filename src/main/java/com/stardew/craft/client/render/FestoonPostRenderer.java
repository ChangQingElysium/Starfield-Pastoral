package com.stardew.craft.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.stardew.craft.block.decor.FestoonPostBlock;
import com.stardew.craft.blockentity.ModBlockEntities;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import com.stardew.craft.port.net.neoforged.fml.common.EventBusSubscriber;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.client.event.ModelEvent;

@EventBusSubscriber(modid = "stardewcraft", bus = EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class FestoonPostRenderer implements BlockEntityRenderer<FestoonPostBlock.Anchor> , com.stardew.craft.port.net.neoforged.neoforge.client.extensions.IBlockEntityRendererExtension<FestoonPostBlock.Anchor> {
    private static final ModelResourceLocation[] SPANS = new ModelResourceLocation[FestoonPostBlock.MAX_SPAN + 1];
    private static final Direction[] OWNED = {Direction.EAST, Direction.SOUTH};

    @SubscribeEvent
    public static void models(ModelEvent.RegisterAdditional event) {
        for (int n = 1; n < SPANS.length; n++) {
            SPANS[n] = new ModelResourceLocation(new ResourceLocation("stardewcraft", "block/festoon_post/span_" + n), "standalone");
            event.register(SPANS[n]);
        }
    }

    @SubscribeEvent
    public static void register(EntityRenderersEvent.RegisterRenderers event) {
        event.registerBlockEntityRenderer(ModBlockEntities.DESERT_FESTOON_POST.get(), context -> new FestoonPostRenderer());
    }

    @Override
    public AABB getRenderBoundingBox(FestoonPostBlock.Anchor anchor) {
        return new AABB(anchor.getBlockPos()).expandTowards(FestoonPostBlock.MAX_SPAN, 6, FestoonPostBlock.MAX_SPAN);
    }

    @Override
    public void render(FestoonPostBlock.Anchor anchor, float partial, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        var level = anchor.getLevel();
        if (level == null) return;
        var pos = anchor.getBlockPos();
        var mc = Minecraft.getInstance();
        for (Direction direction : OWNED) {
            int length = FestoonPostBlock.span(level, pos, direction);
            if (length == 0) continue;
            pose.pushPose();
            pose.translate(.5, 0, .5);
            if (direction == Direction.SOUTH) pose.mulPose(Axis.YP.rotationDegrees(-90));
            // Long native JSON elements are authored at 1:8 to fit the vanilla bake bounds.
            pose.scale(8, 8, 8);
            int wireLight = LevelRenderer.getLightColor(level, pos.relative(direction, length / 2).above(5));
            mc.getBlockRenderer().getModelRenderer().renderModel(pose.last(),
                    buffers.getBuffer(RenderType.entityCutoutNoCull(TextureAtlas.LOCATION_BLOCKS)), null,
                    mc.getModelManager().getModel(SPANS[length]), 1, 1, 1, wireLight, overlay);
            pose.popPose();
        }
    }
}
