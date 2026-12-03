package com.stardew.craft.gingerisland;

import com.stardew.craft.api.v1.world.StardewLocations;
import com.stardew.craft.block.decor.MapDecorStaticBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

/** The existing Qi cat is interactive when placed in an actual walnut room. */
public final class PerfectionTrackerBlock extends MapDecorStaticBlock {
    PerfectionTrackerBlock(Properties properties, String model) {
        super(properties, model);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        BlockPos main = findMainPos(level, pos, state);
        if (main == null || StardewLocations.find(level, main)
                .filter(region -> region.ledgerId().equals("QiNutRoom")).isEmpty()) return InteractionResult.PASS;
        if (player instanceof ServerPlayer server) PerfectionTracker.read(server, main);
        return InteractionResult.sidedSuccess(level.isClientSide);
    }
}
