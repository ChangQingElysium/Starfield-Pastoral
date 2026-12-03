package com.stardew.craft.block.decor;

import net.minecraft.world.phys.Vec3;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

/** A three-row bed whose foot posts carry the frame and whose pillows select sleeping positions. */
public class ThreeRowBedBlock extends BedDecorBlock {
    private final int outerLane;

    public ThreeRowBedBlock(Properties properties, String modelId, boolean doubleBed) {
        super(properties, modelId, doubleBed);
        outerLane = doubleBed ? 2 : 1;
    }

    @Override
    public Vec3 sleepPosition(BlockPos pos, BlockState state) {
        Vec3 center = super.sleepPosition(pos, state);
        return outerLane == 1 ? center.relative(state.getValue(FACING).getClockWise(), 0.5) : center;
    }

    @Override protected boolean usesAuthoredShape() { return true; }
    @Override public double sleepYOffset() { return 14.0 / 16.0; }

    @Override protected int pillowRow() { return 2; }
    @Override protected int secondPillowColumn() { return isDoubleBed() ? outerLane : 0; }

    @Override
    protected boolean canPlaceAtFacing(Level level, BlockPos pos, Direction facing, BlockPlaceContext context) {
        if (!super.canPlaceAtFacing(level, pos, facing, context)) return false;
        for (int x = 0; x <= outerLane; x += outerLane) {
            for (int z = 0; z <= 2; z += 2) {
                CellOffset foot = new CellOffset(x, 0, z).rotateY(facing);
                if (!Block.canSupportCenter(level, pos.offset(foot.dx(), -1, foot.dz()), Direction.UP)) return false;
            }
        }
        return true;
    }
}
