package com.stardew.craft.communitycenter.block;

import com.stardew.craft.port.PortBlockProperties;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.*;
import net.minecraft.world.level.block.state.properties.*;

/** The pile and the four edges are finishes of the same full-height auditorium floor. */
public final class CinemaCarpetBlock extends Block {
    public static final BooleanProperty BORDER = BooleanProperty.create("border");
    public static final DirectionProperty FACING = BlockStateProperties.HORIZONTAL_FACING;

    public CinemaCarpetBlock() {
        super(PortBlockProperties.ofFullCopy(Blocks.PURPLE_WOOL).noLootTable().strength(-1, 3600000).ignitedByLava());
        registerDefaultState(defaultBlockState().setValue(BORDER, false).setValue(FACING, Direction.NORTH));
    }

    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(BORDER, FACING);
    }
    @Override public BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
    }
    @Override public BlockState mirror(BlockState state, Mirror mirror) {
        return state.setValue(FACING, mirror.mirror(state.getValue(FACING)));
    }
}
