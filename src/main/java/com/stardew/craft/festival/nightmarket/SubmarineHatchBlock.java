package com.stardew.craft.festival.nightmarket;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/** Pressure plate across the aperture only while passage is closed. */
final class SubmarineHatchBlock extends Block {
    static final BooleanProperty INSIDE = BooleanProperty.create("inside");
    static final BooleanProperty UPPER = BooleanProperty.create("upper");
    SubmarineHatchBlock(Properties properties) {super(properties);}
    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block,BlockState> builder) {
        builder.add(INSIDE,UPPER);
    }
    @Override protected net.minecraft.world.InteractionResult useWithoutItem(BlockState state, net.minecraft.world.level.Level level,
            BlockPos pos, net.minecraft.world.entity.player.Player player, net.minecraft.world.phys.BlockHitResult hit) {
        if (player instanceof net.minecraft.server.level.ServerPlayer passenger)
            NightMarketSubmarineService.canCross(passenger,!state.getValue(INSIDE),true);
        return net.minecraft.world.InteractionResult.sidedSuccess(level.isClientSide);
    }
    @Override protected VoxelShape getShape(BlockState state, BlockGetter world, BlockPos pos, CollisionContext context) {
        return state.getValue(INSIDE) ? Block.box(0,0,14,16,16,16) : Block.box(0,0,0,16,16,2);
    }
}
