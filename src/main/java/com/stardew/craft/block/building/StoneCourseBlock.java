package com.stardew.craft.block.building;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.ChestType;
import net.minecraft.world.level.block.state.properties.EnumProperty;

/** Two adjacent stones may share a continuous face. Each still occupies and drops one block. */
public final class StoneCourseBlock extends FacingBuildingBlock {
    private static final EnumProperty<ChestType> PART = EnumProperty.create("part", ChestType.class);

    public StoneCourseBlock(Properties properties) {
        super(properties.lightLevel(state -> state.getValue(BlockStateProperties.LIT) ? 14 : 0));
        registerDefaultState(defaultBlockState().setValue(PART, ChestType.SINGLE).setValue(BlockStateProperties.LIT, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(PART, BlockStateProperties.LIT);
    }

    // Left and right are seen from outside the wall, looking toward it.
    private static Direction partner(Direction facing, ChestType part) {
        return part == ChestType.LEFT ? facing.getCounterClockWise() : facing.getClockWise();
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        BlockState state = super.getStateForPlacement(context);
        Direction facing = state.getValue(FACING);
        if (context.isSecondaryUseActive()) {
            return state;
        }
        for (ChestType part : new ChestType[]{ChestType.LEFT, ChestType.RIGHT}) {
            BlockPos other = context.getClickedPos().relative(partner(facing, part));
            if (context.getLevel().getBlockState(other) == state) {
                return state.setValue(PART, part);
            }
        }
        return state;
    }

    @Override
    protected BlockState updateShape(BlockState state, Direction side, BlockState neighbor,
                                     LevelAccessor level, BlockPos pos, BlockPos neighborPos) {
        Direction facing = state.getValue(FACING);
        ChestType part = state.getValue(PART);
        boolean paired = neighbor.is(this) && neighbor.getValue(FACING) == facing
                && neighbor.getValue(PART) != ChestType.SINGLE
                && partner(facing, neighbor.getValue(PART)) == side.getOpposite();
        if (part == ChestType.SINGLE && paired) {
            return state.setValue(PART, neighbor.getValue(PART).getOpposite());
        }
        if (part != ChestType.SINGLE && partner(facing, part) == side && !paired) {
            return state.setValue(PART, ChestType.SINGLE);
        }
        return state;
    }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        if (mirror == Mirror.NONE) {
            return state;
        }
        return state.setValue(FACING, mirror.mirror(state.getValue(FACING)))
                .setValue(PART, state.getValue(PART).getOpposite());
    }
}
