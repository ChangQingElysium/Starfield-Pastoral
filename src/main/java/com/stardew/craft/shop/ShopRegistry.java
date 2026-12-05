package com.stardew.craft.shop;

import com.stardew.craft.communitycenter.state.CCStoryFlags;
import com.stardew.craft.util.StardewDeterministicRandom;
import com.stardew.craft.StardewCraft;
import com.stardew.craft.api.v1.item.StardewItemDataApi;
import com.stardew.craft.api.v1.shop.StardewShopDefinition;
import com.stardew.craft.api.v1.shop.StardewShopEntry;
import com.stardew.craft.api.v1.shop.StardewShopInventoryContext;
import com.stardew.craft.api.v1.shop.StardewShopInventoryProviders;
import com.stardew.craft.core.ModTags;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

import java.util.*;
import java.util.stream.Collectors;

/**
 * Server-side static registry of shop definitions.
 *
 * SalableItemTags mapping (SDV Data/Shops.json → MC IStardewItem.getItemTypeKey()):
 *
 *   SeedShop  : crop,fruit,seed,fertilizer,cooking,cooking_ingredient,
 *               animal_product,artisan_goods,artisan_animal_quality,forage
 *   FishShop  : fish,legendary_fish,crabpot,fishing equipment
 *   AnimalShop: animal_product,artisan_animal_quality
 *   Blacksmith: mineral plus item tags stardewcraft:ores / stardewcraft:bars / coal
 *
 * Season constants: 0=spring, 1=summer, 2=fall, 3=winter  (matches StardewTimeManager)
 */
public final class ShopRegistry {

    // Original SYNCED_CHOICE day fair_tokens 1 5, in its source roll order.
    private static final List<String> FAIR_DAILY_PRIZES = List.of(
            "stardewcraft:triple_shot_espresso", "stardewcraft:pepper_poppers",
            "stardewcraft:glowstone_ring", "stardewcraft:hay", "stardewcraft:mixed_seeds");

    private record TravelingCartPortraitEntry(String npcId, String itemId) {}

    // Season indices – mirrors StardewTimeManager.currentSeason values
    private static final int SPRING = 0;
    private static final int SUMMER = 1;
    private static final int FALL   = 2;
    private static final int WINTER = 3;

    public record ShopDefinition(
        String              shopId,
        String              ownerNpcId,
        String              ownerDialogue,
        List<ShopItemEntry> items,
        /** itemTypeKeys whose items this shop will buy from the player. */
        Set<String>         acceptedSellTypes,
        List<ResourceLocation> inventoryProviders
    ) {
        public ShopDefinition(
                String shopId,
                String ownerNpcId,
                String ownerDialogue,
                List<ShopItemEntry> items,
                Set<String> acceptedSellTypes
        ) {
            this(shopId, ownerNpcId, ownerDialogue, items, acceptedSellTypes, List.of());
        }

        public ShopDefinition {
            items = List.copyOf(items);
            acceptedSellTypes = Set.copyOf(acceptedSellTypes);
            inventoryProviders = List.copyOf(inventoryProviders);
        }

        /**
         * Returns items that should currently be visible in the shop given
         * the current season and year.  Mirrors SDV ShopBuilder.CheckItemCondition.
         */
        public List<ShopItemEntry> getAvailableItems(int season, int year) {
            return items.stream()
                    .filter(e -> e.isAvailableIn(season, year))
                    .collect(Collectors.toList());
        }
    }

    private static final String TRAVELING_CART_RARECROW_ID = "stardewcraft:scarecrow_4";
    private static final List<TravelingCartPortraitEntry> TRAVELING_CART_PORTRAITS = List.of(
        new TravelingCartPortraitEntry("abigail", "stardewcraft:abigail_portrait"),
        new TravelingCartPortraitEntry("emily", "stardewcraft:emily_portrait"),
        new TravelingCartPortraitEntry("haley", "stardewcraft:haley_portrait"),
        new TravelingCartPortraitEntry("leah", "stardewcraft:leah_portrait"),
        new TravelingCartPortraitEntry("penny", "stardewcraft:penny_portrait"),
        new TravelingCartPortraitEntry("maru", "stardewcraft:maru_portrait"),
        new TravelingCartPortraitEntry("alex", "stardewcraft:alex_portrait"),
        new TravelingCartPortraitEntry("sebastian", "stardewcraft:sebastian_portrait"),
        new TravelingCartPortraitEntry("harvey", "stardewcraft:harvey_portrait"),
        new TravelingCartPortraitEntry("sam", "stardewcraft:sam_portrait"),
        new TravelingCartPortraitEntry("elliott", "stardewcraft:elliott_portrait"),
        new TravelingCartPortraitEntry("shane", "stardewcraft:shane_portrait"),
        new TravelingCartPortraitEntry("krobus", "stardewcraft:krobus_portrait")
    );
    private static final List<String> TRAVELING_CART_SKILL_BOOKS = List.of(
        "stardewcraft:skill_book_0",
        "stardewcraft:skill_book_1",
        "stardewcraft:skill_book_2",
        "stardewcraft:skill_book_3",
        "stardewcraft:skill_book_4"
    );
    private static final List<String> BOOKSELLER_SKILL_BOOKS = List.of(
        "stardewcraft:skill_book_0",
        "stardewcraft:skill_book_1",
        "stardewcraft:skill_book_2",
        "stardewcraft:skill_book_3",
        "stardewcraft:skill_book_4"
    );
    private static final List<String> BOOKSELLER_RANDOM_POWER_BOOKS = List.of(
        "stardewcraft:book_trash",
        "stardewcraft:book_crabbing",
        "stardewcraft:book_bombs",
        "stardewcraft:book_roe",
        "stardewcraft:book_wild_seeds",
        "stardewcraft:book_woodcutting",
        "stardewcraft:book_defense",
        "stardewcraft:book_friendship",
        "stardewcraft:book_void",
        "stardewcraft:book_marlon",
        "stardewcraft:book_artifact"
    );
    private static final List<String> BOOKSELLER_TRADE_JELLIES = List.of(
        "stardewcraft:cave_jelly",
        "stardewcraft:river_jelly",
        "stardewcraft:sea_jelly"
    );
    // SDV Book_Void trades BC 158/156 (slime machines), never a storage chest.
    private static final List<String> BOOKSELLER_TRADE_SLIME_MACHINES = List.of(
        "stardewcraft:slime_egg_press",
        "stardewcraft:slime_incubator"
    );
    private static final List<String> BOOKSELLER_TRADE_ARTIFACT_ITEMS = List.of(
        "stardewcraft:treasure_chest",
        "stardewcraft:artifact_trove"
    );
    /** Festival data IDs and original shop IDs address the same stock ledger. */
    public static String canonicalFestivalId(String shopId) {
        if (shopId.indexOf(':') < 0) return shopId;
        ResourceLocation id = ResourceLocation.tryParse(shopId);
        var shop = id == null ? null : ShopDataLoader.getDefinition(id);
        if (shop != null && (shop.legacyId().startsWith("Festival_") || shop.legacyId().startsWith("DesertFestival_"))) {
            return shop.legacyId();
        }
        return shopId;
    }

