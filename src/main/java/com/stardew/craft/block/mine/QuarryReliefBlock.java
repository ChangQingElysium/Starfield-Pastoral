package com.stardew.craft.block.mine;

import com.mojang.serialization.MapCodec;
import com.stardew.craft.block.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;

/** Carved into solid quarry walls. Fine surface details do not narrow the path. */
public final class QuarryReliefBlock extends Block {
    private static final MapCodec<QuarryReliefBlock> CODEC = simpleCodec(QuarryReliefBlock::new);
    public static final DirectionProperty FACING = BlockStateProperties.HORIZONTAL_FACING;
    public static final IntegerProperty SECTION = IntegerProperty.create("section",0,9);

    public QuarryReliefBlock(Properties properties) {
        super(properties);
        registerDefaultState(defaultBlockState().setValue(FACING,Direction.SOUTH).setValue(SECTION,0));
    }

    @Override protected MapCodec<QuarryReliefBlock> codec() { return CODEC; }

    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block,BlockState> builder) {
        builder.add(FACING,SECTION);
    }

    @Override protected BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(FACING,rotation.rotate(state.getValue(FACING)));
    }

    @Override protected BlockState mirror(BlockState state, Mirror mirror) {
        return state.rotate(mirror.getRotation(state.getValue(FACING)));
    }

    private static BlockPos offset(Direction facing,int section) {
        if (section>=6) return BlockPos.ZERO.above(section-6);
        return BlockPos.ZERO.relative(facing.getCounterClockWise(),section%2).above(section/2);
    }

    @Override protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState replacement, boolean moving) {
        if (!level.isClientSide && !replacement.is(this)) {
            Direction facing=state.getValue(FACING);
            BlockPos root=pos.subtract(offset(facing,state.getValue(SECTION)));
            boolean hanging=state.getValue(SECTION)>=6;
            for (int i=(hanging ? 6 : 0);i<(hanging ? 10 : 6);i++) {
                BlockPos at=root.offset(offset(facing,i));
                BlockState other=level.getBlockState(at);
                if (other.is(this) && other.getValue(FACING)==facing && other.getValue(SECTION)==i)
                    level.setBlockAndUpdate(at,ModBlocks.MINE_QUARRY_WALL.get().defaultBlockState());
            }
        }
        super.onRemove(state,level,pos,replacement,moving);
    }
}
