package com.stardew.craft.festival.nightmarket;

import com.google.gson.JsonParser;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SimpleWaterloggedBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;

final class SubmarineShellBlock extends Block implements SimpleWaterloggedBlock {
    private static final VoxelShape[] SHAPES = loadShapes();
    private static final IntegerProperty PART = IntegerProperty.create("part", 0, SHAPES.length - 1);

    SubmarineShellBlock(Properties properties) {
        super(properties.noOcclusion());
        registerDefaultState(defaultBlockState().setValue(BlockStateProperties.WATERLOGGED, false));
    }

    private static VoxelShape[] loadShapes() {
        String path = "/data/stardewcraft/structures/festivals/submarine_shell_shapes.json";
        try (var in = new InputStreamReader(java.util.Objects.requireNonNull(SubmarineShellBlock.class.getResourceAsStream(path)), StandardCharsets.UTF_8)) {
            return JsonParser.parseReader(in).getAsJsonArray().asList().stream().map(row -> {
                var box = row.getAsJsonArray();
                double[] b = box.asList().stream().mapToDouble(v -> v.getAsDouble()).toArray();
                return b[0] < b[3] && b[1] < b[4] && b[2] < b[5] ? Block.box(b[0], b[1], b[2], b[3], b[4], b[5]) : Shapes.empty();
            }).toArray(VoxelShape[]::new);
        } catch (java.io.IOException ex) {
            throw new IllegalStateException(path, ex);
        }
    }

    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block,BlockState> builder) {
        builder.add(PART, BlockStateProperties.WATERLOGGED);
    }

    @Override protected VoxelShape getShape(BlockState state, BlockGetter world, BlockPos pos, CollisionContext context) {
        return SHAPES[state.getValue(PART)];
    }

    @Override protected FluidState getFluidState(BlockState state) {
        return state.getValue(BlockStateProperties.WATERLOGGED) ? Fluids.WATER.getSource(false) : super.getFluidState(state);
    }

    @Override protected BlockState updateShape(BlockState state, Direction side, BlockState neighbor, LevelAccessor level, BlockPos pos, BlockPos neighborPos) {
        if (state.getValue(BlockStateProperties.WATERLOGGED)) level.scheduleTick(pos, Fluids.WATER, Fluids.WATER.getTickDelay(level));
        return super.updateShape(state, side, neighbor, level, pos, neighborPos);
    }
}
