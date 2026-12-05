package com.stardew.craft.block.decor;

import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

public final class BoxLampBlock extends PaintedStandingLampBlock {
    private static final VoxelShape SHAPE = Shapes.or(
            box(2.5, 3, 2.5, 13.5, 29, 13.5), box(3, 2, 3, 13, 3, 13),
            box(3.5, 0, 3.5, 5.5, 2, 5.5), box(10.5, 0, 3.5, 12.5, 2, 5.5),
            box(3.5, 0, 10.5, 5.5, 2, 12.5), box(10.5, 0, 10.5, 12.5, 2, 12.5));

    public BoxLampBlock() {
        super("stardewcraft:block/decor/box_lamp/off_0", SoundType.WOOD, 0.6F, SHAPE);
    }
}
