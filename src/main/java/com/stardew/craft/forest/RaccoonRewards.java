package com.stardew.craft.forest;

import com.stardew.craft.data.VanillaObjectCatalog;
import com.stardew.craft.item.ModItems;
import com.stardew.craft.mining.GoldenWalnutData;
import com.stardew.craft.player.PlayerDataManager;
import com.stardew.craft.time.StardewTimeManager;
import java.util.UUID;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

final class RaccoonRewards {
    private RaccoonRewards() {}

    static ItemStack forDelivery(ServerPlayer player, UUID farm, int completed) {
        return switch (completed) {
            case 1 -> seeds();
            case 2 -> new ItemStack(ModItems.BOOK_WILD_SEEDS.get());
            case 3 -> new ItemStack(ModItems.RACCOON_HAT.get());
            case 4 -> new ItemStack(ModItems.FAIRY_DUST.get(), 5);
            case 5 -> new ItemStack(ModItems.JUNGLE_FISH_TANK.get());
            default -> switch (RaccoonRequest.generator(player.server.overworld().getSeed(), completed).nextInt(5)) {
                case 0 -> new ItemStack(ModItems.FAIRY_DUST.get(), 7);
                case 1 -> new ItemStack(ModItems.PURPLE_BOOK.get());
                case 2 -> missingShipmentOrBoxes(player, farm);
                case 3 -> new ItemStack(ModItems.STARDROP_TEA.get());
                default -> seeds();
            };
        };
    }

    private static ItemStack missingShipmentOrBoxes(ServerPlayer player, UUID farm) {
        var instance = com.stardew.craft.farm.FarmInstanceRegistry.get(player.server).getFarm(farm);
        if (instance != null && GoldenWalnutData.get(player.server, instance.getInstanceId()).found() >= 100) {
            var shipped = PlayerDataManager.getPlayerData(player).getShippedBasic();
            for (var entry : VanillaObjectCatalog.entriesForCollection(0)) {
                if (shipped.stream().anyMatch(id -> VanillaObjectCatalog.matchesItemId(entry, id))) continue;
                var stack = VanillaObjectCatalog.stackFor(entry);
                if (!stack.isEmpty() && entry.category() != -26 && !"812".equals(entry.key())) return stack;
                break;
            }
        }
        return new ItemStack(ModItems.MYSTERY_BOX.get(), 5);
    }

    static ItemStack seeds() {
        var clock = StardewTimeManager.get();
        return com.stardew.craft.manager.ArtifactDropService.seasonalSeeds(clock.getCurrentSeason(), clock.getCurrentDay(), 25);
    }
}