    public static ShopDefinition get(String shopId) {
        ResourceLocation modernId = ResourceLocation.tryParse(shopId);
        if (modernId != null) {
            StardewShopDefinition definition = ShopDataLoader.getDefinition(modernId);
            if (definition != null) return fromData(modernId, definition);
        }
        return ShopDataLoader.snapshot().definitions().entrySet().stream()
                .filter(entry -> entry.getValue().legacyId().equals(shopId))
                .findFirst()
                .map(entry -> fromData(entry.getKey(), entry.getValue()))
                .orElse(null);
    }

    public static List<String> allShopIds() {
        List<String> ids = new ArrayList<>();
        ShopDataLoader.snapshot().definitions().entrySet().stream()
                .map(entry -> entry.getValue().legacyId().isBlank()
                        ? entry.getKey().toString() : entry.getValue().legacyId())
                .filter(id -> !ids.contains(id))
                .forEach(ids::add);
        return ids;
    }

    private static ShopDefinition fromData(ResourceLocation id, StardewShopDefinition definition) {
        List<ShopItemEntry> entries = definition.entries().stream()
                .map(ShopRegistry::fromDataEntry)
                .toList();
        return new ShopDefinition(
                definition.legacyId().isBlank() ? id.toString() : definition.legacyId(),
                definition.ownerNpc(),
                definition.ownerDialogue(),
                entries,
                Set.copyOf(definition.acceptedSellTypes()),
                definition.inventoryProviders());
    }

    private static ShopItemEntry fromDataEntry(StardewShopEntry entry) {
        return new ShopItemEntry(
                entry.item(), entry.displayName(), entry.description(), entry.price(), entry.stock(),
                entry.tradeItem().orElse(null), entry.tradeItemCount(), Set.copyOf(entry.seasons()),
                entry.minYear(), entry.minMineLevel(), entry.mailFlag().orElse(null), entry.dayOfWeek(),
                entry.dayOfMonthParity(), entry.purchaseStack(), entry.availableWhen());
    }

    /**
     * Build the filtered item list that should be visible to a specific player.
     * This applies season/year filtering, per-player stock tracking, and recipe-already-known filtering.
     * Must be used both when OPENING the shop and when HANDLING purchases, so that indices match.
     */
    public static List<ShopItemEntry> getFilteredItemsForPlayer(
            String shopId, ShopDefinition shop,
            net.minecraft.server.level.ServerPlayer player) {
        return getFilteredItemsForPlayer(
                shopId, shop, player, false);
    }

    /**
     * Builds the authoritative runtime inventory. The diagnostic overload can
     * retain rows with zero remaining stock without changing normal shop
     * opening or purchase behavior.
     */
    public static List<ShopItemEntry> getFilteredItemsForPlayer(
            String shopId,
            ShopDefinition shop,
            net.minecraft.server.level.ServerPlayer player,
            boolean includeSoldOut
    ) {
        return buildRuntimeInventory(
                shopId,
                player,
                includeSoldOut,
                getSourceItemsForPlayer(shopId, shop, player));
    }

    /**
     * Returns every declared/provider row that can be identified for this
     * player, plus today's generated runtime rows. Unlike the normal inventory,
     * declared rows are retained when their date, condition, progress or
     * ownership requirements are not met.
     */
    public static List<ShopItemEntry> getCandidateItemsForPlayer(
            String shopId,
            ShopDefinition shop,
            net.minecraft.server.level.ServerPlayer player
    ) {
        List<ShopItemEntry> sourceItems =
                getSourceItemsForPlayer(shopId, shop, player);
        List<ShopItemEntry> runtimeItems =
                buildRuntimeInventory(
                        shopId, player, true, sourceItems);

        LinkedHashMap<String, ShopItemEntry> runtimeById =
                new LinkedHashMap<>();
        for (ShopItemEntry entry : runtimeItems) {
            runtimeById.putIfAbsent(entry.itemId(), entry);
        }

        LinkedHashMap<String, ShopItemEntry> candidates =
                new LinkedHashMap<>();
        for (ShopItemEntry source : sourceItems) {
            // Placeholders are generator instructions, not purchasable rows.
            if (source.itemId().startsWith("random:")) {
                continue;
            }
            ShopItemEntry runtime =
                    runtimeById.remove(source.itemId());
            candidates.putIfAbsent(
                    source.itemId(),
                    runtime == null
                            ? withRemainingStock(
                                    player, shopId, source)
                            : runtime);
        }
        runtimeById.forEach(candidates::putIfAbsent);
        return List.copyOf(candidates.values());
    }

