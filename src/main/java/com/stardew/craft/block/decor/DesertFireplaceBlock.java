package com.stardew.craft.block.decor;

import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

public final class DesertFireplaceBlock extends DesertPrizeFurniture.Light {
    private static final VoxelShape BODY = Shapes.or(
            box(4, 0, 2, 28, 2, 14), box(2, 2, 1, 30, 7, 15),
            box(1, 7, 2, 6, 21, 14), box(26, 7, 2, 31, 21, 14),
            box(6, 7, 12, 26, 28, 14), box(8, 7, 4, 24, 10, 11),
            box(2, 21, 2, 7, 24, 14), box(25, 21, 2, 30, 24, 14),
            box(3, 24, 2, 9, 26, 14), box(23, 24, 2, 29, 26, 14),
            box(4, 26, 3, 12, 28, 14), box(20, 26, 3, 28, 28, 14),
            box(5, 28, 2, 27, 31, 14), box(7, 31, 3, 25, 34, 13),
            box(9, 34, 3, 23, 37, 13), box(11, 37, 3, 21, 73, 13),
            box(9, 49, 2, 23, 53, 14), box(9, 64, 2, 23, 68, 14),
            box(12, 73, 3, 20, 79, 5), box(12, 73, 11, 20, 79, 13),
            box(11, 73, 5, 13, 79, 11), box(19, 73, 5, 21, 79, 11));

    public DesertFireplaceBlock() {
        super("desert_fireplace/body/0_0", true, SoundType.COPPER, .8F, 79);
    }

    @Override
    protected VoxelShape canonicalShape() {
        return BODY;
    }
}
