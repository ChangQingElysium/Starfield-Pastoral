package com.stardew.craft.gingerisland;

import com.stardew.craft.block.decor.BedDecorBlock;

/** The approved bed is two lanes by three cells, with its head at local Z=2. */
public final class TropicalBedBlock extends BedDecorBlock {
    public TropicalBedBlock(Properties properties, boolean doubleBed) {
        super(properties, "stardewcraft:block/decor/tropical_beds/" + (doubleBed ? "double" : "single"), doubleBed);
    }

    @Override public net.minecraft.world.phys.Vec3 sleepPosition(net.minecraft.core.BlockPos pos,
            net.minecraft.world.level.block.state.BlockState state) {
        var center = super.sleepPosition(pos, state);
        return isDoubleBed() ? center : center.relative(state.getValue(FACING).getClockWise(), .5);
    }

    @Override protected boolean usesAuthoredShape() { return true; }
    @Override public double sleepYOffset() { return 15.0 / 16.0; }

    @Override protected int pillowRow() { return 2; }
    @Override protected int secondPillowColumn() { return isDoubleBed() ? 1 : 0; }
}
