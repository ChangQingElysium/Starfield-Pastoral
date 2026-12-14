package com.stardew.craft.npc.runtime;

import com.stardew.craft.farm.FarmInstance;
import com.stardew.craft.farm.FarmInstanceRegistry;
import com.stardew.craft.farm.FarmPermissionManager;
import com.stardew.craft.network.payload.OpenFarmSelectionPayload;
import com.stardew.craft.network.payload.OpenLewisConfirmPayload;
import com.stardew.craft.player.PlayerDisplayName;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import com.stardew.craft.port.net.neoforged.neoforge.network.PacketDistributor;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Lewis lets one farmer leave a shared farm. The farm itself stays; an owner who leaves hands it to
 * another farmer first. The menu only offers this while the farm has more than one farmer.
 */
public final class FarmLeaveService {
    private static final Map<UUID, Pending> PENDING = new ConcurrentHashMap<>();

    private FarmLeaveService() {
    }

    public static boolean canLeave(ServerPlayer player) {
        FarmInstance farm = FarmInstanceRegistry.get(player.server).getFarmForPlayer(player.getUUID());
        return farm != null && farm.isFarmer(player.getUUID()) && farm.getFarmerCount() > 1;
    }

    public static void requestLeave(ServerPlayer player) {
        FarmInstanceRegistry registry = FarmInstanceRegistry.get(player.server);
        FarmInstance farm = registry.getFarmForPlayer(player.getUUID());
        if (!canLeave(player)) {
            player.displayClientMessage(Component.translatable("stardewcraft.lewis.farm_leave.alone"), false);
            return;
        }
        UUID requestId = UUID.randomUUID();
        PENDING.values().removeIf(p -> p.playerId().equals(player.getUUID()));
        if (farm.getOwnerUUID().equals(player.getUUID())) {
            UUID successor = successor(player.server, farm);
            PENDING.put(requestId, new Pending(player.getUUID(), farm.getOwnerUUID(), successor));
            send(player, requestId, "stardewcraft.lewis.farm_leave.owner_question",
                    List.of(farm.getFarmName(), PlayerDisplayName.get(player.server, successor)));
        } else {
            PENDING.put(requestId, new Pending(player.getUUID(), farm.getOwnerUUID(), null));
            send(player, requestId, "stardewcraft.lewis.farm_leave.question", List.of(farm.getFarmName()));
        }
    }

    public static void handleConfirm(ServerPlayer player, UUID requestId, boolean accepted) {
        Pending pending = PENDING.get(requestId);
        if (pending == null || !pending.playerId().equals(player.getUUID())) return;
        PENDING.remove(requestId);
        if (!accepted) return;
        if (!leave(player.server, player.getUUID(), pending.ownerId(), pending.successor())) {
            player.displayClientMessage(Component.translatable("stardewcraft.lewis.farm_leave.changed"), false);
        }
    }

    /** Applies the departure checked against the farm as it is now; false when it no longer matches. */
    static boolean leave(MinecraftServer server, UUID playerId, UUID ownerId, UUID successor) {
        FarmInstanceRegistry registry = FarmInstanceRegistry.get(server);
        FarmInstance farm = registry.getFarm(ownerId);
        if (farm == null || !farm.isFarmer(playerId) || farm.getFarmerCount() <= 1) return false;
        String farmName = farm.getFarmName();
        UUID remainingOwner = ownerId;
        if (ownerId.equals(playerId)) {
            if (successor == null || !farm.getMembers().contains(successor)) return false;
            if (!registry.transferFarm(ownerId, successor, PlayerDisplayName.get(server, successor))) return false;
            FarmPermissionManager.get().transferPermissions(ownerId, successor);
            remainingOwner = successor;
        }
        FarmInstance current = registry.getFarm(remainingOwner);
        // A full farm's transfer already leaves the old owner out.
        if (current != null && current.isFarmer(playerId) && !registry.removeMember(remainingOwner, playerId)) return false;

        String leaverName = PlayerDisplayName.get(server, playerId);
        FarmInstance remaining = registry.getFarm(remainingOwner);
        if (remaining != null) {
            for (UUID farmer : remaining.getAllFarmers()) {
                ServerPlayer online = server.getPlayerList().getPlayer(farmer);
                if (online == null) continue;
                online.displayClientMessage(Component.translatable("stardewcraft.lewis.farm_leave.member_left", leaverName), false);
                if (!remainingOwner.equals(ownerId) && farmer.equals(remainingOwner)) {
                    online.displayClientMessage(Component.translatable("stardewcraft.lewis.farm_leave.now_owner", farmName), false);
                }
            }
        }
        ServerPlayer leaver = server.getPlayerList().getPlayer(playerId);
        if (leaver != null) {
            com.stardew.craft.player.PlayerDataEventHandler.syncPlayerData(
                    leaver, com.stardew.craft.player.PlayerDataManager.getPlayerData(leaver));
            leaver.displayClientMessage(Component.translatable("stardewcraft.lewis.farm_leave.completed", farmName), false);
            PacketDistributor.sendToPlayer(leaver, new OpenFarmSelectionPayload());
        }
        return true;
    }

    /** An online farmhand keeps the farm running; otherwise the longest-standing farmhand. */
    static UUID successor(MinecraftServer server, FarmInstance farm) {
        for (UUID member : farm.getMembers()) {
            if (server.getPlayerList().getPlayer(member) != null) return member;
        }
        return farm.getMembers().get(0);
    }

    private static void send(ServerPlayer player, UUID requestId, String questionKey, List<String> args) {
        PacketDistributor.sendToPlayer(player, new OpenLewisConfirmPayload(
                requestId, OpenLewisConfirmPayload.KIND_FARM_LEAVE, questionKey, args,
                "stardewcraft.dialog.yes", "stardewcraft.dialog.no"));
    }

    private record Pending(UUID playerId, UUID ownerId, UUID successor) {
    }
}
