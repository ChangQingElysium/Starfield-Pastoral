package com.stardew.craft.gingerisland;

import com.stardew.craft.core.ModDimensions;
import com.stardew.craft.farm.FarmInstance;
import com.stardew.craft.mining.GoldenWalnutData;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;

/** The west-island room uses the visited island's cumulative walnut count. */
public final class QiWalnutRoom {
    public static final String ENTER = "qi_walnut_room_enter";
    public static final BlockPos OUTSIDE_DOOR = new BlockPos(83, 60, 1872);
    public static final BlockPos INSIDE_DOOR = new BlockPos(83, 53, 1872);
    public static final BlockPos OUTSIDE_SAFE = OUTSIDE_DOOR.south(2);
    public static final BlockPos CHALLENGE_BOARD = new BlockPos(79, 53, 1864);
    static final BlockPos COMPUTER = new BlockPos(85, 53, 1863);
    private static final int REQUIRED = 100;

    private QiWalnutRoom() {}

    /** The authored room in the valley. Island instances need {@link #host(ServerLevel, BlockPos)}. */
    public static Optional<FarmInstance> host(ServerLevel level) {
        if (level.dimension() != ModDimensions.STARDEW_VALLEY) return Optional.empty();
        return host(level, INSIDE_DOOR);
    }

    /** The room on the island copy containing {@code at}, in the valley or an island instance. */
    public static Optional<FarmInstance> host(ServerLevel level, BlockPos at) {
        if (!island(level)) return Optional.empty();
        var door = INSIDE_DOOR.offset(IslandInstanceSlots.translation(level, at));
        return (IslandContext.isBound(level, door) ? IslandContext.farm(level, door)
                : IslandParrotWorks.WEST.farmAt(level, door)).filter(IslandParrotWorks.WEST::completed);
    }

    static boolean island(net.minecraft.world.level.Level level) {
        return level.dimension() == ModDimensions.STARDEW_VALLEY || level.dimension() == IslandInstanceSlots.DIMENSION;
    }

    /** Room regions are registered once, in valley coordinates; instance positions are mapped back first. */
    public static boolean inRoom(net.minecraft.world.level.Level level, BlockPos pos) {
        return island(level) && com.stardew.craft.api.v1.world.StardewLocations.find(ModDimensions.STARDEW_VALLEY.location(),
                        pos.subtract(IslandInstanceSlots.translation(level, pos)))
                .filter(location -> "QiNutRoom".equals(location.ledgerId())).isPresent();
    }

    // IslandWest.IsQiWalnutRoomDoorUnlocked in the local 1.6.15 reference.
    static int doorCount(int found) {
        return Math.max(0, found - 1);
    }

    @javax.annotation.Nullable
    public static Component closedReason(ServerLevel level) {
        return closedReason(level.getServer(), host(level));
    }

    @javax.annotation.Nullable
    public static Component closedReason(ServerLevel level, BlockPos at) {
        return closedReason(level.getServer(), host(level, at));
    }

    @javax.annotation.Nullable
    private static Component closedReason(net.minecraft.server.MinecraftServer server, Optional<FarmInstance> farm) {
        if (farm.isEmpty()) return Component.translatable("stardewcraft.shop.hours.locked");
        int count = doorCount(GoldenWalnutData.get(server, farm.get().getInstanceId()).found());
        return count >= REQUIRED ? null : Component.translatable("ginger.qi.door_locked", count, REQUIRED);
    }
}
