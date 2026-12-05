package com.stardew.craft.block.decor;

import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/** The firebox opens towards north before the shared furniture rotation is applied. */
public final class IridiumFireplaceBlock extends DesertPrizeFurniture.Light {
    private static final VoxelShape BODY = Shapes.or(
            box(0, 0, 0, 32, 3, 16),
            box(0, 3, 13, 32, 43, 16),
            box(0, 3, 1, 6, 43, 13), box(26, 3, 1, 32, 43, 13),
            box(6, 29, 2, 10, 31, 13), box(22, 29, 2, 26, 31, 13),
            box(6, 31, 2, 26, 43, 13),
            box(1, 43, 2, 31, 45, 16), box(3, 45, 3, 29, 47, 16),
            box(5, 47, 4, 27, 49, 16), box(6, 49, 4, 26, 50, 16),
            box(6, 50, 4, 26, 78, 7), box(6, 50, 13, 26, 78, 16),
            box(6, 50, 7, 9, 78, 13), box(23, 50, 7, 26, 78, 13));

    public IridiumFireplaceBlock() {
        super("iridium_fireplace/body/0_0", true, SoundType.DEEPSLATE_BRICKS, 1.5F, 78);
    }

    @Override protected VoxelShape canonicalShape() { return BODY; }
}
