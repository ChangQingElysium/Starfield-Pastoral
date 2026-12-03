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

    public static Optional<FarmInstance> host(ServerLevel level) {
        if (level.dimension() != ModDimensions.STARDEW_VALLEY) return Optional.empty();
        return (IslandContext.isBound(level, INSIDE_DOOR) ? IslandContext.farm(level, INSIDE_DOOR)
                : IslandParrotWorks.WEST.farm(level)).filter(IslandParrotWorks.WEST::completed);
    }

    // IslandWest.IsQiWalnutRoomDoorUnlocked in the local 1.6.15 reference.
    static int doorCount(int found) {
        return Math.max(0, found - 1);
    }

    @javax.annotation.Nullable
    public static Component closedReason(ServerLevel level) {
        var farm = host(level);
        if (farm.isEmpty()) return Component.translatable("stardewcraft.shop.hours.locked");
        int count = doorCount(GoldenWalnutData.get(level.getServer(), farm.get().getInstanceId()).found());
        return count >= REQUIRED ? null : Component.translatable("ginger.qi.door_locked", count, REQUIRED);
    }
}
