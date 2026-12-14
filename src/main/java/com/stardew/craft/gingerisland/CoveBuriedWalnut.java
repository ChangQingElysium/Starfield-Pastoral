package com.stardew.craft.gingerisland;

import com.stardew.craft.block.ModBlocks;
import com.stardew.craft.core.ModDimensions;
import com.stardew.craft.farm.FarmInstance;
import com.stardew.craft.mining.GoldenWalnutData;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

public final class CoveBuriedWalnut {
    // Back (36,26) on both cave maps. Bind the soil surface, one block below the player's feet.
    private static final BlockPos SOIL = new BlockPos(269, 49, 1911);
    private static final String KEY = "Buried_IslandSouthEastCave_36_26";

    private CoveBuriedWalnut() {}

    public static boolean isSite(Level level, BlockPos pos, BlockState state) {
        return (level.dimension() == ModDimensions.STARDEW_VALLEY || level.dimension() == IslandInstanceSlots.DIMENSION)
                && SOIL.equals(pos.subtract(IslandInstanceSlots.translation(level, pos)))
                && state.is(ModBlocks.MINE_EARTH_LOOSE_SOIL.get());
    }

    private static Optional<UUID> eligibleFarm(ServerPlayer player) {
        if (player.isSpectator()) return Optional.empty();
        var resort = IslandParrotWorks.RESORT;
        var level = player.serverLevel();
        var host = level.dimension() == IslandInstanceSlots.DIMENSION
                ? IslandContext.farm(level, resort.perch.offset(IslandInstanceSlots.translation(level, player.blockPosition())))
                : resort.farm(level);
        return host.filter(resort::completed).map(FarmInstance::getInstanceId)
                .filter(id -> IslandContext.canModify(player, id)
                        && !GoldenWalnutData.get(player.server, id).isCollected(KEY));
    }

    public static boolean canDig(ServerPlayer player) {
        return eligibleFarm(player).isPresent();
    }

    public static boolean dig(ServerPlayer player, BlockPos pos) {
        var level = player.serverLevel();
        var state = level.getBlockState(pos);
        if (!isSite(level, pos, state) || !level.getBlockState(pos.above()).getCollisionShape(level, pos.above()).isEmpty()) return false;
        var farm = eligibleFarm(player);
        if (farm.isEmpty() || !WalnutDebris.tryReward(level, pos.above(), 1, farm)) return false;
        GoldenWalnutData.get(player.server, farm.get()).markCollectedNut(KEY);
        level.playSound(null, pos, SoundEvents.HOE_TILL, SoundSource.BLOCKS, 1, 1);
        level.levelEvent(2001, pos, Block.getId(state));
        return true;
    }
}
