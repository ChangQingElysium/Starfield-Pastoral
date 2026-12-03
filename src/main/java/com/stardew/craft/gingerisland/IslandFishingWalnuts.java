package com.stardew.craft.gingerisland;

import com.stardew.craft.fishing.data.FishingDataManager;
import com.stardew.craft.mining.GoldenWalnutData;
import com.stardew.craft.mining.WalnutFeedback;
import com.stardew.craft.player.PlayerDataManager;
import com.stardew.craft.time.StardewTimeManager;
import com.stardew.craft.util.StardewDeterministicRandom;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;

/** The five IslandFishing drops are shared across the visited island's fishing waters. */
public final class IslandFishingWalnuts {
    private static final String KEY = "IslandFishing";
    private static final Set<String> WATERS = Set.of("IslandSouth", "IslandWest", "IslandNorth",
            "IslandEast", "IslandFarmCave", "IslandSouthEast", "IslandSouthEastCave", "Caldera", "VolcanoDungeon");

    private IslandFishingWalnuts() {}

    public static StardropPool.Catch reel(ServerPlayer player, BlockPos bobber) {
        var level = player.serverLevel();
        if (player.isSpectator() || !IslandClimate.contains(level.dimension(), bobber)
                && !IslandContext.isBound(level, bobber)) return StardropPool.Catch.EMPTY;
        var stats = PlayerDataManager.getPlayerData(player);
        int casts = stats.getStat("timesFished");
        var roll = StardewDeterministicRandom.createFromDoubles(StardewTimeManager.get().getAbsoluteDay(),
                casts, player.server.overworld().getSeed(), 0, 0);
        if (roll.nextDouble() >= .15) return StardropPool.Catch.EMPTY;
        var keys = FishingDataManager.resolveVanillaAlignedLocationKeysStatic(level, level.getBiome(bobber), bobber);
        if (keys.stream().noneMatch(WATERS::contains) && !VolcanoPassages.room(level, bobber)) return StardropPool.Catch.EMPTY;
        var farm = IslandWeather.host(level, bobber);
        if (farm.isEmpty() || !IslandContext.canModify(player, farm.get())) return StardropPool.Catch.EMPTY;
        var ledger = GoldenWalnutData.get(player.server, farm.get());
        if (ledger.limitedDrops(KEY) >= 5) return StardropPool.Catch.EMPTY;

        boolean multiplayer = player.server.isDedicatedServer() || player.server.isPublished() || player.server.getPlayerCount() > 1;
        if (multiplayer && !WalnutDebris.tryReward(level, bobber, 1, farm)) return StardropPool.Catch.EMPTY;
        ledger.reserveLimitedDrop(KEY, 5);
        if (multiplayer) return StardropPool.Catch.DROPPED;
        WalnutFeedback.collect(player, farm, 1, false, true);
        return StardropPool.Catch.CAUGHT;
    }
}
