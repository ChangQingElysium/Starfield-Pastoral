package com.stardew.craft.player;

import com.stardew.craft.data.OriginalCollectionRequirements;
import com.stardew.craft.data.VanillaObjectCatalog;
import com.stardew.craft.farm.FarmInstanceRegistry;
import com.stardew.craft.farm.FarmhouseUpgrades;
import com.stardew.craft.mail.MailService;
import com.stardew.craft.item.ModItems;
import com.stardew.craft.museum.MuseumDonationData;
import com.stardew.craft.npc.runtime.NpcFriendshipDataManager;
import com.stardew.craft.time.StardewTimeManager;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;

import java.util.List;

/** Permanent original achievement IDs used by the hat mouse, including pre-existing farmers. */
public final class HatShopAchievements {
    private static final List<VanillaObjectCatalog.Entry> FISH = VanillaObjectCatalog.entriesForCollection(1);
    private static final List<String> POLYCULTURE = List.of("24","188","190","192","248","250","252","400",
            "254","256","258","260","262","264","266","268","433","270","304","398","300","272","274","276","278","280","282","284");
    private static final List<String> MONOCULTURE_ONLY = List.of("454","591","597","593","595");

    // Vanilla Data/Achievements has gaps. GameStateQuery checks exactly the keys in that table.
    private static final List<Integer> ORIGINAL_IDS = List.of(0, 1, 2, 3, 4, 5, 6, 7, 9, 11, 12, 13,
            15, 16, 17, 18, 19, 20, 21, 22, 24, 25, 26, 27, 28, 29, 30, 31, 32, 34, 35, 36, 37,
            38, 39, 40, 41, 42, 44);

    public static boolean earnedAll(PlayerStardewData data) {
        return ORIGINAL_IDS.stream().allMatch(id -> earned(data, id));
    }

    public static void readAllBooks(ServerPlayer player) {
        unlock(player, 35, true);
    }

    public static void forgedInfinityWeapon(ServerPlayer player) {
        unlock(player, 42, true);
    }

    public static void tastedBestLuauSoup(ServerPlayer player) {
        unlock(player, 38, true);
    }

    public static void reachedDangerousMineBottom(ServerPlayer player) {
        unlock(player, 41, true);
    }

    public static void reachedIslandSouth(ServerPlayer player) {
        unlock(player, 40, true);
    }

    public static void metRaccoonFamily(ServerPlayer player) {
        unlock(player, 39, true);
        var award = player.server.getAdvancements().get(ResourceLocation.fromNamespaceAndPath("stardewcraft", "adventure/good_neighbors"));
        if (award != null && !player.getAdvancements().getOrStartProgress(award).isDone())
            player.getAdvancements().award(award, "family");
    }

    private HatShopAchievements() {}

    public static boolean earned(PlayerStardewData data, int id) {
        return data.getStat("achievement_" + id) > 0;
    }

    private static void unlock(ServerPlayer player, int id, boolean reached) {
        if (!reached) return;
        if (!grant(player, id)) return;
        // Game1.getAchievement sends only the shared money and museum milestones to connected farmmates.
        if (id <= 5 || id == 28) {
            var farms = FarmInstanceRegistry.get(player.server);
            for (var other : player.server.getPlayerList().getPlayers()) {
                if (other != player && farms.areFarmmates(player.getUUID(), other.getUUID())) grant(other, id);
            }
        }
    }

    private static boolean grant(ServerPlayer player, int id) {
        var data = PlayerDataManager.getPlayerData(player);
        if (!data.setStat("achievement_" + id, 1)) return false;
        openHatShop(player, data);
        return true;
    }

    private static void openHatShop(ServerPlayer player, PlayerStardewData data) {
        data.setStat("hatShopUnlocked", 1);
        if (!MailService.hasOrWillReceiveMail(data, "hatter")) {
            MailService.addMailForTomorrow(player, "hatter", StardewTimeManager.get().getAbsoluteDay());
        }
    }

    public static void friendships(ServerPlayer player) {
        var points = NpcFriendshipDataManager.get(player.serverLevel()).getPointsForPlayer(player.getUUID()).values();
        long five = points.stream().filter(n -> n >= 1250).count();
        long ten = points.stream().filter(n -> n >= 2500).count();
        unlock(player, 6, five >= 1);
        unlock(player, 11, five >= 4);
        unlock(player, 12, five >= 10);
        unlock(player, 13, five >= 20);
        unlock(player, 7, ten >= 1);
        unlock(player, 9, ten >= 8);
    }

    public static void recipes(ServerPlayer player) {
        var original = OriginalCollectionRequirements.INSTANCE;
        var data = PlayerDataManager.getPlayerData(player);
        long cooked = original.cooking().stream().filter(id -> data.isRecipeUnlocked(id) && data.getRecipeCraftCount(id) > 0).count();
        long crafted = original.crafting().stream().filter(id -> data.getRecipeCraftCount(id) > 0).count();
        unlock(player, 15, cooked >= 10);
        unlock(player, 16, cooked >= 25);
        unlock(player, 17, cooked == original.cooking().size());
        unlock(player, 20, crafted >= 15);
        unlock(player, 21, crafted >= 30);
        unlock(player, 22, crafted == original.crafting().size());
    }

