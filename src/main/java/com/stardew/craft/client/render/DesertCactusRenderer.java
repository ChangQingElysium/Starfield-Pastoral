package com.stardew.craft.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.stardew.craft.StardewCraft;
import com.stardew.craft.blockentity.ModBlockEntities;
import com.stardew.craft.festival.desert.DesertCactusBlock;
import com.stardew.craft.item.ModItems;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.*;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.*;
import net.minecraft.world.level.block.state.properties.*;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import com.stardew.craft.port.net.neoforged.fml.common.EventBusSubscriber;
import net.minecraftforge.client.event.*;
import net.minecraftforge.client.extensions.common.*;
import com.stardew.craft.port.net.neoforged.neoforge.client.extensions.common.RegisterClientExtensionsEvent;

@EventBusSubscriber(modid=StardewCraft.MODID, bus=EventBusSubscriber.Bus.MOD, value=Dist.CLIENT)
public final class DesertCactusRenderer implements BlockEntityRenderer<DesertCactusBlock.Plant> {
    private static final ModelResourceLocation[][] PARTS = {new ModelResourceLocation[16],new ModelResourceLocation[24],new ModelResourceLocation[24]};
    @SubscribeEvent public static void models(ModelEvent.RegisterAdditional event) {
        String[] names={"pot","stem","crown"};
        for (int k=0;k<names.length;k++) for (int i=0;i<PARTS[k].length;i++) {
            PARTS[k][i]=new ModelResourceLocation(new ResourceLocation(StardewCraft.MODID,
                    "block/festival/free_cactus/"+names[k]+"/"+(i<10?"0":"")+i), "standalone");
            event.register(PARTS[k][i]);
        }
    }
    @SubscribeEvent public static void bind(EntityRenderersEvent.RegisterRenderers event) {
        event.registerBlockEntityRenderer(ModBlockEntities.DESERT_CACTUS.get(),ctx->new DesertCactusRenderer());
    }
    @SubscribeEvent public static void items(RegisterClientExtensionsEvent event) {
        event.registerItem(new IClientItemExtensions() {
            private final BlockEntityWithoutLevelRenderer renderer=new BlockEntityWithoutLevelRenderer(
                    Minecraft.getInstance().getBlockEntityRenderDispatcher(),Minecraft.getInstance().getEntityModels()) {
                @Override public void renderByItem(ItemStack stack,ItemDisplayContext context,PoseStack pose,MultiBufferSource buffers,int light,int overlay) {
                    pose.pushPose();
                    int design=DesertCactusBlock.design(stack);
                    draw(pose,buffers,light,overlay,0,design%16);
                    pose.translate(0,.5,0);draw(pose,buffers,light,overlay,1,design/16%24);
                    pose.translate(0,1,0);draw(pose,buffers,light,overlay,2,design/384);
                    pose.popPose();
                }
            };
            @Override public BlockEntityWithoutLevelRenderer getCustomRenderer() {return renderer;}
        },ModItems.DESERT_CACTUS.get());
    }
    @Override public void render(DesertCactusBlock.Plant plant,float partial,PoseStack pose,MultiBufferSource buffers,int light,int overlay) {
        var state=plant.getBlockState();
        int design=plant.design;
        pose.pushPose();pose.translate(.5,0,.5);
        pose.mulPose(Axis.YP.rotationDegrees(180-state.getValue(BlockStateProperties.HORIZONTAL_FACING).toYRot()));
        pose.translate(-.5,0,-.5);
        if (state.getValue(BlockStateProperties.DOUBLE_BLOCK_HALF)==DoubleBlockHalf.LOWER) {
            draw(pose,buffers,light,overlay,0,design%16);
            pose.translate(0,.5,0);draw(pose,buffers,light,overlay,1,design/16%24);
        } else {
            pose.translate(0,.5,0);draw(pose,buffers,light,overlay,2,design/384);
        }
        pose.popPose();
    }
    private static void draw(PoseStack pose,MultiBufferSource buffers,int light,int overlay,int component,int index) {
        var mc=Minecraft.getInstance();
        mc.getBlockRenderer().getModelRenderer().renderModel(pose.last(),buffers.getBuffer(RenderType.entityCutoutNoCull(TextureAtlas.LOCATION_BLOCKS)),
                null,mc.getModelManager().getModel(PARTS[component][index]),1,1,1,light,overlay);
    }
}