    private static List<ShopItemEntry> getSourceItemsForPlayer(
            String shopId,
            ShopDefinition shop,
            net.minecraft.server.level.ServerPlayer player
    ) {
        List<ShopItemEntry> sourceItems =
                new ArrayList<>(shop.items());
        ResourceLocation modernShopId =
                ResourceLocation.tryParse(shopId);
        if (modernShopId == null) {
            return sourceItems;
        }

        StardewShopInventoryContext context =
                new StardewShopInventoryContext(
                        player, modernShopId);
        for (ResourceLocation providerId
                : shop.inventoryProviders()) {
            var provider =
                    StardewShopInventoryProviders.get(providerId);
            if (provider == null) {
                StardewCraft.LOGGER.error(
                        "[Shop] Missing inventory provider {} for {}",
                        providerId, shopId);
                continue;
            }
            try {
                List<StardewShopEntry> provided =
                        provider.provide(context);
                if (provided != null) {
                    provided.stream()
                            .map(ShopRegistry::fromDataEntry)
                            .forEach(sourceItems::add);
                }
            } catch (RuntimeException exception) {
                StardewCraft.LOGGER.error(
                        "[Shop] Inventory provider {} failed for {}",
                        providerId, shopId, exception);
            }
        }
        return sourceItems;
    }

    private static Map<String, String> winterStarOffers(long saveId, int day) {
        // ShopBuilder shares one CreateDaySaveRandom stream across the three RandomItemId rows.
        var roll = com.stardew.craft.util.StardewDeterministicRandom.createFromDoubles(day, saveId / 2L, 0, 0, 0);
        var groups = List.of(
                List.of("triple_shot_espresso", "powder_melon", "garlic", "fire_quartz"),
                List.of("frozen_tear", "fried_mushroom", "duck_egg", "bread"),
                List.of("cave_carrot", "perch", "clam", "winter_root"));
        Map<String, String> selected = new LinkedHashMap<>();
        for (int i = 0; i < groups.size(); i++) {
            var group = groups.get(i);
            selected.put("random:winter_star_" + (i + 1), "stardewcraft:" + group.get(roll.nextInt(group.size())));
        }
        return selected;
    }

