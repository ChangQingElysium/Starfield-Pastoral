package com.stardew.craft.block.decor;

import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/** The jaw and rear lining enclose an open firebox. The short chimney is hollow. */
public final class MonsterFireplaceBlock extends DesertPrizeFurniture.Light {
    private static final VoxelShape BODY = Shapes.or(
            box(1, 0, 1, 31, 3, 16), box(4, 3, 0, 28, 5, 16),
            box(2, 3, 5, 7, 21, 16), box(25, 3, 5, 30, 21, 16),
            box(7, 5, 12, 25, 24, 16), box(9, 5, 5, 23, 8, 11),
            box(4, 19, 2, 28, 24, 12), box(6, 24, 3, 26, 30, 16),
            box(13, 24, 0, 19, 28, 3),
            box(9, 13, 1, 12, 19, 4), box(20, 13, 1, 23, 19, 4),
            box(9, 30, 7, 23, 38, 9), box(9, 30, 14, 23, 38, 16),
            box(9, 30, 9, 11, 38, 14), box(21, 30, 9, 23, 38, 14),
            box(8, 38, 6, 24, 40, 9), box(8, 38, 14, 24, 40, 16),
            box(8, 38, 9, 11, 40, 14), box(21, 38, 9, 24, 40, 14));

    public MonsterFireplaceBlock() {
        super("stardewcraft:block/decor/monster_fireplace/body_0", true, SoundType.DEEPSLATE_BRICKS, 1.5F, 40);
    }

    @Override
    protected VoxelShape canonicalShape() {
        return BODY;
    }
}
