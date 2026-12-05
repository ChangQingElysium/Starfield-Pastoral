package com.stardew.craft.block.decor;

import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

public final class ModernLampBlock extends PaintedStandingLampBlock {
    private static final VoxelShape SHAPE = Shapes.or(
            box(3, 0, 3, 13, 2, 13), box(6, 2, 6, 10, 18, 10),
            box(5, 18, 5, 11, 19, 11), box(5, 19, 5, 11, 29.25, 11),
            box(3, 21, 3, 13, 27.25, 13));

    public ModernLampBlock() {
        super("stardewcraft:block/decor/modern_lamp/off_0", SoundType.METAL, 0.8F, SHAPE);
    }
}