    public static void income(ServerPlayer player) {
        long gold = PlayerDataManager.getPlayerData(player).getTotalMoneyEarned();
        unlock(player, 0, gold >= 15_000);
        unlock(player, 1, gold >= 50_000);
        unlock(player, 2, gold >= 250_000);
        unlock(player, 3, gold >= 1_000_000);
        unlock(player, 4, gold >= 10_000_000);
    }

    public static void catches(ServerPlayer player) {
        var data = PlayerDataManager.getPlayerData(player);
        var ids = data.getCaughtFishIds();
        if (ids.isEmpty()) return;
        long total = 0;
        int species = 0;
        for (var fish : FISH) {
            long caught = ids.stream().filter(id -> fish.key().equals(id) || VanillaObjectCatalog.matchesItemId(fish, id))
                    .mapToLong(data::getFishCatchCount).sum();
            if (caught > 0) species++;
            total += caught;
        }
        unlock(player, 24, species >= 10);
        unlock(player, 25, species >= 24);
        unlock(player, 26, species == FISH.size());
        unlock(player, 27, total >= 100);
    }

    private static long shipped(PlayerStardewData data, String objectId) {
        var source = VanillaObjectCatalog.entryByKey(objectId);
        return data.getAllItemsShipped().entrySet().stream()
                .filter(row -> objectId.equals(row.getKey()) || VanillaObjectCatalog.matchesItemId(source, row.getKey()))
                .mapToLong(java.util.Map.Entry::getValue).sum();
    }

    private static boolean advancement(ServerPlayer player, String name) {
        var holder = player.server.getAdvancements().get(ResourceLocation.fromNamespaceAndPath("stardewcraft", "adventure/" + name));
        return holder != null && player.getAdvancements().getOrStartProgress(holder).isDone();
    }

    public static void museum(ServerPlayer player) {
        int donations = MuseumDonationData.get(player.serverLevel()).getDonatedItems(player.getUUID()).size();
        unlock(player, 28, donations >= 40);
        unlock(player, 5, donations >= 95);
    }

    public static void quests(ServerPlayer player, int completed) {
        unlock(player, 29, completed >= 10);
        unlock(player, 30, completed >= 40);
    }

    public static void wonGrangeDisplay(ServerPlayer player) {
        unlock(player, 37, true);
    }

    public static void refresh(ServerPlayer player) {
        var data = PlayerDataManager.getPlayerData(player);
        if (data.getStat("hatShopUnlocked") == 0 && ORIGINAL_IDS.stream().anyMatch(id -> earned(data, id))) {
            openHatShop(player, data);
        }
        friendships(player);
        recipes(player);
        income(player);
        catches(player);
        var farm = FarmInstanceRegistry.get(player.server).getFarmForPlayer(player.getUUID());
        int house = farm == null ? 0 : FarmhouseUpgrades.get(player.server).tier(farm.getInstanceId());
        unlock(player, 18, house >= 1);
        unlock(player, 19, house >= 2);
        museum(player);
        quests(player, data.getQuestManager().completedQuestCount());
        var shippedIds = data.getShippedBasic();
        if (!shippedIds.isEmpty()) {
            unlock(player, 31, POLYCULTURE.stream().allMatch(id -> shipped(data, id) >= 15));
            unlock(player, 32, java.util.stream.Stream.concat(POLYCULTURE.stream(), MONOCULTURE_ONLY.stream())
                    .anyMatch(id -> shipped(data, id) >= 300));
            unlock(player, 34, VanillaObjectCatalog.entriesForCollection(0).stream()
                    .filter(row -> row.category() != -7 && row.category() != -2)
                    .allMatch(row -> shippedIds.stream().anyMatch(id -> id.equals(row.key()) || VanillaObjectCatalog.matchesItemId(row, id))));
        }
        unlock(player, 35, com.stardew.craft.book.BookService.hasWellRead(player));
        unlock(player, 40, MailService.hasOrWillReceiveMail(data, com.stardew.craft.gingerisland.WillyDockLanding.JOURNEY_FLAG)
                || com.stardew.craft.gingerisland.SouthShoreLeo.hasVisited(player));
        unlock(player, 37, advancement(player, "blue_ribbon"));
        unlock(player, 38, advancement(player, "unforgettable_soup"));
        unlock(player, 42, advancement(player, "infinite_power") || player.getInventory().items.stream().anyMatch(stack ->
                stack.is(ModItems.INFINITY_BLADE.get()) || stack.is(ModItems.INFINITY_DAGGER.get()) || stack.is(ModItems.INFINITY_GAVEL.get())));
    }
}
