package com.stardew.craft.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.stardew.craft.block.decor.MapDecorStaticBlock;
import com.stardew.craft.blockentity.ScarecrowBlockEntity;
import com.stardew.craft.item.cosmetic.StardewHatItem;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.world.phys.AABB;

public final class RarecrowHatRenderer implements BlockEntityRenderer<ScarecrowBlockEntity>, com.stardew.craft.port.net.neoforged.neoforge.client.extensions.IBlockEntityRendererExtension<ScarecrowBlockEntity> {
    @Override
    public AABB getRenderBoundingBox(ScarecrowBlockEntity scarecrow) {
        return new AABB(scarecrow.getBlockPos()).inflate(.3, 0, .3).expandTowards(0, 2, 0);
    }

    @Override
    public void render(ScarecrowBlockEntity scarecrow, float partialTick, PoseStack pose,
                       MultiBufferSource buffers, int light, int overlay) {
        if (!(scarecrow.getHat().getItem() instanceof StardewHatItem hat)) return;
        var facing = scarecrow.getBlockState().getValue(MapDecorStaticBlock.FACING);
        pose.pushPose();
        pose.translate(.5, 23 / 16.0, .5);
        pose.mulPose(Axis.YP.rotationDegrees(180 - facing.toYRot()));
        pose.scale(1.12f, -1.12f, -1.12f);
        BlockbenchElementRenderer.renderHat(hat, pose, buffers, light, overlay);
        pose.popPose();
    }
}
