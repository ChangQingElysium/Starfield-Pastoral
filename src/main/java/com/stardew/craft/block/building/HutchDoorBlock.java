package com.stardew.craft.block.building;

import com.stardew.craft.blockentity.HutchDoorBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockSetType;

public final class HutchDoorBlock extends DoorBlock implements EntityBlock {
    public HutchDoorBlock(Properties properties) {
        super(BlockSetType.OAK, properties);
    }

    @Override
    public RenderShape getRenderShape(BlockState state) {
        return RenderShape.ENTITYBLOCK_ANIMATED;
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new HutchDoorBlockEntity(pos, state);
    }
}