    private static List<ShopItemEntry> buildRuntimeInventory(
            String shopId,
            net.minecraft.server.level.ServerPlayer player,
            boolean includeSoldOut,
            List<ShopItemEntry> sourceItems
    ) {
        com.stardew.craft.time.StardewTimeManager time = com.stardew.craft.time.StardewTimeManager.get();
        java.util.UUID playerId = player.getUUID();
        com.stardew.craft.player.PlayerStardewData data =
            com.stardew.craft.player.PlayerDataManager.getPlayerData(player);

        List<ShopItemEntry> result = new ArrayList<>();
        boolean stocklist = "SeedShop".equals(shopId) && PierreStocklist.returned(player);
        String fairPrize = null;
        if (com.stardew.craft.festival.FairFestivalService.STAR_TOKEN_SHOP_ID.equals(shopId)) {
            var roll = com.stardew.craft.util.StardewDeterministicRandom.createFromDoubles(
                    com.stardew.craft.util.StardewDeterministicRandom.hashString("fair_tokens"),
                    player.server.overworld().getSeed(), time.getAbsoluteDay(), 0, 0);
            fairPrize = FAIR_DAILY_PRIZES.get(roll.nextInt(FAIR_DAILY_PRIZES.size()));
        }
        var winterOffers = "Festival_FeastOfTheWinterStar_Pierre".equals(shopId)
                ? winterStarOffers(player.server.overworld().getSeed(), time.getAbsoluteDay()) : Map.<String,String>of();
        for (ShopItemEntry e : sourceItems) {
            if (!winterOffers.isEmpty() && "wallpaper:MoreWalls:19".equals(e.itemId())
                    && data.isDecorationUnlocked(com.stardew.craft.deco.DecorationType.WALLPAPER, "MoreWalls:19")) {
                continue;
            }
            String offer = winterOffers.get(e.itemId());
            if ("OasisShop".equals(shopId) && "random:oasis_wall_sconce".equals(e.itemId())) {
                offer = SandyService.dailyWallSconce(player.server.overworld().getSeed(), time.getAbsoluteDay());
            }
            if (offer != null) {
                e = new ShopItemEntry(offer, e.displayName(), e.description(), e.price(), e.stock(),
                        e.tradeItemId(), e.tradeItemCount(), e.seasons(), e.minYear(), e.minMineLevel(),
                        e.mailFlag(), e.dayOfWeek(), e.dayOfMonthParity(), e.purchaseStack(), e.availableWhen());
            }
            if ("DesertTrade".equals(shopId) && "stardewcraft:void_ghost_pendant".equals(e.itemId())
                    && (!com.stardew.craft.npc.runtime.NpcMarriage.canInviteRoommate(player)
                    || player.getInventory().countItem(com.stardew.craft.item.ModItems.VOID_GHOST_PENDANT.get()) > 0)) continue;
            if (fairPrize != null && FAIR_DAILY_PRIZES.contains(e.itemId()) && !fairPrize.equals(e.itemId())) {
                continue;
            }
            if (com.stardew.craft.gingerisland.QiGemShop.SHOP_ID.equals(shopId)
                    && !com.stardew.craft.gingerisland.QiGemShop.offers(player, e.itemId())) continue;
            if (!ShopEntryAvailabilityService
                    .evaluate(player, shopId, e, stocklist)
                    .satisfied()) {
                continue;
            }
            if (com.stardew.craft.gingerisland.VolcanoMerchantEntity.isShop(shopId)
                    && (e.itemId().equals("stardewcraft:roots_platter") || e.itemId().equals("stardewcraft:super_meal"))
                    && !com.stardew.craft.gingerisland.VolcanoMerchantEntity.offersFood(player,e.itemId())) continue;
            if ("OasisShop".equals(shopId) && "random:oasis_shirt".equals(e.itemId())) {
                String shirt = SandyService.dailyShirt(player.server.overworld().getSeed(), time.getAbsoluteDay());
                result.add(new ShopItemEntry(shirt, "", "", e.price(), e.stock(), null, 0, Set.of(), 1, 0, null, -1, 0, 1));
                continue;
            }
            if ("Saloon".equals(shopId) && "random:saloon_dish".equals(e.itemId())) {
                SaloonService.addDailyDish(result, player, includeSoldOut);
                continue;
            }
            if ("DesertFestival_EggShop".equals(shopId)
                    && "random:desert_festival_food".equals(e.itemId())) {
                appendDesertFestivalEggShopRandomFood(
                        result, playerId, time, includeSoldOut);
                continue;
            }

            int remaining = ShopStockTracker.getRemaining(
                    player, shopId, e.itemId(), e.stock());
            if (!includeSoldOut && remaining == 0) continue;

            boolean outOfSeason = stocklist && !e.seasons().isEmpty() && !e.seasons().contains(time.getCurrentSeason());
            int price = outOfSeason ? (int) (1.5F * e.price()) : e.price();
            result.add(remaining == e.stock() && price == e.price() ? e : new ShopItemEntry(
                e.itemId(), e.displayName(), e.description(),
                price, remaining, e.tradeItemId(), e.tradeItemCount(),
                e.seasons(), e.minYear(), e.minMineLevel(), e.mailFlag(),
                e.dayOfWeek(), e.dayOfMonthParity(), e.purchaseStack(),
                e.availableWhen()
            ));
        }

        if ("Traveler".equals(shopId)) {
            net.minecraft.server.level.ServerLevel stardewLevel =
                player.server.getLevel(com.stardew.craft.core.ModDimensions.STARDEW_VALLEY);
            if (stardewLevel != null) {
                appendTravelingCartStock(
                        result, player, data, time,
                        TravelingCartManager.get(stardewLevel),
                        includeSoldOut);
            }
        }
        if ("Bookseller".equals(shopId)) {
            appendBooksellerStock(
                    result, player, data, time, includeSoldOut);
        }
        if ("BooksellerTrade".equals(shopId)) {
            appendBooksellerTradeStock(
                    result, player, time, includeSoldOut);
        }
        if ("Festival_FestivalOfIce_TravelingMerchant".equals(shopId)
                && !data.isDecorationUnlocked(com.stardew.craft.deco.DecorationType.WALLPAPER, "MoreWalls:19")) {
            String wpItemId = "wallpaper:MoreWalls:19";
            int wpRemaining = ShopStockTracker.getRemaining(playerId, shopId, wpItemId, 1);
            if (includeSoldOut || wpRemaining > 0) {
                ShopItemEntry wallpaperEntry = new ShopItemEntry(wpItemId, "", "", 500, wpRemaining,
                    null, 0, Set.of(), 1, 0, null, -1, 0, 1);
                result.add(Math.min(2, result.size()), wallpaperEntry);
            }
        }

        if ("CarpenterShop".equals(shopId)) {
            RobinFurnitureStock.addOffers(player, result);
        }

        // SDV parity: Joja 每日 RANDOM 壁纸/地板 — (WP) 0..111 / (FL) 0..39 @ 250g
        // 追加在列表末尾（与 SDV Shops.json Joja 节最后两条 RANDOM_ITEMS 顺序一致）。
        //
        // 设计：daily seed 决定当天的 styleId（固定，不因已解锁而轮换），stock=1 per-player-per-day。
        // ShopStockTracker 记录购买；已购 → stock=0 → UI 灰显 + ShopPurchasePayload 拒绝。
        // 已拥有的款式（/wallpaper unlock all 调出来的）直接不上架（SDV 也不会在已拥有时显示）。
        // SDV: RandomWallpaper / RandomFlooring set IgnoreShopPriceModifiers, so no member markup applies.
        java.util.Set<String> noMarkupItemIds = new java.util.HashSet<>();
        if ("JojaMart".equals(shopId)) {
            // Data/Shops: Joja Cola ignores the non-member price modifier.
            noMarkupItemIds.add("stardewcraft:joja_cola");
            noMarkupItemIds.add("stardewcraft:joja_cola_light");
            noMarkupItemIds.add("stardewcraft:joja_catalogue");
            int dayKey = time.getAbsoluteDay();
            java.util.Random rng = new java.util.Random(dayKey * 2654435761L ^ 0xC0FFEEL);
            int wpId = rng.nextInt(112);
            int flId = rng.nextInt(40);
            // Wallpaper
            if (!data.isDecorationUnlocked(com.stardew.craft.deco.DecorationType.WALLPAPER, String.valueOf(wpId))) {
                String wpItemId = "wallpaper:" + wpId;
                noMarkupItemIds.add(wpItemId);
                int wpRemaining = ShopStockTracker.getRemaining(playerId, shopId, wpItemId, 1);
                result.add(new ShopItemEntry(wpItemId, "", "", 250, wpRemaining,
                    null, 0, Set.of(), 1, 0, null, -1, 0, 1));
            }
            // Flooring
            if (!data.isDecorationUnlocked(com.stardew.craft.deco.DecorationType.FLOORING, String.valueOf(flId))) {
                String flItemId = "flooring:" + flId;
                noMarkupItemIds.add(flItemId);
                int flRemaining = ShopStockTracker.getRemaining(playerId, shopId, flItemId, 1);
                result.add(new ShopItemEntry(flItemId, "", "", 250, flRemaining,
                    null, 0, Set.of(), 1, 0, null, -1, 0, 1));
            }
        }

        // SDV parity: Joja 非会员 1.25x 溢价（PriceModifier "NonMemberMarkup"）
        if ("JojaMart".equals(shopId)
            && !CCStoryFlags.isJojaMember(player)) {
            List<ShopItemEntry> marked = new ArrayList<>(result.size());
            for (ShopItemEntry e : result) {
                int markedPrice = noMarkupItemIds.contains(e.itemId())
                    ? e.price()
                    : (int) (e.price() * 1.25);
                marked.add(new ShopItemEntry(
                    e.itemId(), e.displayName(), e.description(),
                    markedPrice, e.stock(), e.tradeItemId(), e.tradeItemCount(),
                    e.seasons(), e.minYear(), e.minMineLevel(), e.mailFlag(),
                    e.dayOfWeek(), e.dayOfMonthParity(), e.purchaseStack(),
                    e.availableWhen()
                ));
            }
            return marked;
        }
        return result;
    }

