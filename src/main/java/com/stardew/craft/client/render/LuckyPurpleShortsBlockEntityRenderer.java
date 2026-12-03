package com.stardew.craft.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.stardew.craft.block.ModBlocks;
import com.stardew.craft.block.utility.LuckyPurpleShortsBlock;
import com.stardew.craft.blockentity.LuckyPurpleShortsBlockEntity;
import com.stardew.craft.StardewCraft;
import com.stardew.craft.client.ClientPlayerDataCache;
import com.stardew.craft.core.ModDimensions;
import com.stardew.craft.event.LuckyPurpleShortsWorldEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.ItemBlockRenderTypes;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.ModelBlockRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import com.stardew.craft.port.net.neoforged.fml.common.EventBusSubscriber;
import com.stardew.craft.port.net.neoforged.neoforge.client.event.ClientTickEvent;
import javax.annotation.Nonnull;

@EventBusSubscriber(modid = StardewCraft.MODID, value = Dist.CLIENT)
@SuppressWarnings("deprecation")
public class LuckyPurpleShortsBlockEntityRenderer implements BlockEntityRenderer<LuckyPurpleShortsBlockEntity> {
    public LuckyPurpleShortsBlockEntityRenderer(BlockEntityRendererProvider.Context context) {
    }

    @SubscribeEvent
    public static void hideCollectedRanchShorts(ClientTickEvent.Post event) {
        var level = Minecraft.getInstance().level;
        var pos = LuckyPurpleShortsWorldEvents.MARNIE_SHORTS_POS;
        // A vanilla interaction acknowledgement or chunk resend can restore the shared block after the personal air update.
        if (level != null && level.dimension() == ModDimensions.STARDEW_VALLEY && level.hasChunkAt(pos)
                && ClientPlayerDataCache.hasMailFlag(LuckyPurpleShortsWorldEvents.MARNIE_PICKED_FLAG)
                && level.getBlockState(pos).is(ModBlocks.LUCKY_PURPLE_SHORTS.get())) {
            level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
        }
    }

    @Override
        public void render(@Nonnull LuckyPurpleShortsBlockEntity blockEntity, float partialTick, @Nonnull PoseStack poseStack,
                                           @Nonnull MultiBufferSource buffer, int packedLight, int packedOverlay) {
        Level level = blockEntity.getLevel();
        if (level == null) {
            return;
        }
        long gameTime = level.getGameTime();
        float age = gameTime + partialTick;
        float bob = Mth.sin(age * 0.12F) * 0.10F;
        float rotation = age * 3.0F;

        poseStack.pushPose();
        poseStack.translate(0.5D, 0.20D + bob, 0.5D);
        poseStack.mulPose(Axis.YP.rotationDegrees(rotation));
        poseStack.scale(0.9F, 0.9F, 0.9F);
        poseStack.translate(-0.5D, 0.0D, -0.5D);

        BlockState renderState = ModBlocks.LUCKY_PURPLE_SHORTS.get().defaultBlockState()
                .setValue(LuckyPurpleShortsBlock.FACING, Direction.NORTH);
        Minecraft minecraft = Minecraft.getInstance();
        BakedModel model = minecraft.getBlockRenderer().getBlockModel(renderState);
        ModelBlockRenderer renderer = minecraft.getBlockRenderer().getModelRenderer();
        RenderType renderType = ItemBlockRenderTypes.getRenderType(renderState, false);
        SpatialBlockModelRenderer.render(renderer,
            level,
            model,
                renderState,
            blockEntity.getBlockPos(),
                poseStack,
            buffer.getBuffer(renderType),
            true,
            RandomSource.create(0L),
            0L,
            packedOverlay
        );
        poseStack.popPose();
    }
}