package com.stardew.craft.client.render;

import com.stardew.craft.blockentity.TrashBinBlockEntity;
import com.stardew.craft.client.model.block.TrashBinGeoModel;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.world.phys.AABB;

public class TrashBinBlockEntityRenderer extends StardewGeoBlockRenderer<TrashBinBlockEntity> implements com.stardew.craft.port.net.neoforged.neoforge.client.extensions.IBlockEntityRendererExtension<TrashBinBlockEntity> {
    public TrashBinBlockEntityRenderer(BlockEntityRendererProvider.Context context) {
        super(new TrashBinGeoModel());
    }

    @Override
    public AABB getRenderBoundingBox(TrashBinBlockEntity bin) {
        return bin.getRenderBoundingBox();
    }
}