    private static ShopItemEntry withRemainingStock(
            net.minecraft.server.level.ServerPlayer player,
            String shopId,
            ShopItemEntry entry
    ) {
        int remaining = ShopStockTracker.getRemaining(
                player, shopId, entry.itemId(), entry.stock());
        if (remaining == entry.stock()) {
            return entry;
        }
        return new ShopItemEntry(
                entry.itemId(),
                entry.displayName(),
                entry.description(),
                entry.price(),
                remaining,
                entry.tradeItemId(),
                entry.tradeItemCount(),
                entry.seasons(),
                entry.minYear(),
                entry.minMineLevel(),
                entry.mailFlag(),
                entry.dayOfWeek(),
                entry.dayOfMonthParity(),
                entry.purchaseStack(),
                entry.availableWhen());
    }

    static boolean meetsNightMarketMuseumCondition(
            net.minecraft.server.level.ServerPlayer player,
            String itemId) {
        var donated = com.stardew.craft.museum.MuseumDonationData.get(player.serverLevel()).getDonatedItems(player.getUUID());
        var counts = com.stardew.craft.museum.MuseumRewardRegistry.countDonations(donated);
        return switch (itemId) {
            case "stardewcraft:crystal_chair" -> counts.minerals() >= 40;
            case "stardewcraft:scarecrow_7" -> counts.artifacts() >= 20;
            case "stardewcraft:scarecrow_8" -> counts.artifacts() + counts.minerals() >= 40;
            default -> true;
        };
    }

    private static void appendDesertFestivalEggShopRandomFood(
            List<ShopItemEntry> result,
            java.util.UUID playerId,
            com.stardew.craft.time.StardewTimeManager time,
            boolean includeSoldOut) {
        List<String> foods = List.of(
            "stardewcraft:spicy_eel",
            "stardewcraft:crab_cakes",
            "stardewcraft:eggplant_parmesan",
            "stardewcraft:pumpkin_soup",
            "stardewcraft:lucky_lunch"
        );
        int index = Math.floorMod((int)(time.getAbsoluteDay() * 1103515245L + 12345L), foods.size());
        String itemId = foods.get(index);
        int remaining = ShopStockTracker.getRemaining(playerId, "DesertFestival_EggShop", itemId, 5);
        if (includeSoldOut || remaining > 0) {
            result.add(new ShopItemEntry(itemId, "", "", 0, remaining,
                "stardewcraft:calico_egg", 10, Set.of(), 1, 0, null, -1, 0, 1));
        }
    }

