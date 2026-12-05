package com.stardew.craft.client.render;

import com.stardew.craft.port.net.neoforged.neoforge.client.extensions.IBlockEntityRendererExtension;

import com.stardew.craft.blockentity.LargeFireplaceBlockEntity;
import com.stardew.craft.client.model.block.LargeFireplaceGeoModel;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.world.phys.AABB;
public class LargeFireplaceBlockEntityRenderer extends StardewGeoBlockRenderer<LargeFireplaceBlockEntity> implements IBlockEntityRendererExtension<LargeFireplaceBlockEntity> {
    public LargeFireplaceBlockEntityRenderer(BlockEntityRendererProvider.Context context) {
        super(new LargeFireplaceGeoModel());
    }

    @Override
    public AABB getRenderBoundingBox(LargeFireplaceBlockEntity entity) {
        return entity.getRenderBoundingBox();
    }
}
