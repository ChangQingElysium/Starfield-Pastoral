package com.stardew.craft.block.utility;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

/** Two-by-two island obelisk. Legacy models projected 0.01 pixels into a fifth layer. */
public final class IslandObeliskBlock extends WizardBuildingBlock {
    public IslandObeliskBlock(Properties properties) {
        super(properties, WizardBuildingKind.ISLAND_OBELISK, 4, 0, 4, 28, 64, 28);
    }

    @Override
    public BlockState playerWillDestroy(Level level, BlockPos pos, BlockState state, net.minecraft.world.entity.player.Player player) {
        // The extension callback tears down the root before the ordinary break-permission hook runs.
        if (state.getValue(PART) == Part.EXTENSION && otherOwner(level, pos, state, player) != null) return state;
        return super.playerWillDestroy(level, pos, state, player);
    }

    @Override
    protected ItemStack extensionRemovalDrop(Level level, BlockPos mainPos) {
        return boundDrop(level.getBlockEntity(mainPos));
    }

    @Override
    protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        if (state.getValue(PART) == Part.MAIN) clearLegacyCap(level, pos, state);
    }

    @Override
    public void onRemove(BlockState state, Level level, BlockPos pos, BlockState next, boolean moving) {
        if (!moving && !state.is(next.getBlock()) && state.getValue(PART) == Part.MAIN && level instanceof ServerLevel server) {
            clearLegacyCap(server, pos, state);
        }
        super.onRemove(state, level, pos, next, moving);
    }

    private void clearLegacyCap(ServerLevel level, BlockPos root, BlockState main) {
        for (var offset : occupiedOffsets(main.getValue(FACING))) {
            if (offset.dy() != 0) continue;
            var cap = root.offset(offset.dx(), 4, offset.dz());
            var old = level.getBlockState(cap);
            if (old.is(this) && old.getValue(PART) == Part.EXTENSION && old.getValue(FACING) == main.getValue(FACING)
                    && findMainPos(level, cap, old) == null) {
                level.setBlock(cap, old.getFluidState().createLegacyBlock(), 35);
            }
        }
    }
}
