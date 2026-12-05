package com.stardew.craft.block.decor;

import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

public final class ElegantFireplaceBlock extends DesertPrizeFurniture.Light {
    private static final VoxelShape BODY = Shapes.or(
            box(0, 0, 1, 32, 3, 16), box(6, 3, 4, 26, 5, 10),
            box(1, 3, 12, 31, 47, 16), box(6, 3, 10, 26, 15, 12),
            box(1, 3, 5, 6, 15, 12), box(26, 3, 5, 31, 15, 12),
            box(1, 15, 4, 6, 37, 12), box(26, 15, 4, 31, 37, 12),
            box(6, 15, 6, 26, 18, 12), box(6, 18, 7, 26, 39, 12),
            box(1, 37, 3, 6, 42, 12), box(26, 37, 3, 31, 42, 12),
            box(6, 39, 5, 26, 42, 12), box(0, 42, 2, 32, 44, 12),
            box(1, 44, 4, 31, 47, 12), box(0, 47, 1, 32, 50, 16),
            box(1, 50, 7, 4, 56, 14), box(28, 50, 7, 31, 56, 14),
            box(5, 50, 8, 27, 52, 15), box(6, 52, 9, 26, 57, 15),
            box(12, 52, 8, 20, 58, 9), box(7, 57, 9, 25, 59, 15),
            box(10, 59, 9, 22, 61, 15), box(13, 61, 9, 19, 63, 15));

    public ElegantFireplaceBlock() {
        super("stardewcraft:block/decor/penny/elegant_fireplace/0", true, SoundType.STONE, 1.5F, 63);
    }

    @Override
    protected VoxelShape canonicalShape() {
        return BODY;
    }
}
