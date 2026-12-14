package com.stardew.craft.blockentity;

import com.stardew.craft.block.decor.FurniturePillarBlock;
import net.minecraft.world.level.block.Block;
import com.stardew.craft.model.AnimatedModel;
import com.stardew.craft.model.ModelAnimation;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;

public class PillarGeoBlockEntity extends net.minecraft.world.level.block.entity.BlockEntity implements AnimatedModel {

    public PillarGeoBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.PILLAR_GEO.get(), pos, state);
    }

    @Override
    public void onLoad() {
        super.onLoad();
        BlockState root = getBlockState();
        if (level == null || level.isClientSide) return;
        if (root.getBlock() instanceof com.stardew.craft.block.decor.GalaxyPillarBlock pillar) {
            level.scheduleTick(worldPosition, pillar, 1);
            return;
        }
        if (!(root.getBlock() instanceof FurniturePillarBlock.Gold gold)) return;
        for (int height = 1; height <= 2; height++) {
            BlockPos pos = worldPosition.above(height);
            BlockState old = level.getBlockState(pos);
            if (!old.is(gold) || old.getValue(FurniturePillarBlock.PART) != FurniturePillarBlock.Part.EXTENSION
                    || old.getValue(FurniturePillarBlock.FACING) != root.getValue(FurniturePillarBlock.FACING)) break;
            if (old.getValue(FurniturePillarBlock.HEIGHT_INDEX) == 0) {
                level.setBlock(pos, gold.displayStateAt(root, pos.subtract(worldPosition)), Block.UPDATE_CLIENTS);
            }
        }
    }

    @Override
    public ModelAnimation modelAnimation(boolean moving, float partialTick) {
        return ModelAnimation.loop("idle");
    }

    @SuppressWarnings("null")
    public AABB getRenderBoundingBox() {
        return new AABB(worldPosition).inflate(1.0);
    }
}
