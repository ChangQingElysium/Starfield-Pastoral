package com.stardew.craft.block.decor;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/** Fixed bottle arrangements sold in the furniture catalogue. */
public final class BottleDisplayTableBlock extends PaintedBookcaseBlock {
    private BottleDisplayTableBlock(Properties properties, String model, VoxelShape bottles) {
        super(properties, model + "/original", Shapes.or(frame(), bottles));
    }

    private static VoxelShape frame() {
        return Shapes.or(
                box(0, 14, 0, 48, 16, 16), box(1, 13, 1, 47, 14, 15),
                box(2, 10, 2, 46, 13, 4), box(2, 10, 12, 46, 13, 14),
                box(2, 10, 5, 5, 13, 11), box(43, 10, 5, 46, 13, 11),
                box(2, 0, 2, 5, 13, 5), box(43, 0, 2, 46, 13, 5),
                box(2, 0, 11, 5, 13, 14), box(43, 0, 11, 46, 13, 14),
                box(2, 3, 5, 5, 5, 11), box(43, 3, 5, 46, 5, 11), box(5, 3, 7, 43, 5, 9));
    }

    private static VoxelShape tallBottle(double x, double z) {
        return Shapes.or(box(x - 1.7, 16, z - 1.8, x + 1.7, 25.4, z + 1.6),
                box(x - 1.2, 25.4, z - 1.3, x + 1.2, 29.4, z + 1.1));
    }

    private static VoxelShape roundBottle(double x, double z) {
        return Shapes.or(box(x - 3.2, 16, z - 3.2, x + 3.2, 21.4, z + 3.2),
                box(x - 2.7, 21.4, z - 2.7, x + 2.7, 23.4, z + 2.7),
                box(x - 2.2, 23.4, z - 2.2, x + 2.2, 25.6, z + 2.2));
    }

    private static VoxelShape goblet(double x, double z) {
        return Shapes.or(box(x - 1.6, 16, z - 1.6, x + 1.6, 16.4, z + 1.6),
                box(x - 0.45, 16.4, z - 0.45, x + 0.45, 19.8, z + 0.45),
                box(x - 2, 19.8, z - 2, x + 2, 23.8, z + 2));
    }

    public static BottleDisplayTableBlock wine(Properties properties) {
        return new BottleDisplayTableBlock(properties, "wine_table", Shapes.or(
                tallBottle(41, 11), tallBottle(36, 6), tallBottle(30, 11), tallBottle(19, 9),
                goblet(7, 10), goblet(12, 4)));
    }

    public static BottleDisplayTableBlock spirits(Properties properties) {
        return new BottleDisplayTableBlock(properties, "spirits_table", Shapes.or(
                tallBottle(41, 10), tallBottle(35, 12), roundBottle(27, 10), tallBottle(20, 12),
                tallBottle(18, 5), tallBottle(11, 12.8), roundBottle(4, 9), roundBottle(11, 3.8),
                roundBottle(27, 3.4), box(43, 16, 3, 47, 20, 7),
                box(37, 16, 1.5, 41, 20, 5.5)));
    }

    @Override
    protected boolean hasSupport(LevelReader level, BlockPos root, Direction facing) {
        var first = root.below();
        var last = first.relative(facing.getClockWise(), 2);
        return level.getBlockState(first).isFaceSturdy(level, first, Direction.UP)
                && level.getBlockState(last).isFaceSturdy(level, last, Direction.UP);
    }
}
