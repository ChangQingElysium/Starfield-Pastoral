package com.stardew.craft.block.decor;

import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/** The freestanding brick hearth. Its original, shorter farmhouse block remains loadable. */
public final class BrickFireplaceBlock extends DesertPrizeFurniture.Light {
    private static final VoxelShape SHAPE = Shapes.or(
            box(3, 0, 1, 29, 2, 14), box(8, 2, 3, 24, 4, 11),
            box(3, 2, 2, 8, 31, 11), box(24, 2, 2, 29, 31, 11),
            box(4, 2, 11, 28, 31, 14), box(8, 21, 4, 24, 31, 11),
            box(3, 31, 1, 29, 35, 14), box(8, 35, 5, 24, 63, 13));

    public BrickFireplaceBlock(String bodyModel) {
        super(bodyModel, true, SoundType.STONE, 1.5F, 63);
    }

    @Override protected VoxelShape canonicalShape() { return SHAPE; }
}
