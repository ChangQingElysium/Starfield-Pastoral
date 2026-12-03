package com.stardew.craft.npc.runtime;

import com.stardew.craft.core.ModDimensions;
import com.stardew.craft.farm.FarmInstanceRegistry;
import com.stardew.craft.farm.FarmInstance;
import com.stardew.craft.farm.FarmhouseWalls;
import com.stardew.craft.farm.PennyBedroomPacking;
import com.stardew.craft.farm.PennyBedroomPacking.Theme;
import com.stardew.craft.farm.PennyBedroomPacking.Delivery;
import java.util.EnumSet;
import com.stardew.craft.farm.FarmhouseInterior;
import com.stardew.craft.farm.SpouseResidence;
import com.stardew.craft.player.PlayerDataEventHandler;
import com.stardew.craft.player.PlayerDataManager;
import java.util.List;
import java.util.UUID;
import net.minecraft.server.level.ServerPlayer;

/** FarmHouse/4325434 and Farmer.dayupdate share one remodel choice per farmer. */
public final class PennyBedroom {
    public static final String OFFER = "penny_bedroom_offer";
    public static final String TOPIC = "pennyRedecorating";
    private static final List<String> CHOICES = List.of("pennyQuilt0", "pennyQuilt1", "pennyQuilt2", "noQuilt");

    private record Finish(String choice, String wallpaper, String flooring, Theme theme) {}
    private static final List<Finish> FINISHES = List.of(new Finish("pennyQuilt0","107","2",Theme.FOREST),
            new Finish("pennyQuilt1","84","35",Theme.STRAWBERRY), new Finish("pennyQuilt2","95","1",Theme.PIRATE));
    private static final String SURFACES_DONE = "stardewcraft_penny_bedroom_surfaces";

    public static final String QUILT = Delivery.BED.receipt;
    // Initial renovation packs the old furnishings once. Later additions migrate independently.
    private static final EnumSet<Delivery> SUPPLEMENTS = EnumSet.complementOf(
            EnumSet.of(Delivery.PACK_OLD, Delivery.FURNITURE, Delivery.BED));
    private static final String SERVED = "stardewcraft_penny_popover_served";

    private PennyBedroom() {}

    public static void choose(ServerPlayer player, String flag) {
        var data = PlayerDataManager.getPlayerData(player);
        if (!CHOICES.contains(flag) || decided(player)) return;
        if (!flag.equals("noQuilt")) NpcDialogueEventData.get(player.server).activate(player.getUUID(), TOPIC, 2);
        data.addMailFlag(flag);
        PlayerDataEventHandler.syncPlayerData(player, data);
    }

    public static boolean decided(ServerPlayer player) {
        return CHOICES.stream().anyMatch(PlayerDataManager.getPlayerData(player)::hasMailFlag);
    }

    public static void serve(ServerPlayer player, net.minecraft.world.item.Item bun) {
        var data = PlayerDataManager.getPlayerData(player);
        if (!decided(player) || data.hasMailFlag(SERVED)) return;
        bun.getDefaultInstance().finishUsingItem(player.level(), player);
        data.addMailFlag(SERVED);
        PlayerDataEventHandler.syncPlayerData(player, data);
    }

    public static boolean finishOffer(ServerPlayer player) {
        var data = PlayerDataManager.getPlayerData(player);
        if (!decided(player) || !data.hasMailFlag(SERVED)) return false;
        data.removeMailFlag(SERVED);
        PlayerDataEventHandler.syncPlayerData(player, data);
        return true;
    }

    public static void onHomeVisit(ServerPlayer player, FarmInstance farm) {
        var data = PlayerDataManager.getPlayerData(player);
        if (data.hasMailFlag("noQuilt") || data.hasMailFlag("pennyRefurbished") && !data.hasMailFlag(QUILT)) return;
        for (var finish : FINISHES) {
            if (!data.hasMailFlag(finish.choice())) continue;
            var delivery = EnumSet.noneOf(Delivery.class);
            if (!data.hasMailFlag(QUILT)) {
                delivery.add(Delivery.BED);
                if (!data.hasMailFlag(Delivery.PACK_OLD.receipt)) delivery.add(Delivery.PACK_OLD);
                if (!data.hasMailFlag(Delivery.FURNITURE.receipt)) delivery.add(Delivery.FURNITURE);
            }
            for (var part : SUPPLEMENTS) {
                if (part.appliesTo(finish.theme()) && !data.hasMailFlag(part.receipt)) delivery.add(part);
            }
            if (delivery.isEmpty() && data.hasMailFlag(SURFACES_DONE)) return;
            if (NpcDialogueEventData.get(player.server).isActive(player.getUUID(),TOPIC)) return;
            var level = player.serverLevel();
            var home = SpouseResidence.ofResident(level,farm,player.getUUID());
            if (home == null || !home.contains(player.blockPosition())) return;
            if (!delivery.isEmpty()) {
                if (!PennyBedroomPacking.pack(level,home,finish.theme(),delivery)) return;
                for (var part : delivery) data.addMailFlag(part.receipt);
                // Pre-receipt saves could already own the quilt. Never pack that player's room again.
                data.addMailFlag(Delivery.PACK_OLD.receipt);
                data.addMailFlag(Delivery.FURNITURE.receipt);
            }
            if (!data.hasMailFlag(SURFACES_DONE)) {
                if (!FarmhouseWalls.finishPennyBedroom(level,home,finish.wallpaper(),finish.flooring())) return;
                data.addMailFlag(SURFACES_DONE);
            }
            data.addMailFlag("pennyRefurbished");
            PlayerDataEventHandler.syncPlayerData(player,data);
            return;
        }
    }

    static boolean hasSpouseBed(UUID owner) {
        var server = net.neoforged.neoforge.server.ServerLifecycleHooks.getCurrentServer();
        if (server == null) return false;
        var valley = server.getLevel(ModDimensions.STARDEW_VALLEY);
        if (valley == null) return false;
        var friends = NpcFriendshipDataManager.get(valley);
        boolean pendingRoommate = "krobus".equals(friends.committedPartner(owner));
        if (pendingRoommate && friends.get(owner, "krobus").isMarried()) return false;
        var farm = FarmInstanceRegistry.get(server).getFarmForPlayer(owner);
        var home = SpouseResidence.ofResident(valley, farm, owner);
        // At expiration an offline resident's saved furniture counts too.
        return home != null && FarmhouseInterior.hasResidentSpouseBed(valley, home, pendingRoommate);
    }
}
