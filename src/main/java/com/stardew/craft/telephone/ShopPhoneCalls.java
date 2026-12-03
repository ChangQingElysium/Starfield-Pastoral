package com.stardew.craft.telephone;

import com.stardew.craft.animal.runtime.LivestockShop;
import com.stardew.craft.building.BuildingCatalogService;
import com.stardew.craft.building.runtime.BuildingWorldData;
import com.stardew.craft.core.ModDimensions;
import com.stardew.craft.cutscene.server.EventSeenData;
import com.stardew.craft.farm.FarmInstanceRegistry;
import com.stardew.craft.farm.FarmhouseUpgrades;
import com.stardew.craft.network.payload.OpenShopScreenPayload;
import com.stardew.craft.npc.runtime.NpcRuntimeDataManager;
import com.stardew.craft.player.PlayerDataManager;
import com.stardew.craft.player.PlayerStardewDataAPI;
import com.stardew.craft.shop.*;
import com.stardew.craft.time.StardewTimeManager;
import java.util.List;
import java.util.Locale;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import com.stardew.craft.port.net.neoforged.neoforge.network.PacketDistributor;

/** DefaultPhoneHandler decides who answers. The same catalogues as the counters supply the quotes. */
final class ShopPhoneCalls {
    enum Number {
        ROBIN("Carpenter"), CLINT("Blacksmith"), PIERRE("SeedShop"), MARNIE("AnimalShop"),
        GUS("Saloon"), MARLON("AdventureGuild");
        final String shop;
        Number(String shop) { this.shop = shop; }
        String npc() { return name().toLowerCase(Locale.ROOT); }
    }

    record Greeting(String line, boolean machine) {}
    static Greeting greeting(Number number, boolean festival, String schedule, int minute, int days,
                             boolean pierreOpenWednesday, boolean wednesday, boolean dish, boolean rare) {
        if (festival) return new Greeting(number == Number.MARNIE ? "closedday" : "festival", true);
        if (days > 0 && (number == Number.CLINT || number == Number.ROBIN))
            return new Greeting(days == 1 ? "working_oneday" : "working", false);
        String key = schedule.toLowerCase(Locale.ROOT);
        String open = rare ? "open_rare" : "open";
        return switch (number) {
            case MARNIE -> {
                if (List.of("fall_18","winter_18","tue","tuesday","mon","monday").contains(key))
                    yield new Greeting("closedday", true);
                yield business(minute, 9, 16, open);
            }
            case CLINT -> List.of("fri","friday","winter_16").contains(key)
                    ? new Greeting("festival", true) : business(minute, 9, 16, open);
            case ROBIN -> switch (key) {
                case "summer_18" -> new Greeting("festival", true);
                case "tue", "tuesday" -> new Greeting("workout", true);
                default -> business(minute, 9, 17, open);
            };
            case PIERRE -> wednesday && !pierreOpenWednesday ? new Greeting("closed", true)
                    : business(minute, 9, 17, open);
            case GUS -> {
                boolean serving = minute >= 12*60 && minute < 24*60 && (!key.equals("fall_4") || minute >= 17*60);
                if (serving) yield new Greeting(dish ? open : "open_nodishoftheday", false);
                yield new Greeting(dish && minute < 24*60 ? "closed" : "closed_nodishoftheday", true);
            }
            case MARLON -> throw new IllegalArgumentException("Guild recovery has a dedicated greeting");
        };
    }

    private static Greeting business(int minutes, int start, int end, String open) {
        boolean working = minutes >= start*60 && minutes < end*60;
        return new Greeting(working ? open : "closed", !working);
    }

