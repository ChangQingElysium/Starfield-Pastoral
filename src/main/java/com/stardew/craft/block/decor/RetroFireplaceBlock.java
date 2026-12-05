package com.stardew.craft.block.decor;

import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

public final class RetroFireplaceBlock extends PaintedFireplaceBlock {
    private static final VoxelShape BODY = Shapes.or(
            box(1, 0, 2, 31, 4, 15),
            box(2, 4, 3, 8, 20, 15), box(24, 4, 3, 30, 20, 15),
            box(8, 4, 12, 24, 20, 15), box(8, 4, 5, 24, 8, 11),
            box(2, 20, 3, 30, 26, 15), box(8, 18, 2, 24, 20, 6),
            box(1, 26, 2, 31, 28, 16),
            // The pot and stems leave the air around the mantel freely accessible.
            box(5, 28, 5, 11, 30, 11), box(4, 30, 5, 12, 33, 11),
            box(7, 33, 7, 9, 40, 9), box(8, 40, 7, 11, 44, 9),
            // Plinth, hull and rigging of the display boat.
            box(19, 28, 7, 28, 30, 11), box(18, 30, 7, 29, 32, 11),
            box(17, 32, 7, 19, 33, 11), box(28, 32, 7, 30, 33, 11),
            box(23, 32, 8, 24, 41, 9), box(19, 33, 8.75, 29, 36, 9.25),
            box(22, 36, 8.75, 27, 39, 9.25)).optimize();

    public RetroFireplaceBlock() {
        super("stardewcraft:block/decor/retro_fireplace/body_0", 44);
    }

    @Override
    protected VoxelShape canonicalShape() {
        return BODY;
    }
}
