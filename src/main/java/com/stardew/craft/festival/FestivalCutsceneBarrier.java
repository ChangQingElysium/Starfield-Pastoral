package com.stardew.craft.festival;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import java.util.Set;
import java.util.UUID;
import java.util.function.Predicate;

final class FestivalCutsceneBarrier {
    private FestivalCutsceneBarrier() {}

    static boolean needsPlayback(UUID player, Set<UUID> cast, Set<UUID> finished) {
        return cast.contains(player) && !finished.contains(player);
    }

    static boolean ready(ServerLevel level, Set<UUID> cast, Set<UUID> finished, Predicate<ServerPlayer> participant) {
        return ready(cast, finished, id -> {
            ServerPlayer player = level.getServer().getPlayerList().getPlayer(id);
            return player != null && player.serverLevel() == level && !player.hasDisconnected() && participant.test(player);
        });
    }

    static boolean ready(Set<UUID> cast, Set<UUID> finished, Predicate<UUID> present) {
        if (finished.isEmpty()) {
            return false;
        }
        boolean hasViewer = false;
        for (UUID id : cast) {
            if (present.test(id)) {
                hasViewer = true;
                if (!finished.contains(id)) {
                    return false;
                }
            }
        }
        return hasViewer;
    }
}
