package com.stardew.craft.block.decor;

import java.util.Set;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

public final class WallSkateboardBlock extends PaintedWallPrizeBlock {
    // The top cell is blank space in the original three-tile wall hanging.
    private static final Set<CellOffset> MOUNT = Set.of(
            CellOffset.ZERO, new CellOffset(0, 1, 0), new CellOffset(0, 2, 0));

    public WallSkateboardBlock() {
        super("sams_skateboard_0", 1, 3, 3.8, .65, 11.25, 12.2, 21.35, 16);
    }

    @Override protected Set<CellOffset> localOccupiedOffsets() {
        return MOUNT;
    }

    @Override protected VoxelShape shapeForPart(Direction facing, CellOffset offset) {
        return offset.dy() == 2 ? Shapes.empty() : super.shapeForPart(facing, offset);
    }
}
