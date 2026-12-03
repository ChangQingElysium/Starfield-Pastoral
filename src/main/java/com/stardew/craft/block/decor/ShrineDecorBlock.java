package com.stardew.craft.block.decor;

import javax.annotation.Nonnull;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

/** Static Grandpa's Shrine; placement and its three broad collision boxes share one profile. */
public final class ShrineDecorBlock extends MapDecorStaticBlock {
    public static final IntegerProperty CANDLES = IntegerProperty.create("candles", 0, 4);

    public ShrineDecorBlock(Properties properties, String modelId) {
        super(properties.lightLevel(state -> state.getValue(CANDLES) * 3), modelId);
        registerDefaultState(defaultBlockState().setValue(CANDLES, 0));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(CANDLES);
    }

    @Override
    protected net.minecraft.world.InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos,
            net.minecraft.world.entity.player.Player player, net.minecraft.world.phys.BlockHitResult hit) {
        BlockPos main = findMainPos(level, pos, state);
        if (main != null) {
            if (player instanceof net.minecraft.server.level.ServerPlayer reader
                    && com.stardew.craft.farm.GrandpaShrine.interact(reader, main))
                return net.minecraft.world.InteractionResult.CONSUME;
            if (level.isClientSide && !player.isSpectator()
                    && level.dimension() == com.stardew.craft.core.ModDimensions.STARDEW_VALLEY
                    && main.equals(com.stardew.craft.client.ClientPlayerDataCache.unreadShrineNote()))
                return net.minecraft.world.InteractionResult.SUCCESS;
        }
        return net.minecraft.world.InteractionResult.PASS;
    }

    @Override
    public void onRemove(@Nonnull BlockState state, @Nonnull Level level, @Nonnull BlockPos pos,
                         @Nonnull BlockState newState, boolean moving) {
        if (!state.is(newState.getBlock()) && state.getValue(PART) == Part.EXTENSION && !level.isClientSide) {
            BlockPos main = findMainPos(level, pos, state);
            if (main != null && level.getBlockState(main).is(this)) {
                if (!dropsSuppressed()) popResource(level, main, new ItemStack(this));
                // Its footprint starts west of MAIN. Remove MAIN before any other
                // extension, so explosions/automation cannot drop once per cell.
                runWithDropsSuppressed(() -> level.removeBlock(main, false));
            }
        }
        super.onRemove(state, level, pos, newState, moving);
    }
}
