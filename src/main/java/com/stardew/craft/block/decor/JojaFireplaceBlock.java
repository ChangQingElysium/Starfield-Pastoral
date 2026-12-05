package com.stardew.craft.block.decor;

import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

public final class JojaFireplaceBlock extends PaintedFireplaceBlock {
    private static final VoxelShape BODY = Shapes.or(
            box(3, 0, 1, 29, 4, 15), box(4, 4, 2, 8, 20, 11), box(24, 4, 2, 28, 20, 11),
            box(4, 4, 11, 28, 20, 14), box(9, 4, 5, 22, 9, 10),
            box(8, 17, 2, 10, 20, 6), box(22, 17, 2, 24, 20, 6), box(14, 19, 1, 18, 24, 2),
            box(4, 20, 2, 28, 32, 14), box(3, 32, 1, 29, 35, 15), box(8, 35, 4, 24, 39, 14),
            box(10, 39, 5, 22, 59, 7), box(10, 39, 11, 22, 59, 13),
            box(10, 39, 7, 12, 59, 11), box(20, 39, 7, 22, 59, 11),
            box(9, 59, 4, 23, 63, 7), box(9, 59, 11, 23, 63, 14),
            box(9, 59, 7, 12, 63, 11), box(20, 59, 7, 23, 63, 11));

    public JojaFireplaceBlock() {
        super("stardewcraft:block/decor/joja_fireplace/body_0", 63);
    }

    @Override protected VoxelShape canonicalShape() { return BODY; }
}
