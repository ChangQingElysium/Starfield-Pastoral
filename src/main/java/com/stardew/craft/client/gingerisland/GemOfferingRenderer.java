package com.stardew.craft.client.gingerisland;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.stardew.craft.blockentity.GingerIslandGemPedestalBlockEntity;
import com.stardew.craft.blockentity.ModBlockEntities;
import com.stardew.craft.gingerisland.GingerIslandGemPedestalBlock;
import com.stardew.craft.gingerisland.GingerIslandStateDecorBlock;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.entity.ItemRenderer;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import com.stardew.craft.port.net.neoforged.fml.common.EventBusSubscriber;
import net.minecraftforge.client.event.EntityRenderersEvent;

/** The five gems have authored block models. Other SDV Objects keep their own inventory sprite. */
@SuppressWarnings("removal")
@EventBusSubscriber(modid = "stardewcraft", bus = EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class GemOfferingRenderer implements BlockEntityRenderer<GingerIslandGemPedestalBlockEntity> {
    private final ItemRenderer items;

    public GemOfferingRenderer(BlockEntityRendererProvider.Context context) { items = context.getItemRenderer(); }

    @SubscribeEvent public static void register(EntityRenderersEvent.RegisterRenderers event) {
        event.registerBlockEntityRenderer(ModBlockEntities.GINGER_GEM_PEDESTAL.get(), GemOfferingRenderer::new);
    }

    @Override public void render(GingerIslandGemPedestalBlockEntity stand, float partialTick, PoseStack pose,
            MultiBufferSource buffer, int light, int overlay) {
        var item = stand.offering();
        if (item.isEmpty() || GingerIslandGemPedestalBlock.gemFor(item) != GingerIslandStateDecorBlock.Gem.EMPTY) return;
        pose.pushPose();
        pose.translate(.5, 1.35, .5);
        pose.mulPose(Axis.YP.rotationDegrees(-stand.getBlockState().getValue(GingerIslandStateDecorBlock.FACING).toYRot()));
        pose.scale(.48F, .48F, .48F);
        items.renderStatic(item, ItemDisplayContext.FIXED, light, overlay, pose, buffer, stand.getLevel(), 0);
        pose.popPose();
    }
}
