package com.stardew.craft.gingerisland;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

public final class IslandStoveBlock extends IslandFlameBlock {
    public IslandStoveBlock(Properties properties, String model) {
        super(properties, model, true, new Vec3(1, 8.0 / 16, 5.0 / 16));
    }

    @Override
    protected boolean canPlaceAtFacing(Level level, BlockPos pos, Direction facing, BlockPlaceContext context) {
        BlockPos first = pos.below();
        BlockPos second = first.relative(facing.getClockWise());
        return level.getBlockState(first).isFaceSturdy(level, first, Direction.UP)
                && level.getBlockState(second).isFaceSturdy(level, second, Direction.UP)
                && super.canPlaceAtFacing(level, pos, facing, context);
    }
}
