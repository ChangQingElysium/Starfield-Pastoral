package com.stardew.craft.communitycenter.state;

import com.stardew.craft.farm.FarmInstance;
import com.stardew.craft.farm.FarmInstanceRegistry;

import net.minecraft.server.level.ServerPlayer;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

/**
 * 社区中心与 Joja 进度的归属：同一农场的成员共用一份。
 *
 * <p>原版整个世界只有一座社区中心，所有农夫共用 {@code NetWorldState.Bundles}；本项目一服多农场，
 * 因此按农场共享（与姜岛修船一致）。归属键为农场注册键；不属于任何农场的玩家以自己的 UUID 为键。
 */
public final class CommunityCenterOwnership {

    private CommunityCenterOwnership() {}

    /** 玩家所属社区中心的进度键。 */
    public static UUID key(UUID player) {
        if (player == null) return null;
        UUID owner = FarmInstanceRegistry.get().getOwnerForPlayer(player);
        return owner != null ? owner : player;
    }

    /** Saved progress follows the farm when its owner changes. */
    public static UUID progressKey(UUID player) {
        FarmInstance farm = FarmInstanceRegistry.get().getFarmForPlayer(player);
        return farm == null ? player : farm.getInstanceId();
    }

    /** The physical hall uses the registry key, while its saved progress follows the farm instance. */
    public record Hall(UUID owner, UUID progress) {
        public static Hall capture(UUID farmer) {
            return farmer == null ? new Hall(null, null) : new Hall(key(farmer), progressKey(farmer));
        }

        public boolean current() {
            return equals(capture(owner));
        }

        public boolean belongsTo(UUID candidate) {
            return Objects.equals(owner, candidate) && current();
        }
    }

    /** Town.showDestroyedJoja and Pierre's Wednesday hours use any farmer in the same town. */
    public static boolean hasReopened(net.minecraft.server.level.ServerPlayer player) {
        // An operating cinema on the former store site also proves the store closed,
        // including after a transfer where none of today's members attended the ceremony.
        var data = CommunityCenterSavedData.get(player.serverLevel());
        return FarmCinema.site(data, player.getUUID(), com.stardew.craft.time.StardewTimeManager.get().getAbsoluteDay(),
                false) == FarmCinema.Site.FORMER_STORE || FarmTownHistory.effective(data, player.getUUID(), FarmTownHistory.REOPENED);
    }

    /** 两位玩家是否共用同一座社区中心。 */
    public static boolean shares(UUID player, UUID ccKey) {
        return player != null && ccKey != null && ccKey.equals(key(player));
    }

    public static List<ServerPlayer> onlineFarmers(ServerPlayer player) {
        var players = player.serverLevel().getServer().getPlayerList();
        return farmers(player.getUUID()).stream().map(players::getPlayer).filter(Objects::nonNull).toList();
    }

    /** 与该玩家共用社区中心的全部农夫（含本人）；没有农场时只有本人。 */
    public static List<UUID> farmers(UUID player) {
        FarmInstance farm = FarmInstanceRegistry.get().getFarmForPlayer(player);
        if (farm == null) return List.of(player);
        UUID owner = farm.getOwnerUUID();
        return farm.getAllFarmers().stream().filter(member -> shares(member, owner)).toList();
    }
}