    static void greet(ServerPlayer player, Number number) {
        var valley = player.server.getLevel(ModDimensions.STARDEW_VALLEY);
        var state = valley == null ? null : NpcRuntimeDataManager.get(valley).states().get(number.npc());
        var time = StardewTimeManager.get();
        int days = switch (number) {
            case CLINT -> PlayerDataManager.getPlayerData(player).getDaysLeftForToolUpgrade();
            case ROBIN -> constructionDays(player);
            default -> 0;
        };
        var dish = number == Number.GUS ? SaloonService.dailyDish(player) : null;
        var greeting = greeting(number, ShopHoursService.storesClosedForFestival(),
                state == null ? "" : state.activeScheduleKey(), time.getCurrentTime(), days,
                number == Number.PIERRE && EventSeenData.get(player.serverLevel()).hasSeen(player.getUUID(), "191393"),
                (time.getCurrentDay()-1)%7 == 2, dish != null, player.getRandom().nextDouble() < .01);
        String key = "stardewcraft.telephone." + number.npc() + "_" + greeting.line();
        var line = dish != null ? Component.translatable(key, dish.item().getHoverName()) : Component.translatable(key, days);
        GuildPhoneMenu.speak(player, number.npc(), line, greeting.machine());
    }

    private static int constructionDays(ServerPlayer player) {
        var farm = FarmInstanceRegistry.get(player.server).getFarmForPlayer(player.getUUID());
        if (farm == null) return 0;
        var id = farm.getInstanceId();
        int days = FarmhouseUpgrades.get(player.server).remainingDays(id, StardewTimeManager.get().getAbsoluteDay());
        if (days > 0) return days;
        var buildings = BuildingWorldData.get(player.server);
        for (var b : buildings.all()) if (b.farmId().equals(id)) {
            var order = buildings.order(b.id());
            if (order != null && order.remainingDays() > 0) return order.remainingDays();
        }
        return 0;
    }

    static int houseTier(ServerPlayer player) {
        var farm = FarmInstanceRegistry.get(player.server).getFarmForPlayer(player.getUUID());
        return farm == null ? 0 : FarmhouseUpgrades.get(player.server).tier(farm.getInstanceId());
    }

    static List<String> options(Number number, int tier) {
        return switch (number) {
            case ROBIN -> tier < 3 ? List.of("checkseedstock","checkhousecost","checkbuildingcost")
                    : List.of("checkseedstock","checkbuildingcost");
            case CLINT -> List.of("checktoolcost");
            case PIERRE -> List.of("checkseedstock");
            case MARNIE -> List.of("checkanimalprices");
            default -> List.of();
        };
    }

    static boolean toolInProgress(ServerPlayer player) {
        return PlayerDataManager.getPlayerData(player).getDaysLeftForToolUpgrade() > 0;
    }

    static void quote(ServerPlayer player, Number number, String option) {
        switch (option) {
            case "checkhousecost" -> GuildPhoneMenu.speak(player, "robin", Component.translatable(
                    "stardewcraft.telephone.house_" + (houseTier(player)+1)), true);
            case "checkbuildingcost" -> BuildingCatalogService.openPhonePrices(player);
            case "checkanimalprices" -> LivestockShop.showPhonePrices(player);
            case "checkseedstock", "checktoolcost" -> {
                if (number == Number.CLINT && toolInProgress(player)) {
                    var data = PlayerDataManager.getPlayerData(player);
                    var tool = data.getToolUpgradeStack(player.level().registryAccess());
                    if (tool.isEmpty()) tool = net.minecraft.core.registries.BuiltInRegistries.ITEM.get(
                            new net.minecraft.resources.ResourceLocation(data.getToolBeingUpgraded())).getDefaultInstance();
                    GuildPhoneMenu.speak(player, "clint", Component.translatable("stardewcraft.telephone.clint_tool", tool.getHoverName()), false);
                    return;
                }
                String id = number == Number.ROBIN ? "CarpenterShop" : number == Number.CLINT ? "ClintUpgrade" : "SeedShop";
                var stock = number == Number.CLINT ? ToolUpgradeData.offers(player).stream().map(e -> e.getValue().shopEntry()).toList()
                        : ShopRegistry.getFilteredItemsForPlayer(id, ShopRegistry.get(id), player);
                PacketDistributor.sendToPlayer(player, new OpenShopScreenPayload("PhoneQuote/" + id,
                        PlayerStardewDataAPI.getMoney(player), stock, number.npc(), "", List.of()));
            }
        }
    }
    private ShopPhoneCalls() {}
}