    private static void appendTravelingCartStock(
            List<ShopItemEntry> result,
            net.minecraft.server.level.ServerPlayer player,
            com.stardew.craft.player.PlayerStardewData data,
            com.stardew.craft.time.StardewTimeManager time,
            TravelingCartManager manager,
            boolean includeSoldOut) {
        int absoluteDay = time.getAbsoluteDay();
        int season = time.getCurrentSeason();
        int year = time.getCurrentYear();
        java.util.UUID playerId = player.getUUID();
        java.util.Set<String> avoidRepeat = new java.util.LinkedHashSet<>();
        long saveId = player.server.overworld().getSeed();
        var shopRandom = StardewDeterministicRandom.createFromDoubles(absoluteDay, saveId / 2L, 0, 0, 0);
        var pool = TravelingCartStockPool.INSTANCE;
        for (var row : pool.objects().draw(shopRandom).stream().limit(10).toList()) {
            String itemId = row.item();
            addTravelingCartEntry(
                result,
                playerId,
                avoidRepeat,
                itemId,
                getTravelingCartObjectPrice(shopRandom, row.price()),
                getTravelingCartRareMultiplierStock(shopRandom),
                true,
                includeSoldOut
            );
        }

        if (year == 1
                && manager.getVisitsUntilY1Guarantee() == 0
                // The visit calendar is shared, but only farms requiring red cabbage get guaranteed seeds.
                && com.stardew.craft.api.v1.internal.communitycenter.StardewCommunityCenterVariantRegistry.all(playerId)
                        .stream().flatMap(bundle -> bundle.ingredients().stream()).anyMatch(slot -> "266".equals(slot.sdvId()))
                && !avoidRepeat.contains("stardewcraft:red_cabbage_seeds")
                && travelingCartItemExists("stardewcraft:red_cabbage_seeds")) {
            addTravelingCartEntry(
                result,
                playerId,
                avoidRepeat,
                "stardewcraft:red_cabbage_seeds",
                getTravelingCartObjectPrice(shopRandom, 50),
                getTravelingCartRareMultiplierStock(shopRandom),
                true,
                includeSoldOut
            );
        }

        for (var row : pool.furniture().draw(shopRandom)) {
            String itemId = row.item();
            if (avoidRepeat.contains(itemId)) {
                continue;
            }
            addTravelingCartEntry(
                result,
                playerId,
                avoidRepeat,
                itemId,
                getTravelingCartFurniturePrice(shopRandom),
                1,
                true,
                includeSoldOut,
                row.purchaseStack()
            );
            break;
        }

        if ((season == SPRING || season == SUMMER) && travelingCartItemExists("stardewcraft:rare_seed")) {
            addTravelingCartEntry(result, playerId, avoidRepeat, "stardewcraft:rare_seed", 1000,
                    getTravelingCartRareMultiplierStock(shopRandom), true,
                    includeSoldOut);
        }

        if ((season == FALL || season == WINTER)
                && travelingCartItemExists(TRAVELING_CART_RARECROW_ID)
                && rollTravelingCartChance(saveId, absoluteDay, "cart_rarecrow", 0.4)) {
            addTravelingCartEntry(result, playerId, avoidRepeat, TRAVELING_CART_RARECROW_ID, 4000, 1, false, includeSoldOut);
        }

        if ((season == FALL || season == WINTER)
                && travelingCartItemExists("stardewcraft:coffee_bean")
                && rollTravelingCartChance(saveId, absoluteDay, "cart_coffee_bean", 0.25)) {
            addTravelingCartEntry(result, playerId, avoidRepeat, "stardewcraft:coffee_bean", 2500, 1, false, includeSoldOut);
        }

        if (travelingCartItemExists("stardewcraft:red_fez")
                && rollTravelingCartChance(saveId, absoluteDay, "cart_fez", 0.1)) {
            addTravelingCartEntry(result, playerId, avoidRepeat, "stardewcraft:red_fez", 8000, 1, false, includeSoldOut);
        }

        boolean isCommunityCenterComplete = CCStoryFlags.farmCompletedCommunityRoute(playerId);
        if (isCommunityCenterComplete
                && travelingCartItemExists("stardewcraft:joja_catalogue")
                && rollTravelingCartChance(saveId, absoluteDay, "cart_jojaCatalogue", 0.1)) {
            addTravelingCartEntry(result, playerId, avoidRepeat, "stardewcraft:joja_catalogue", 30000, 1, false, includeSoldOut);
        }
        // SDV: ANY IS_COMMUNITY_CENTER_COMPLETE / IS_JOJA_MART_COMPLETE
        if ((isCommunityCenterComplete || CCStoryFlags.farmCompletedJojaRoute(playerId))
                && travelingCartItemExists("stardewcraft:junimo_catalogue")
                && rollTravelingCartChance(saveId, absoluteDay, "cart_junimoCatalogue", 0.1)) {
            addTravelingCartEntry(result, playerId, avoidRepeat, "stardewcraft:junimo_catalogue", 70000, 1, false, includeSoldOut);
        }
        if (travelingCartItemExists("stardewcraft:retro_catalogue")
                && rollTravelingCartChance(saveId, absoluteDay, "cart_retroCatalogue", 0.1)) {
            addTravelingCartEntry(result, playerId, avoidRepeat, "stardewcraft:retro_catalogue", 110000, 1, false, includeSoldOut);
        }

        net.minecraft.server.level.ServerLevel overworld = player.server.overworld();
        if (overworld != null) {
            com.stardew.craft.npc.runtime.NpcFriendshipDataManager friendship =
                    com.stardew.craft.npc.runtime.NpcFriendshipDataManager.get(overworld);
            for (TravelingCartPortraitEntry portrait : TRAVELING_CART_PORTRAITS) {
                if (!travelingCartItemExists(portrait.itemId())) {
                    continue;
                }
                int points = friendship.getPointsForNpc(playerId, portrait.npcId());
                if (points / 250 >= 14) {
                    addTravelingCartEntry(result, playerId, avoidRepeat, portrait.itemId(), 30000, 1, false, includeSoldOut);
                }
            }
        }

        if (year >= 25
                && travelingCartItemExists("stardewcraft:tea_set")
                && rollTravelingCartChance(saveId, absoluteDay, "teaset", 0.05)) {
            addTravelingCartEntry(result, playerId, avoidRepeat, "stardewcraft:tea_set", 1_000_000,
                    Integer.MAX_VALUE, false, includeSoldOut);
        }

        if (rollTravelingCartChance(saveId, absoluteDay, "travelerSkillBook", 0.05)) {
            List<String> availableSkillBooks = new ArrayList<>();
            for (String itemId : TRAVELING_CART_SKILL_BOOKS) {
                if (travelingCartItemExists(itemId)) {
                    availableSkillBooks.add(itemId);
                }
            }
            if (!availableSkillBooks.isEmpty()) {
                String skillBookId = availableSkillBooks.get(shopRandom.nextInt(availableSkillBooks.size()));
                addTravelingCartEntry(result, playerId, avoidRepeat, skillBookId, 6000, Integer.MAX_VALUE, false, includeSoldOut);
            }
        }

        if (isTravelingCartMultiplayer(player)
                && travelingCartItemExists("stardewcraft:wedding_ring")
                && !data.isRecipeUnlocked(com.stardew.craft.player.RecipeIdNormalizer.storageId(
                        "stardewcraft:wedding_ring"))) {
            addTravelingCartEntry(result, playerId, avoidRepeat, "recipe:stardewcraft:wedding_ring", 500, 1, false, includeSoldOut);
        }
    }

    static boolean isPersonalTravelingCartItem(String itemId) {
        return "recipe:stardewcraft:wedding_ring".equals(itemId)
                || TRAVELING_CART_PORTRAITS.stream().anyMatch(p -> p.itemId().equals(itemId));
    }

    private static void addTravelingCartEntry(
            List<ShopItemEntry> result,
            java.util.UUID playerId,
            java.util.Set<String> avoidRepeat,
            String itemId,
            int price,
            int stock,
            boolean shouldAvoidRepeat,
            boolean includeSoldOut) {
        addTravelingCartEntry(result, playerId, avoidRepeat, itemId, price, stock, shouldAvoidRepeat, includeSoldOut, null);
    }

    private static void addTravelingCartEntry(
            List<ShopItemEntry> result, java.util.UUID playerId, java.util.Set<String> avoidRepeat,
            String itemId, int price, int stock, boolean shouldAvoidRepeat, boolean includeSoldOut,
            Integer purchaseStack) {
        if (shouldAvoidRepeat && !avoidRepeat.add(itemId)) {
            return;
        }
        int remaining = stock == Integer.MAX_VALUE
                ? Integer.MAX_VALUE
                : ShopStockTracker.getRemaining(playerId, "Traveler", itemId, stock);
        if (!includeSoldOut && remaining == 0) {
            return;
        }
        result.add(new ShopItemEntry(
                itemId,
                "",
                "",
                price,
                remaining,
                null,
                0,
                Set.of(),
                1,
                0,
                null,
                -1,
                0,
                purchaseStack != null ? purchaseStack : itemId.startsWith("recipe:") ? 1 : com.stardew.craft.item.UpholsteredSeatItem
                        .unitsPerPurchase(BuiltInRegistries.ITEM.get(ResourceLocation.parse(itemId)))
        ));
    }

