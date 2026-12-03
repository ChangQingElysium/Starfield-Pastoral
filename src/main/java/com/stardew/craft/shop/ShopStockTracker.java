package com.stardew.craft.shop;

import com.stardew.craft.StardewCraft;
import com.stardew.craft.gingerisland.VolcanoMerchantEntity;
import com.stardew.craft.farm.FarmInstanceRegistry;
import com.stardew.craft.api.v1.shop.StardewShopStockRule;
import com.stardew.craft.time.StardewTimeManager;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraftforge.server.ServerLifecycleHooks;

import javax.annotation.Nonnull;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

/**
 * Persistent limited-shop-stock ledger.
 *
 * <p>Datapacks can assign limited rows to individual players, farms or the world
 * and select a day, week, season, year or never-reset period without changing the shop schema.
 */
@SuppressWarnings("null")
public final class ShopStockTracker extends SavedData {
    private static final String DATA_NAME =
            StardewCraft.MODID + "_shop_stock";
    private static final String ENTRIES = "Entries";
    private final Map<PurchaseKey, Integer> purchased =
            new HashMap<>();

    public ShopStockTracker() {
    }

    public static ShopStockTracker get(
            ServerPlayer player
    ) {
        return player.server.overworld().getDataStorage()
                .computeIfAbsent(
                        com.stardew.craft.port.PortSavedData.loader(new com.stardew.craft.port.PortSavedData.Factory<>(
                                ShopStockTracker::new,
                                ShopStockTracker::load)), com.stardew.craft.port.PortSavedData.constructor(new com.stardew.craft.port.PortSavedData.Factory<>(
                                ShopStockTracker::new,
                                ShopStockTracker::load)),
                        DATA_NAME);
    }

    public static int getRemaining(
            ServerPlayer player,
            String shopId,
            String itemId,
            int originalStock
    ) {
        if (originalStock == Integer.MAX_VALUE) {
            return Integer.MAX_VALUE;
        }
        ShopStockTracker data = get(player);
        data.pruneExpired();
        PurchaseKey key = data.currentKey(player, shopId, itemId);
        int bought = data.purchased.getOrDefault(key, 0);
        return Math.max(0, originalStock - bought);
    }

    /**
     * Compatibility overload for existing internal dynamic stock builders.
     * Shop queries only run for online players, so the UUID is resolved back to its player.
     */
    public static int getRemaining(
            UUID playerId,
            String shopId,
            String itemId,
            int originalStock
    ) {
        ServerPlayer player = onlinePlayer(playerId);
        return player == null
                ? originalStock
                : getRemaining(
                        player, shopId, itemId, originalStock);
    }

    public static void recordPurchase(
            ServerPlayer player,
            String shopId,
            String itemId,
            int amount
    ) {
        if (amount <= 0) {
            return;
        }
        ShopStockTracker data = get(player);
        data.pruneExpired();
        PurchaseKey key = data.currentKey(player, shopId, itemId);
        data.purchased.merge(
                key, amount,
                ShopStockTracker::sumCounts);
        data.setDirty();
    }

    /** Compatibility overload for existing purchase call sites. */
    public static void recordPurchase(
            UUID playerId,
            String shopId,
            String itemId,
            int amount
    ) {
        ServerPlayer player = onlinePlayer(playerId);
        if (player != null) {
            recordPurchase(
                    player, shopId, itemId, amount);
        }
    }

    /** Removes completed periods while preserving week/season/year/never ledgers. */
    public static void resetForNewDay() {
        var server =
                ServerLifecycleHooks.getCurrentServer();
        if (server == null) {
            return;
        }
        ShopStockTracker data = server.overworld()
                .getDataStorage().computeIfAbsent(
                        com.stardew.craft.port.PortSavedData.loader(new com.stardew.craft.port.PortSavedData.Factory<>(
                                ShopStockTracker::new,
                                ShopStockTracker::load)), com.stardew.craft.port.PortSavedData.constructor(new com.stardew.craft.port.PortSavedData.Factory<>(
                                ShopStockTracker::new,
                                ShopStockTracker::load)),
                        DATA_NAME);
        data.pruneExpired();
    }

    private void pruneExpired() {
        StardewTimeManager time = StardewTimeManager.get();
        boolean changed = false;
        Iterator<PurchaseKey> iterator =
                purchased.keySet().iterator();
        while (iterator.hasNext()) {
            PurchaseKey key = iterator.next();
            if (key.reset() != StardewShopStockRule.Reset.NEVER
                    && key.period() != period(
                            key.reset(), time)) {
                iterator.remove();
                changed = true;
            }
        }
        if (changed) {
            setDirty();
        }
    }

