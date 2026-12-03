package com.stardew.craft.block.festival;

import com.stardew.craft.block.shape.ModelVoxelShapeCache;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/** Scene furniture installed and removed by the festival overlay. No item or inventory. */
public class EggFestivalStallBlock extends Block {
    public static final DirectionProperty FACING = BlockStateProperties.HORIZONTAL_FACING;
    public static final IntegerProperty PART = IntegerProperty.create("part", 0, 18);
    public static final int WEST_FLAG = 13, EAST_FLAG = 16, EVEN_WEST_FLAG = 17, EVEN_EAST_FLAG = 18;
    private static final VoxelShape[][] OUTLINES = new VoxelShape[19][4];
    private static final VoxelShape[][] COLLISIONS = new VoxelShape[19][4];

    static {
        VoxelShape counter = box(0, 0, 0, 16, 15, 16);
        VoxelShape west = box(4, 0, 4, 9, 16, 8), east = box(7, 0, 4, 12, 16, 8);
        VoxelShape hem = box(0, 4.4, 14, 16, 16, 15.5);
        VoxelShape roof = Shapes.or(box(0, 1, -14, 16, 5, -6), box(0, 4, -6, 16, 8, 8),
                box(0, 2, 8, 16, 7, 15));
        for (int part = 0; part <= EVEN_EAST_FLAG; part++) {
            VoxelShape solid = switch (part) {
                case 0, 1, 2, 3 -> counter;
                case 4, 6, 9 -> west;
                case 5, 8, 12 -> east;
                case 7, 10, 11 -> Shapes.empty();
                default -> roof;
            };
            VoxelShape outline = switch (part) {
                case 0 -> Shapes.or(counter, box(10,15,5,15,20,12));
                case 1 -> Shapes.or(counter, box(1,15,5,6,20,12), box(8,15,5,16,21,11));
                case 2 -> Shapes.or(counter, box(0,15,5,4,21,11));
                case 3 -> Shapes.or(counter, box(2,15,6,8,20,12));
                case 6 -> Shapes.or(west, box(10,10,12,15,16,16));
                case 7 -> box(15,14.4,12,16,16,16);
                case 8 -> Shapes.or(east, box(0,9,12,4,16,16));
                case 9, 10, 11, 12 -> Shapes.or(hem, solid);
                case WEST_FLAG, EAST_FLAG, EVEN_WEST_FLAG, EVEN_EAST_FLAG -> Shapes.or(roof, box(0,7,3,9,16,4));
                default -> solid;
            };
            for (int turn = 0; turn < 4; turn++) {
                OUTLINES[part][turn] = ModelVoxelShapeCache.rotateY(outline, turn);
                COLLISIONS[part][turn] = ModelVoxelShapeCache.rotateY(solid, turn);
            }
        }
    }

    public EggFestivalStallBlock(Properties properties) {
        super(properties);
        registerDefaultState(defaultBlockState().setValue(FACING, Direction.SOUTH).setValue(PART, 0));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, PART);
    }

    @Override
    protected boolean canBeReplaced(BlockState state, net.minecraft.world.level.material.Fluid fluid) {
        return false;
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return OUTLINES[state.getValue(PART)][ModelVoxelShapeCache.horizontalIndex(state.getValue(FACING))];
    }

    @Override
    protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return COLLISIONS[state.getValue(PART)][ModelVoxelShapeCache.horizontalIndex(state.getValue(FACING))];
    }
}
