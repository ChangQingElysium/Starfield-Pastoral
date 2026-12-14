package com.stardew.craft.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.stardew.craft.block.utility.UtilityMachineRenderState;
import com.stardew.craft.blockentity.AutoPetterBlockEntity;
import com.stardew.craft.client.model.block.AutoPetterGeoModel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.world.phys.AABB;

public class AutoPetterBlockEntityRenderer extends StardewGeoBlockRenderer<AutoPetterBlockEntity> implements com.stardew.craft.port.net.neoforged.neoforge.client.extensions.IBlockEntityRendererExtension<AutoPetterBlockEntity> {
    public AutoPetterBlockEntityRenderer(BlockEntityRendererProvider.Context context) {
        super(new AutoPetterGeoModel());
    }

    @Override
    public void render(AutoPetterBlockEntity entity, float partialTick, PoseStack stack,
                       MultiBufferSource buffers, int light, int overlay) {
        if (UtilityMachineRenderState.rendersDynamicBody(entity.getBlockState())) {
            super.render(entity, partialTick, stack, buffers, light, overlay);
        }
    }

    @Override
    public AABB getRenderBoundingBox(AutoPetterBlockEntity entity) {
        return entity.getRenderBoundingBox();
    }
}
