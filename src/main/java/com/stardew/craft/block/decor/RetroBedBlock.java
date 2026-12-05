package com.stardew.craft.block.decor;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

public final class RetroBedBlock extends ThreeRowBedBlock {
    public RetroBedBlock(Properties properties) {
        super(properties, "stardewcraft:block/decor/retro_bed", true, 2, 14.0 / 16.0);
    }

    @Override
    public Vec3 sleepPosition(BlockGetter level, BlockPos pillow, BlockState state) {
        var root = findMainPos(level, pillow, state);
        var center = super.sleepPosition(level, pillow, state);
        if (root == null) return center;
        var facing = state.getValue(FACING);
        // The two sewn pillows are centered at X=15 and X=33, Z=37.75 in root-local pixels.
        boolean second = pillow.equals(pillowCell(root, facing, true));
        return center.relative(facing.getClockWise(), (second ? -7 : 7) / 16.0)
                .relative(facing, 2.25 / 16.0);
    }
}