    private static void appendBooksellerStock(
            List<ShopItemEntry> result,
            net.minecraft.server.level.ServerPlayer player,
            com.stardew.craft.player.PlayerStardewData data,
            com.stardew.craft.time.StardewTimeManager time,
            boolean includeSoldOut) {
        int absoluteDay = time.getAbsoluteDay();
        int year = time.getCurrentYear();
        java.util.UUID playerId = player.getUUID();
        java.util.Set<String> chosenSkillBooks = new java.util.LinkedHashSet<>();

        if (rollBooksellerChance(player, absoluteDay, "purple", 0.25D)) {
            addBooksellerEntry(result, playerId, "stardewcraft:purple_book", 15000, 1, includeSoldOut);
        }

        addRandomBooksellerSkillBook(result, player, playerId, absoluteDay, chosenSkillBooks,
                "skill_slot_1", 0.60D, 10000, includeSoldOut);
        addRandomBooksellerSkillBook(result, player, playerId, absoluteDay, chosenSkillBooks,
                "skill_slot_2", 0.80D, 8000, includeSoldOut);
        addRandomBooksellerSkillBook(result, player, playerId, absoluteDay, chosenSkillBooks,
                "skill_slot_3", 1.00D, 5000, includeSoldOut);

        if (year >= 3) {
            String itemId = pickBooksellerItem(player, absoluteDay, "random_power", BOOKSELLER_RANDOM_POWER_BOOKS);
            if (itemId != null) {
                addBooksellerEntry(result, playerId, itemId, 20000, 1, includeSoldOut);
            }
        }

        addBooksellerEntry(result, playerId, "stardewcraft:book_speed", 15000, 1, includeSoldOut);
        if (data.getStat("Book_Speed") > 0) {
            addBooksellerEntry(result, playerId, "stardewcraft:book_speed2", 35000, 1, includeSoldOut);
        }
        addBooksellerEntry(result, playerId, "stardewcraft:book_horse", 25000, 1, includeSoldOut);
        addBooksellerEntry(result, playerId, "stardewcraft:book_grass", 25000, 1, includeSoldOut);
        addBooksellerEntry(result, playerId, "stardewcraft:book_price_catalogue", 3000, Integer.MAX_VALUE, includeSoldOut);

        // TODO: Replace this Year 3 fallback with GoldenWalnutsFound >= 100 once Ginger Island state exists.
        if (time.getCurrentYear() >= 3) {
            addBooksellerEntry(result, playerId, "stardewcraft:book_queen_of_sauce", 50000, Integer.MAX_VALUE, includeSoldOut);
        }

        if (rollBooksellerChance(player, absoluteDay, "extra_foraging", 0.33D)) {
            addBooksellerEntry(result, playerId, "stardewcraft:skill_book_2", 8000, 1, includeSoldOut);
        }
    }

    private static void appendBooksellerTradeStock(
            List<ShopItemEntry> result,
            net.minecraft.server.level.ServerPlayer player,
            com.stardew.craft.time.StardewTimeManager time,
            boolean includeSoldOut) {
        int absoluteDay = time.getAbsoluteDay();
        java.util.UUID playerId = player.getUUID();

        addBooksellerTradeEntry(result, playerId,
            pickBooksellerItem(player, absoluteDay, "roe_jelly", BOOKSELLER_TRADE_JELLIES), 3,
            "stardewcraft:book_roe", 1);
        addBooksellerTradeEntry(result, playerId,
            "stardewcraft:wood_hard", 20,
            "stardewcraft:book_woodcutting", 1);
        addBooksellerTradeEntry(result, playerId,
            "stardewcraft:stuffing", 3,
            "stardewcraft:book_defense", 1);
        addBooksellerTradeEntry(result, playerId,
            pickBooksellerItem(player, absoluteDay, "void_slime_machine", BOOKSELLER_TRADE_SLIME_MACHINES), 1,
            "stardewcraft:book_void", 2);
        addBooksellerTradeEntry(result, playerId,
            "stardewcraft:mystery_box", 7,
            "stardewcraft:book_mystery", 1);
        addBooksellerTradeEntry(result, playerId,
            pickBooksellerItem(player, absoluteDay, "artifact_trade", BOOKSELLER_TRADE_ARTIFACT_ITEMS), 3,
            "stardewcraft:book_artifact", 1);
        addBooksellerTradeEntry(result, playerId,
            "stardewcraft:fairy_dust", 8,
            "stardewcraft:purple_book", 1);
        addBooksellerTradeEntry(result, playerId,
            "stardewcraft:hot_pepper", 2,
            "stardewcraft:skill_book_0", 1);
        addBooksellerTradeEntry(result, playerId,
            "stardewcraft:deluxe_bait", 30,
            "stardewcraft:skill_book_1", 1);
        addBooksellerTradeEntry(result, playerId,
            "stardewcraft:wood_normal", 100,
            "stardewcraft:skill_book_2", 1);
        addBooksellerTradeEntry(result, playerId,
            "stardewcraft:coal", 20,
            "stardewcraft:skill_book_3", 1);
        addBooksellerTradeEntry(result, playerId,
            "stardewcraft:monster_musk", 1,
            "stardewcraft:skill_book_4", 1);
    }

    private static void addRandomBooksellerSkillBook(
            List<ShopItemEntry> result,
            net.minecraft.server.level.ServerPlayer player,
            java.util.UUID playerId,
            int absoluteDay,
            java.util.Set<String> chosenSkillBooks,
            String salt,
            double chance,
            int price,
            boolean includeSoldOut) {
        if (!rollBooksellerChance(player, absoluteDay, salt + "_chance", chance)) {
            return;
        }
        List<String> candidates = new ArrayList<>();
        for (String itemId : BOOKSELLER_SKILL_BOOKS) {
            if (!chosenSkillBooks.contains(itemId) && shopItemExists(itemId)) {
                candidates.add(itemId);
            }
        }
        if (candidates.isEmpty()) {
            return;
        }
        java.util.Collections.shuffle(candidates, createBooksellerRandom(player, absoluteDay, salt));
        String itemId = candidates.get(0);
        chosenSkillBooks.add(itemId);
        addBooksellerEntry(
                result, playerId, itemId, price, 1,
                includeSoldOut);
    }

