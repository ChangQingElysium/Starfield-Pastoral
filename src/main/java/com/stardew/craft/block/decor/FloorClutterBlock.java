package com.stardew.craft.block.decor;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.VoxelShape;

/** Floor decorations need support. Loose items are passable, solid props use the outline for collision. */
public class FloorClutterBlock extends MapDecorStaticBlock {
    private final VoxelShape outline;

    public FloorClutterBlock(Properties properties, String model, double minX, double minZ,
                             double maxX, double maxZ, double height) {
        this(properties, model, box(minX, 0, minZ, maxX, height, maxZ));
    }

    public FloorClutterBlock(Properties properties, String model, VoxelShape outline) {
        this(properties, model, outline, false);
    }

    protected FloorClutterBlock(Properties properties, String model, VoxelShape outline, boolean solid) {
        super(solid ? properties : properties.noCollission(), model);
        this.outline = outline;
    }

    @Override protected VoxelShape canonicalShape() { return outline; }

    @Override
    protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
        return state.getValue(PART) == Part.MAIN
                && canSupportCenter(level, pos.below(), Direction.UP);
    }
}
