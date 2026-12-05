package com.stardew.craft.block.decor;

import net.minecraft.core.Direction;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/** Independently collectible displays. Only the spine reaches a horizontal cell boundary. */
public final class SlothSkeletonBlock extends PaintedBookcaseBlock {
    public enum Section { LEFT, MIDDLE, RIGHT }

    private final Section section;

    public SlothSkeletonBlock(Properties properties, Section section) {
        super(properties, "museum/sloth_skeleton_" + section.name().toLowerCase(java.util.Locale.ROOT)
                + "/original", shape(section));
        this.section = section;
    }

    private static VoxelShape shape(Section section) {
        VoxelShape base = Shapes.or(box(.25, 0, 2, 15.75, 3, 14), box(6, 3, 6, 10, 4, 10),
                box(7, 4, 8, 8, 20, 9));
        return switch (section) {
            case LEFT -> Shapes.or(base, box(0, 22, 7, 7, 24, 9), box(5, 18, 7, 10, 23, 10),
                    box(9, 12, 6, 15, 20, 11), box(1, 12, 4, 6, 23, 12),
                    box(3, 8, 4, 8, 12, 12), box(5, 5, 3, 11, 8, 12), box(8, 3, 3, 15, 6, 12));
            case MIDDLE -> Shapes.or(base, box(5, 1, 1, 11, 3, 2), box(7, 20, 8, 8, 22, 9),
                    box(0, 22, 7, 16, 25, 9), box(1, 14, 4, 15, 22, 12));
            case RIGHT -> Shapes.or(base, box(10, 20, 5, 16, 24, 11), box(6, 12, 4, 13, 22, 12),
                    box(5, 6, 4, 12, 12, 12), box(5, 3, 3, 15, 6, 12),
                    box(4, 19, 7, 10, 23, 9), box(1, 15, 7, 5, 20, 9));
        };
    }

    @Override
    protected IntegerProperty cellProperty() {
        return TwoHigh.SECTION;
    }

    private boolean hasSpineEnd(BlockState state, Direction side) {
        if (state.getValue(TwoHigh.SECTION) != 1) return false;
        Direction facing = state.getValue(FACING);
        return (section != Section.LEFT && side == facing.getClockWise())
                || (section != Section.RIGHT && side == facing.getCounterClockWise());
    }

    @Override
    protected boolean skipRendering(BlockState state, BlockState adjacent, Direction side) {
        if (adjacent.getBlock() instanceof SlothSkeletonBlock other && hasSpineEnd(state, side)
                && other.hasSpineEnd(adjacent, side.getOpposite())) return true;
        return super.skipRendering(state, adjacent, side);
    }
}
