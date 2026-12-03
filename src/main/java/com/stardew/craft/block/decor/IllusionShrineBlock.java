package com.stardew.craft.block.decor;

import com.stardew.craft.world.WizardIllusions;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.BlockHitResult;

public final class IllusionShrineBlock extends MapDecorStaticBlock {
    public static final BooleanProperty UPPER = BooleanProperty.create("upper");

    public IllusionShrineBlock(Properties properties) {
        super(properties, "stardewcraft:block/wizard_tower/illusion_shrine/base", -11, 0, 2, 27, 36, 16);
        registerDefaultState(defaultBlockState().setValue(UPPER, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(UPPER);
    }

    @Override
    protected BlockState extensionState(BlockState main, BlockPos offset) {
        return super.extensionState(main, offset).setValue(UPPER, offset.equals(BlockPos.ZERO.above()));
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (player.isSpectator()) return InteractionResult.PASS;
        if (player instanceof ServerPlayer farmer) WizardIllusions.ask(farmer, pos);
        return InteractionResult.sidedSuccess(level.isClientSide);
    }
}
