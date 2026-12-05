package com.stardew.craft.block.decor;

import com.stardew.craft.block.shape.ModelVoxelShapeCache;
import net.minecraft.world.phys.shapes.BooleanOp;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/** Leave the gaps between the domes open for both picking and movement. */
public final class ExoticPalaceBlock extends PaintedWallPrizeBlock {
    private static final String SOURCE = "stardewcraft:block/festival/exotic_palace_";

    public ExoticPalaceBlock() {
        super(SOURCE + "0_0", 3, 3, 0, 7, 12, 47, 42, 16);
    }

    @Override
    protected VoxelShape canonicalShape() {
        VoxelShape relief = Shapes.empty();
        for (int y = 0; y < 3; y++) {
            for (int x = 0; x < 3; x++) {
                VoxelShape cell = ModelVoxelShapeCache.shapeFromModelId(SOURCE + x + "_" + y);
                relief = Shapes.joinUnoptimized(relief, cell.move(x, y, 0), BooleanOp.OR);
            }
        }
        return relief.optimize();
    }
}
