package com.stardew.craft.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.stardew.craft.block.decor.MapDecorStaticBlock;
import com.stardew.craft.blockentity.FairStrengthTesterBlockEntity;
import com.stardew.craft.client.model.block.FairStrengthTesterGeoModel;
import com.stardew.craft.client.model.nativebb.BlockbenchFrame;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.block.state.BlockState;

import javax.annotation.Nonnull;

@SuppressWarnings("null")
public class FairStrengthTesterBlockEntityRenderer extends StardewGeoBlockRenderer<FairStrengthTesterBlockEntity> implements com.stardew.craft.port.net.neoforged.neoforge.client.extensions.IBlockEntityRendererExtension<FairStrengthTesterBlockEntity> {
    private static final Component SIGN = Component.translatable("stardewcraft.fair.strength.sign");

    private final FairStrengthMalletRenderer mallet;

    public FairStrengthTesterBlockEntityRenderer(BlockEntityRendererProvider.Context context) {
        super(new FairStrengthTesterGeoModel());
        mallet = new FairStrengthMalletRenderer(context);
    }

    @Override
    public void render(FairStrengthTesterBlockEntity animatable, float partialTick, PoseStack poseStack,
                       MultiBufferSource bufferSource, int packedLight, int packedOverlay) {
        BlockState state = animatable.getBlockState();
        if (state.hasProperty(MapDecorStaticBlock.PART)
            && state.getValue(MapDecorStaticBlock.PART) != MapDecorStaticBlock.Part.MAIN) {
            return;
        }

        Direction facing = state.hasProperty(MapDecorStaticBlock.FACING)
            ? state.getValue(MapDecorStaticBlock.FACING)
            : Direction.NORTH;

        if (animatable.operator() != null && animatable.getLevel() != null
                && animatable.getLevel().getPlayerByUUID(animatable.operator()) instanceof net.minecraft.client.player.AbstractClientPlayer player) {
            var pos = animatable.getBlockPos();
            poseStack.pushPose();
            poseStack.translate(-pos.getX(), -pos.getY(), -pos.getZ());
            mallet.draw(player, FairStrengthSwing.sample(player, animatable, partialTick),
                    poseStack, bufferSource, packedLight, packedOverlay);
            poseStack.popPose();
        }

        poseStack.pushPose();
        poseStack.translate(0.5D, 0.0D, 0.5D);
        poseStack.mulPose(Axis.YP.rotationDegrees(-facing.toYRot()));
        poseStack.translate(-0.5D, 0.0D, -0.5D);
        super.render(animatable, partialTick, poseStack, bufferSource, packedLight, packedOverlay);
        poseStack.popPose();
    }

    @Override
    public net.minecraft.world.phys.AABB getRenderBoundingBox(FairStrengthTesterBlockEntity machine) {
        return machine.getRenderBoundingBox();
    }

    @Override
    protected boolean visible(FairStrengthTesterBlockEntity machine, BlockbenchFrame frame, int bone) {
        return !frame.under(bone, "lettering") || usesPaintedLetters();
    }

    private boolean usesPaintedLetters() {
        return "STRENGTH".equals(SIGN.getString());
    }

    @Override
    protected void renderExtras(FairStrengthTesterBlockEntity machine, BlockbenchFrame frame, PoseStack pose,
                                MultiBufferSource buffers, float partialTick, int light, int overlay) {
        if (usesPaintedLetters()) return;
        Font font = Minecraft.getInstance().font;
        float width = font.width(SIGN);
        if (width <= 0) return;
        float scale = Math.min(30.5F / width, 7.0F / font.lineHeight);
        pose.pushPose();
        pose.translate(4.5F, 33.0F, 3.87F);
        pose.mulPose(Axis.YP.rotationDegrees(180));
        pose.scale(scale, -scale, scale);
        font.drawInBatch(SIGN, -width / 2, -font.lineHeight / 2F, 0xFFF46950, false,
            pose.last().pose(), buffers, Font.DisplayMode.NORMAL, 0, light);
        pose.popPose();
    }

    @Override
    protected void rotateBlock(@Nonnull Direction facing, @Nonnull PoseStack poseStack) {
    }
}
