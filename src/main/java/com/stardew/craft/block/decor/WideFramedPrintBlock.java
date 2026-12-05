package com.stardew.craft.block.decor;

import com.stardew.craft.block.shape.ModelVoxelShapeCache;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.phys.shapes.BooleanOp;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/** A two-row print whose stepped frame leaves the wall selectable at the corners. */
public final class WideFramedPrintBlock extends PaintedWallPrizeBlock {
    private final String models;
    private final int columns;

    public WideFramedPrintBlock(String name, int columns) {
        super(Properties.of().noOcclusion().strength(.5F).sound(SoundType.WOOD).pushReaction(PushReaction.BLOCK),
                "stardewcraft:block/decor/" + name + "/0", columns, 2, 0, 0, 13, 16 * columns, 32, 16);
        this.models = "stardewcraft:block/decor/" + name + "/";
        this.columns = columns;
    }

    @Override
    protected VoxelShape canonicalShape() {
        VoxelShape frame = Shapes.empty();
        for (int cell = 0; cell < 2 * columns; cell++) {
            VoxelShape part = ModelVoxelShapeCache.shapeFromModelId(models + cell);
            frame = Shapes.joinUnoptimized(frame, part.move(cell % columns, cell / columns, 0), BooleanOp.OR);
        }
        return frame.optimize();
    }
}