    private static void addBooksellerEntry(
            List<ShopItemEntry> result,
            java.util.UUID playerId,
            String itemId,
            int price,
            int stock,
            boolean includeSoldOut) {
        if (!shopItemExists(itemId)) {
            return;
        }
        int remaining = stock == Integer.MAX_VALUE
                ? Integer.MAX_VALUE
                : ShopStockTracker.getRemaining(playerId, "Bookseller", itemId, stock);
        if (!includeSoldOut && remaining == 0) {
            return;
        }
        result.add(new ShopItemEntry(
                itemId,
                "",
                "",
                price,
                remaining,
                null,
                0,
                Set.of(),
                1,
                0,
                null,
                -1,
                0,
                1
        ));
    }

    private static void addBooksellerTradeEntry(
            List<ShopItemEntry> result,
            java.util.UUID playerId,
            String rewardItemId,
            int rewardCount,
            String requiredBookItemId,
            int requiredBookCount) {
        if (rewardItemId == null || requiredBookItemId == null || !shopItemExists(rewardItemId) || !shopItemExists(requiredBookItemId)) {
            return;
        }
        int stock = Integer.MAX_VALUE;
        int remaining = ShopStockTracker.getRemaining(playerId, "BooksellerTrade", rewardItemId, stock);
        if (remaining == 0) {
            return;
        }
        result.add(new ShopItemEntry(
                rewardItemId,
                "",
                "",
                0,
                remaining,
                requiredBookItemId,
                requiredBookCount,
                Set.of(),
                1,
                0,
                null,
                -1,
                0,
                rewardCount
        ));
    }

    private static String pickBooksellerItem(
            net.minecraft.server.level.ServerPlayer player,
            int absoluteDay,
            String salt,
            List<String> candidates) {
        List<String> available = new ArrayList<>();
        for (String itemId : candidates) {
            if (shopItemExists(itemId)) {
                available.add(itemId);
            }
        }
        if (available.isEmpty()) {
            return null;
        }
        java.util.Collections.shuffle(available, createBooksellerRandom(player, absoluteDay, salt));
        return available.get(0);
    }

    private static java.util.Random createBooksellerRandom(
            net.minecraft.server.level.ServerPlayer player,
            int absoluteDay,
            String salt) {
        long worldSeed = player.server.overworld() != null ? player.server.overworld().getSeed() : 0L;
        long seed = (worldSeed >>> 2) ^ (absoluteDay * 7046029254386353131L) ^ salt.hashCode();
        return new java.util.Random(seed);
    }

    private static boolean rollBooksellerChance(
            net.minecraft.server.level.ServerPlayer player,
            int absoluteDay,
            String salt,
            double chance) {
        return createBooksellerRandom(player, absoluteDay, salt).nextDouble() < chance;
    }

    private static boolean shopItemExists(String itemId) {
        try {
            net.minecraft.resources.ResourceLocation id = net.minecraft.resources.ResourceLocation.parse(itemId);
            net.minecraft.world.item.Item item = net.minecraft.core.registries.BuiltInRegistries.ITEM.get(id);
            return item != null && item != net.minecraft.world.item.Items.AIR;
        } catch (Exception ignored) {
            return false;
        }
    }

    private static boolean rollTravelingCartChance(long saveId, int day, String salt, double chance) {
        return StardewDeterministicRandom.createFromDoubles(
                StardewDeterministicRandom.hashString(salt), saveId, day, 0, 0).nextDouble() < chance;
    }

    private static int getTravelingCartRareMultiplierStock(StardewDeterministicRandom shopRandom) {
        return shopRandom.nextDouble() < 0.1 ? 5 : 1;
    }

    private static int getTravelingCartObjectPrice(StardewDeterministicRandom shopRandom, int basePrice) {
        int flatPrice = (shopRandom.nextInt(10) + 1) * 100;
        int multiplier = 3 + shopRandom.nextInt(3);
        return Math.max(flatPrice, basePrice * multiplier);
    }

    private static int getTravelingCartFurniturePrice(StardewDeterministicRandom shopRandom) {
        return 250 * (shopRandom.nextInt(10) + 1);
    }

    private static boolean travelingCartItemExists(String itemId) {
        net.minecraft.resources.ResourceLocation id = net.minecraft.resources.ResourceLocation.tryParse(itemId);
        return id != null && net.minecraft.core.registries.BuiltInRegistries.ITEM.containsKey(id);
    }

    private static boolean isTravelingCartMultiplayer(net.minecraft.server.level.ServerPlayer player) {
        return player.server.isDedicatedServer() || player.server.isPublished();
    }

    /**
     * Returns the sell price for an item at a given shop, or 0 if this shop
     * won't buy it.
     *
     * Logic (mirrors SDV ShopMenu.highlightItemToSell + sellToStorePrice):
     *   1. The item must expose Stardew metadata with a sell price greater than 0.
     *   2. The item's typeKey must be in shop.acceptedSellTypes.
     *   3. Sell price = StardewItemDataApi.getSellPrice(stack) * sellPercentage (SDV default 1.0).
     *      → we use 1.0, same as SDV default.
     */
    public static int getSellPrice(ItemStack stack,
                                   ShopDefinition shop) {
        if (stack.isEmpty()) return 0;
        int basePrice = StardewItemDataApi.getSellPrice(stack);
        if (basePrice <= 0) return 0;
        String typeKey = StardewItemDataApi.getTypeKey(stack);
        if (!shop.acceptedSellTypes().contains(typeKey) && !matchesShopSpecificSellRule(stack, shop.shopId())) return 0;
        return basePrice; // SDV: sellPercentage default 1.0f
    }

    private static boolean matchesShopSpecificSellRule(ItemStack stack, String shopId) {
        if (!"Blacksmith".equals(shopId)) {
            return false;
        }
        return stack.is(ModTags.Items.ORES)
                || stack.is(ModTags.Items.BARS)
                || "stardewcraft:coal".equals(BuiltInRegistries.ITEM.getKey(stack.getItem()).toString());
    }
}
