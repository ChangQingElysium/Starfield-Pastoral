package com.stardew.craft.block.decor;

import com.mojang.serialization.MapCodec;
import com.stardew.craft.block.shape.ModelVoxelShapeCache;
import com.stardew.craft.blockentity.PillarGeoBlockEntity;
import com.stardew.craft.desert.DesertGalaxyPillarBootstrap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.shapes.BooleanOp;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

import static com.stardew.craft.block.decor.MapDecorStaticBlock.PART;
import static com.stardew.craft.block.decor.MapDecorStaticBlock.Part;

/** Permanent map monument. Keep the original root identity while each section renders and collides locally. */
public final class GalaxyPillarBlock extends HorizontalDirectionalBlock implements EntityBlock {
    public static final int HEIGHT = 4;
    public static final IntegerProperty CELL = IntegerProperty.create("cell", 0, HEIGHT - 1);
    private static final MapCodec<GalaxyPillarBlock> CODEC = simpleCodec(GalaxyPillarBlock::new);
    private static final VoxelShape[][] SHAPES = shapes();

    public GalaxyPillarBlock(Properties properties) {
        super(properties);
        registerDefaultState(defaultBlockState().setValue(FACING, Direction.NORTH).setValue(PART, Part.MAIN).setValue(CELL, 0));
    }

    private static VoxelShape[][] shapes() {
        var shapes = new VoxelShape[HEIGHT][];
        for (int height = 0; height < HEIGHT; height++) {
            var local = ModelVoxelShapeCache.shapeFromModelId("stardewcraft:block/galaxy_pillar/cell_" + height);
            shapes[height] = ModelVoxelShapeCache.horizontalShapes(Shapes.join(local, Shapes.block(), BooleanOp.AND), Direction.NORTH);
        }
        return shapes;
    }

    @Override protected MapCodec<GalaxyPillarBlock> codec() { return CODEC; }

    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, PART, CELL);
    }

    public BlockState section(int height, Direction facing) {
        return defaultBlockState().setValue(PART, height == 0 ? Part.MAIN : Part.EXTENSION)
                .setValue(CELL, height).setValue(FACING, facing);
    }

    @Override protected VoxelShape getShape(BlockState state, BlockGetter world, BlockPos pos, CollisionContext context) {
        return SHAPES[state.getValue(CELL)][ModelVoxelShapeCache.horizontalIndex(state.getValue(FACING))];
    }

    @Override protected BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
    }

    @Override protected BlockState mirror(BlockState state, Mirror mirror) {
        return rotate(state, mirror.getRotation(state.getValue(FACING)));
    }

    @Override public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return state.getValue(PART) == Part.MAIN ? new PillarGeoBlockEntity(pos, state) : null;
    }

    @Override protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        if (state.getValue(PART) == Part.MAIN)
            DesertGalaxyPillarBootstrap.restore(level, pos, DesertGalaxyPillarBootstrap.facingAt(pos, state.getValue(FACING)));
    }
}