    private PurchaseKey currentKey(
            ServerPlayer player,
            String shopId,
            String itemId
    ) {
        if (VolcanoMerchantEntity.isShop(shopId)) shopId = VolcanoMerchantEntity.SHOP;
        shopId = ShopRegistry.canonicalFestivalId(shopId);
        var policy = ShopStockPolicyService.resolve(player, shopId, itemId);
        int period = period(policy.reset(), StardewTimeManager.get());
        var personal = new PurchaseKey("player:" + player.getUUID(), shopId, itemId, policy.reset(), period);
        if (policy.scope() == StardewShopStockRule.Scope.PLAYER) return personal;
        if (policy.scope() == StardewShopStockRule.Scope.WORLD) {
            return new PurchaseKey("world", shopId, itemId, policy.reset(), period);
        }
        var farms = FarmInstanceRegistry.get(player.server);
        var farm = farms.getFarmForPlayer(player.getUUID());
        if (farm == null) return personal;
        var team = new PurchaseKey("farm:" + farm.getInstanceId(), shopId, itemId, policy.reset(), period);
        // Old saves only stored buyers. Adopt their remaining-period purchases once, including offline members.
        absorbPersonalPurchases(team, farm.getOwnerUUID(), farms, farm);
        for (UUID member : farm.getMembers()) absorbPersonalPurchases(team, member, farms, farm);
        return team;
    }

    private void absorbPersonalPurchases(PurchaseKey team, UUID buyer, FarmInstanceRegistry farms,
                                         com.stardew.craft.farm.FarmInstance farm) {
        var old = new PurchaseKey("player:" + buyer, team.shopId(), team.itemId(), team.reset(), team.period());
        if (!purchased.containsKey(old) || farms.getFarmForPlayer(buyer) != farm) return;
        purchased.merge(team, purchased.remove(old), ShopStockTracker::sumCounts);
        setDirty();
    }

    private static int sumCounts(int left, int right) {
        return (int)Math.min(Integer.MAX_VALUE, (long)left + right);
    }

    private static int period(
            StardewShopStockRule.Reset reset,
            StardewTimeManager time
    ) {
        int absoluteDay = time.getAbsoluteDay();
        return switch (reset) {
            case DAY -> absoluteDay;
            case WEEK -> Math.floorDiv(
                    absoluteDay - 1, 7);
            case SEASON -> (time.getCurrentYear() - 1)
                    * 4 + time.getCurrentSeason();
            case YEAR -> time.getCurrentYear();
            case NEVER -> 0;
        };
    }

    private static ServerPlayer onlinePlayer(UUID playerId) {
        var server =
                ServerLifecycleHooks.getCurrentServer();
        return server == null
                ? null
                : server.getPlayerList().getPlayer(playerId);
    }

    public static ShopStockTracker load(
            CompoundTag tag,
            HolderLookup.Provider provider
    ) {
        ShopStockTracker data =
                new ShopStockTracker();
        ListTag entries = tag.getList(
                ENTRIES, Tag.TAG_COMPOUND);
        for (int index = 0;
             index < entries.size(); index++) {
            CompoundTag entry =
                    entries.getCompound(index);
            try {
                StardewShopStockRule.Reset reset =
                        StardewShopStockRule.Reset.valueOf(
                                entry.getString("Reset")
                                        .toUpperCase(Locale.ROOT));
                int count = entry.getInt("Count");
                if (count <= 0) {
                    continue;
                }
                PurchaseKey key = new PurchaseKey(
                        entry.getString("Owner"),
                        VolcanoMerchantEntity.isShop(entry.getString("Shop"))
                                ? VolcanoMerchantEntity.SHOP : ShopRegistry.canonicalFestivalId(entry.getString("Shop")),
                        entry.getString("Item"),
                        reset,
                        entry.getInt("Period"));
                if (!key.owner().isBlank()
                        && !key.shopId().isBlank()
                        && !key.itemId().isBlank()) {
                    data.purchased.merge(key, count, ShopStockTracker::sumCounts);
                }
            } catch (IllegalArgumentException exception) {
                StardewCraft.LOGGER.warn(
                        "Skipped invalid persisted shop stock row",
                        exception);
            }
        }
        data.pruneExpired();
        return data;
    }

    @Override
    public @Nonnull CompoundTag save(@Nonnull CompoundTag tag) { net.minecraft.core.HolderLookup.Provider provider = com.stardew.craft.port.PortRegistries.lookup();
        ListTag entries = new ListTag();
        for (var row : purchased.entrySet()) {
            CompoundTag entry = new CompoundTag();
            entry.putString("Owner", row.getKey().owner());
            entry.putString("Shop", row.getKey().shopId());
            entry.putString("Item", row.getKey().itemId());
            entry.putString(
                    "Reset",
                    row.getKey().reset().name());
            entry.putInt(
                    "Period", row.getKey().period());
            entry.putInt("Count", row.getValue());
            entries.add(entry);
        }
        tag.put(ENTRIES, entries);
        return tag;
    }

    private record PurchaseKey(
            String owner,
            String shopId,
            String itemId,
            StardewShopStockRule.Reset reset,
            int period
    ) {
    }
}
