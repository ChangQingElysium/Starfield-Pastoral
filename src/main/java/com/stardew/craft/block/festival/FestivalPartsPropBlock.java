package com.stardew.craft.block.festival;

import com.stardew.craft.block.shape.ModelVoxelShapeCache;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * A festival scene prop that spans several cells, one model per cell. The overlay schematic writes every cell
 * with its own {@code part}; there is no item, no placement and no drop (installed and removed with the venue).
 * Models are authored front-north (blockstate y = 0 for {@code facing=north}, 90 east, 180 south, 270 west);
 * each part's outline and collision box are given in that same north-facing pixel space and turned with it.
 */
public class FestivalPartsPropBlock extends Block {
    public static final DirectionProperty FACING = BlockStateProperties.HORIZONTAL_FACING;
    public static final IntegerProperty PART = IntegerProperty.create("part", 0, 7);

    private final VoxelShape[][] outlines;
    private final VoxelShape[][] collisions;

    /** {@code parts[i] = {outline box, collision box}}, each as minX, minY, minZ, maxX, maxY, maxZ or null. */
    public FestivalPartsPropBlock(Properties properties, double[][][] parts) {
        super(properties);
        outlines = new VoxelShape[8][4];
        collisions = new VoxelShape[8][4];
        for (int part = 0; part < 8; part++) {
            double[][] spec = part < parts.length ? parts[part] : null;
            VoxelShape outline = shape(spec == null ? null : spec[0]);
            VoxelShape solid = shape(spec == null ? null : spec[1]);
            for (int turn = 0; turn < 4; turn++) {
                // horizontalIndex counts from south; the authored front is north, two quarter turns along
                outlines[part][turn] = outline.isEmpty() ? Shapes.empty() : ModelVoxelShapeCache.rotateY(outline, turn - 2);
                collisions[part][turn] = solid.isEmpty() ? Shapes.empty() : ModelVoxelShapeCache.rotateY(solid, turn - 2);
            }
        }
        registerDefaultState(defaultBlockState().setValue(FACING, Direction.NORTH).setValue(PART, 0));
    }

    private static VoxelShape shape(double[] b) {
        return b == null ? Shapes.empty() : box(b[0], b[1], b[2], b[3], b[4], b[5]);
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, PART);
    }

    @Override
    protected boolean canBeReplaced(BlockState state, Fluid fluid) {
        return false;
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
    }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        return state.rotate(mirror.getRotation(state.getValue(FACING)));
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return outlines[state.getValue(PART)][ModelVoxelShapeCache.horizontalIndex(state.getValue(FACING))];
    }

    @Override
    protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return collisions[state.getValue(PART)][ModelVoxelShapeCache.horizontalIndex(state.getValue(FACING))];
    }

    @Override
    protected boolean propagatesSkylightDown(BlockState state, BlockGetter level, BlockPos pos) {
        return true;
    }
}
