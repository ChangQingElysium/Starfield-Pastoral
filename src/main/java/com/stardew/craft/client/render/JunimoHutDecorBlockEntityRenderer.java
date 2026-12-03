package com.stardew.craft.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.stardew.craft.block.decor.MapDecorStaticBlock;
import com.stardew.craft.blockentity.JunimoHutDecorBlockEntity;
import com.stardew.craft.client.model.block.JunimoHutDecorGeoModel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.state.BlockState;
import javax.annotation.Nonnull;

@SuppressWarnings("null")
public class JunimoHutDecorBlockEntityRenderer extends StardewGeoBlockRenderer<JunimoHutDecorBlockEntity> {
    public JunimoHutDecorBlockEntityRenderer(BlockEntityRendererProvider.Context context) {
        super(new JunimoHutDecorGeoModel());
    }

    @Override
    public void render(JunimoHutDecorBlockEntity animatable, float partialTick, PoseStack poseStack, MultiBufferSource bufferSource, int packedLight, int packedOverlay) {
        BlockState state = animatable.getBlockState();
        if (state.hasProperty(MapDecorStaticBlock.PART)
            && state.getValue(MapDecorStaticBlock.PART) != MapDecorStaticBlock.Part.MAIN) {
            return;
        }

        Direction facing = state.hasProperty(MapDecorStaticBlock.FACING)
            ? state.getValue(MapDecorStaticBlock.FACING)
            : Direction.NORTH;

        poseStack.pushPose();
        poseStack.translate(0.5D, 0.0D, 0.5D);
        poseStack.mulPose(Axis.YP.rotationDegrees(-facing.toYRot() + 180.0F));
        poseStack.translate(-0.5D, 0.0D, -0.5D);
        super.render(animatable, partialTick, poseStack, bufferSource, packedLight, packedOverlay);
        poseStack.popPose();
    }

    /** 小屋叶冠是一层层单面叶片：只画正面（同 Blockbench “渲染面 = 外面”），不剔背面时叶片反面又暗又反，叶冠看着一团乱。 */
    @Override
    public net.minecraft.client.renderer.RenderType getRenderType(JunimoHutDecorBlockEntity entity, net.minecraft.resources.ResourceLocation texture,
                                                                   MultiBufferSource buffers, float partialTick) {
        return net.minecraft.client.renderer.RenderType.entityCutout(texture);
    }

    @Override
    protected void rotateBlock(@Nonnull Direction facing, @Nonnull PoseStack poseStack) {
        // Rotation is already handled in render()
    }
}
