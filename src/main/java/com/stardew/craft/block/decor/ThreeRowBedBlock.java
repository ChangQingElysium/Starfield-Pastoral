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
    private final int secondPillow;
    private final double sleeperHeight;

    public ThreeRowBedBlock(Properties properties, String modelId, boolean doubleBed) {
        this(properties, modelId, doubleBed, doubleBed ? 2 : 0, 14.0 / 16.0);
    }

    public ThreeRowBedBlock(Properties properties, String modelId, boolean doubleBed,
                            int secondPillow, double sleeperHeight) {
        super(properties, modelId, doubleBed);
        outerLane = doubleBed ? 2 : 1;
        this.secondPillow = secondPillow;
        this.sleeperHeight = sleeperHeight;
    }

    @Override
    public Vec3 sleepPosition(BlockPos pos, BlockState state) {
        Vec3 center = super.sleepPosition(pos, state);
        return outerLane == 1 ? center.relative(state.getValue(FACING).getClockWise(), 0.5) : center;
    }

    @Override protected boolean usesAuthoredShape() { return true; }
    @Override public double sleepYOffset() { return sleeperHeight; }

    @Override protected int pillowRow() { return 2; }
    @Override protected int secondPillowColumn() { return secondPillow; }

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
