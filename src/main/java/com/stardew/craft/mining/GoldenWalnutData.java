package com.stardew.craft.mining;

import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.saveddata.SavedData;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.function.BooleanSupplier;
import javax.annotation.Nonnull;

/** The source team owns a lifetime drop quota; discovery and currency increase only on pickup. */
public final class GoldenWalnutData extends SavedData {
    // ParrotUpgradePerch.ActivateGoldenParrot sets these 67 keys. Birdie's quest and the
    // golden coconut have separate state; paying never finishes a donation or awards a recipe.
    private static final java.util.Set<String> BOUGHT_KEYS = java.util.Set.of(
            "Bush_IslandNorth_13_33", "Bush_IslandNorth_5_30", "Buried_IslandNorth_19_39",
            "Bush_IslandNorth_4_42", "Bush_IslandNorth_45_38", "Bush_IslandNorth_47_40",
            "IslandLeftPlantRestored", "IslandRightPlantRestored", "IslandBatRestored",
            "IslandFrogRestored", "IslandCenterSkeletonRestored", "IslandSnakeRestored",
            "Buried_IslandNorth_19_13", "Buried_IslandNorth_57_79", "Buried_IslandNorth_54_21",
            "Buried_IslandNorth_42_77", "Buried_IslandNorth_62_54", "Buried_IslandNorth_26_81",
            "Bush_IslandNorth_20_26", "Bush_IslandNorth_9_84", "Bush_IslandNorth_56_27",
            "Bush_IslandSouth_31_5", "TreeNut", "IslandWestCavePuzzle",
            "SandDuggy", "TigerSlimeNut", "Buried_IslandWest_21_81",
            "Buried_IslandWest_62_76", "Buried_IslandWest_39_24", "Buried_IslandWest_88_14",
            "Buried_IslandWest_43_74", "Buried_IslandWest_30_75", "MusselStone",
            "IslandFarming", "Bush_IslandWest_104_3", "Bush_IslandWest_31_24",
            "Bush_IslandWest_38_56", "Bush_IslandWest_75_29", "Bush_IslandWest_64_30",
            "Bush_IslandWest_54_18", "Bush_IslandWest_25_30", "Bush_IslandWest_15_3",
            "IslandFishing", "VolcanoNormalChest", "VolcanoRareChest",
            "VolcanoBarrel", "VolcanoMining", "VolcanoMonsterDrop",
            "Island_N_BuriedTreasureNut", "Island_W_BuriedTreasureNut", "Island_W_BuriedTreasureNut2",
            "Mermaid", "TreeNutShot", "Buried_IslandSouthEastCave_36_26",
            "Buried_IslandSouthEast_25_17", "StardropPool", "Bush_Caldera_28_36",
            "Bush_Caldera_9_34", "Bush_CaptainRoom_2_4", "BananaShrine",
            "Bush_IslandEast_17_37", "Darts", "IslandGourmand1",
            "IslandGourmand2", "IslandGourmand3", "IslandShrinePuzzle",
            "Bush_IslandShrine_23_34");
    private static final int EXHAUSTED = 9999;
    private int orderDay = -1;
    private int goldPaid;
    private int delivered;
    private boolean goldenParrotActivated;
    private CompoundTag sourcesBeforeDelivery;

    public int goldenParrotPrice() { return Math.max(0,130-found)*10000; }
    public boolean goldenParrotOrdered() { return orderDay>=0 && !goldenParrotActivated; }
    public boolean goldenParrotActivated() { return goldenParrotActivated; }

    public boolean orderGoldenParrot(int day, java.util.function.IntPredicate debit) {
        int price=goldenParrotPrice();
        if (day<0 || price==0 || orderDay>=0 || goldenParrotActivated || !debit.test(price)) return false;
        orderDay=day;
        goldPaid=price;
        setDirty();
        return true;
    }

    public boolean deliverGoldenParrot(int morning) {
        if (!goldenParrotOrdered() || morning<=orderDay) return false;
        sourcesBeforeDelivery=new CompoundTag();
        writeSources(sourcesBeforeDelivery);
        sourcesBeforeDelivery.putBoolean("GoldenCoconutCracked",goldenCoconutCracked);
        sourcesBeforeDelivery.putInt("Found",found);
        sourcesBeforeDelivery.putInt("Balance",balance);
        delivered=Math.max(0,130-found);
        balance+=delivered;
        found=130;
        goldenParrotActivated=true;
        goldenCoconutCracked=true;
        collectedNuts.addAll(BOUGHT_KEYS);
        for (String key:BOUGHT_KEYS) limitedDrops.put(key,EXHAUSTED);
        pendingCrystalNuts=0;
        pendingShrineNuts=0;
        pendingDarts.clear();
        treeHitTick=-1;
        bananaOfferingStart=-1;
        setDirty();
        return true;
    }

    private boolean goldenCoconutCracked;
    public boolean goldenCoconutCracked() { return goldenCoconutCracked; }

    // Older worlds tracked one coconut entitlement for every farm on the server.
    private final java.util.Set<UUID> legacyCoconutFarms = new java.util.HashSet<>();
    private boolean migrateCoconutFarms;

    /** Snapshot the farms from the old save before players can create a new one. */
    public static void migrateLegacyCoconutFarms(MinecraftServer server) {
        var world = get(server);
        if (!world.migrateCoconutFarms) return;
        for (var existing : com.stardew.craft.farm.FarmInstanceRegistry.get(server).getAllFarms()) {
            world.legacyCoconutFarms.add(existing.getInstanceId());
        }
        world.migrateCoconutFarms = false;
        world.setDirty();
    }

    public static boolean firstCoconutOpened(MinecraftServer server, java.util.Optional<UUID> farm) {
        var world = get(server);
        return farm.map(id -> world.legacyCoconutFarms.contains(id) || get(server, id).goldenCoconutCracked)
                .orElse(world.goldenCoconutCracked);
    }
    public void finishFirstCoconut() {
        goldenCoconutCracked = true;
        setDirty();
    }
    private int hintDay = -1;
    private String hintName = "";
    public String parrotHint(int day) { return day == hintDay ? hintName : ""; }
    public void rememberParrotHint(int day, String name) {
        hintDay = day;
        hintName = name;
        setDirty();
    }
    private int found;
    private int balance;
    private long exchangedForQiGems;

    public void recordQiGemExchange(int walnuts) {
        if (walnuts <= 0) throw new IllegalArgumentException("Expected a positive walnut exchange");
        exchangedForQiGems += walnuts;
        setDirty();
    }
    private long treeHitTick = -1;
    public long treeHitTick() { return treeHitTick; }
    public boolean strikeHutTree(long tick) {
        if (tick < 0 || !markCollectedNut("TreeNut")) return false;
        treeHitTick = tick;
        setDirty();
        return true;
    }
    public boolean releaseTreeNut(BooleanSupplier spawn) {
        if (treeHitTick < 0 || !spawn.getAsBoolean()) return false;
        treeHitTick = -1;
        setDirty();
        return true;
    }
    private long firstParrotStart = -1;
    private boolean firstParrotFed;
    private int firstParrotPaid;

    public boolean beginFirstParrot(long tick) {
        if (tick < 0 || firstParrotFed || firstParrotStart >= 0 || !spend(1)) return false;
        firstParrotPaid = 1;
        firstParrotStart = tick;
        setDirty();
        return true;
    }

    public long firstParrotStart() { return firstParrotStart; }
    public boolean firstParrotFed() { return firstParrotFed; }

    public boolean finishFirstParrot(long tick) {
        if (firstParrotFed || firstParrotStart < 0 || tick - firstParrotStart < 60) return false;
        firstParrotFed = true;
        firstParrotStart = -1;
        setDirty();
        return true;
    }
    private long bananaOfferingStart = -1;
    private String bananaAltarDimension = "";
    private long bananaAltarPosition;
    // IslandWestCave1.timesFailed is XmlIgnore: survives re-entering a live map, not a server restart.
    private int crystalCaveFailures;
    private int pendingCrystalNuts;
    private int pendingShrineNuts;

    public boolean finishGemShrine() {
        if (!markCollectedNut("IslandShrinePuzzle")) return false;
        pendingShrineNuts = 5;
        return true;
    }

    public void flushShrineWalnuts(java.util.function.BooleanSupplier spawn) {
        while (pendingShrineNuts > 0 && spawn.getAsBoolean()) {
            pendingShrineNuts--;
            setDirty();
        }
    }
    private final java.util.Set<String> collectedNuts = new java.util.LinkedHashSet<>();
    private final java.util.Map<String, Integer> limitedDrops = new java.util.LinkedHashMap<>();
    public record DartsPrize(UUID ticket, boolean perfect) {}
    private final Map<UUID, DartsPrize> pendingDarts = new HashMap<>();

    /** A promised prize sets the next game's difficulty, but only spawned nuts count as drops. */
    public int dartsStage() { return Math.min(3,limitedDrops("Darts")) + pendingDarts.size(); }
    public DartsPrize pendingDartsPrize(UUID player) { return pendingDarts.get(player); }

    public boolean promiseDartsPrize(UUID player, int stage, DartsPrize prize) {
        if (stage >= 3 || stage != dartsStage() || pendingDarts.putIfAbsent(player, prize) != null) return false;
        setDirty();
        return true;
    }

    public void deliverDartsPrize(UUID player, UUID ticket, BooleanSupplier spawn) {
        var prize = pendingDarts.get(player);
        if (prize == null || !prize.ticket.equals(ticket) || !spawn.getAsBoolean()) return;
        pendingDarts.remove(player);
        reserveLimitedDrop("Darts", 3);
    }

    public static GoldenWalnutData get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(
                com.stardew.craft.port.PortSavedData.loader(new com.stardew.craft.port.PortSavedData.Factory<>(GoldenWalnutData::new, GoldenWalnutData::load)), com.stardew.craft.port.PortSavedData.constructor(new com.stardew.craft.port.PortSavedData.Factory<>(GoldenWalnutData::new, GoldenWalnutData::load)), "stardewcraft_golden_walnuts");
    }

    /** The stable farm identity survives ownership changes and prevents recycled slots inheriting progress. */
    public static GoldenWalnutData get(MinecraftServer server, java.util.UUID farmId) {
        return server.overworld().getDataStorage().computeIfAbsent(
                com.stardew.craft.port.PortSavedData.loader(new com.stardew.craft.port.PortSavedData.Factory<>(GoldenWalnutData::new, GoldenWalnutData::load)), com.stardew.craft.port.PortSavedData.constructor(new com.stardew.craft.port.PortSavedData.Factory<>(GoldenWalnutData::new, GoldenWalnutData::load)),
                "stardewcraft_golden_walnuts_" + farmId);
    }

    public static GoldenWalnutData at(ServerLevel level, BlockPos pos) {
        return com.stardew.craft.gingerisland.IslandWeather.host(level, pos)
                .map(id -> get(level.getServer(), id)).orElseGet(() -> get(level.getServer()));
    }

    /** Source MarkCollectedNut marks debris issuance; discovery remains a separate pickup operation. */
    public boolean markCollectedNut(String key) {
        if (key == null || key.isBlank()) throw new IllegalArgumentException("Empty walnut collectible key");
        if (!collectedNuts.add(key)) return false;
        setDirty();
        return true;
    }

    public boolean isCollected(String key) { return collectedNuts.contains(key); }
    public boolean finishCrystalCave() {
        if (!markCollectedNut("IslandWestCavePuzzle")) return false;
        pendingCrystalNuts = 3;
        return true;
    }

    public void deliverCrystalNuts(java.util.function.IntPredicate spawnAtIndex) {
        while (pendingCrystalNuts > 0 && spawnAtIndex.test(3 - pendingCrystalNuts)) {
            pendingCrystalNuts--;
            setDirty();
        }
    }

    public int crystalCaveFailures() { return crystalCaveFailures; }
    public void recordCrystalCaveFailure() { crystalCaveFailures=Math.min(8,crystalCaveFailures+1); }
    public int limitedDrops(String key) { return limitedDrops.getOrDefault(key, 0); }
    public long bananaOfferingStart() { return bananaOfferingStart; }
    public boolean beginBananaOffering(long time, ServerLevel level, BlockPos altar) {
        if (time < 0 || isCollected("BananaShrine") || bananaOfferingStart >= 0) return false;
        bananaOfferingStart = time;
        bananaAltarDimension = level.dimension().location().toString();
        bananaAltarPosition = altar.asLong();
        setDirty();
        return true;
    }
    public boolean isBananaAltar(ServerLevel level, BlockPos altar) {
        return bananaAltarPosition == altar.asLong() && bananaAltarDimension.equals(level.dimension().location().toString());
    }
    public boolean reserveLimitedDrop(String key, int maximum) {
        if (key == null || key.isBlank() || maximum < 1) throw new IllegalArgumentException("Invalid walnut quota");
        int count = limitedDrops(key);
        if (count >= maximum) return false;
        limitedDrops.put(key, count + 1);
        setDirty();
        return true;
    }

    public boolean spend(int count) {
        if (count <= 0 || balance < count) return false;
        balance -= count;
        setDirty();
        return true;
    }

    public boolean refundSpending(int count) {
        if (count <= 0 || count > found - balance) return false;
        balance += count;
        setDirty();
        return true;
    }

    public boolean reserveMusselDrop() {
        return reserveLimitedDrop("MusselStone", 5);
    }

    public boolean reserveVolcanoDrop() {
        return reserveLimitedDrop("VolcanoMining", 5);
    }

    public int remainingVolcanoMiningNuts() { return 5 - volcanoDrops(); }
    public int volcanoDrops() { return Math.min(5,limitedDrops("VolcanoMining")); }
    public int musselDrops() { return Math.min(5,limitedDrops("MusselStone")); }
    public int found() { return found; }
    public int balance() { return balance; }

    public void discover(int count) {
        // Farmer.foundWalnut checks the current total before adding the collected stack.
        if (count <= 0 || found >= 130) return;
        found += count;
        balance += count;
        setDirty();
    }

    @Override @Nonnull
    public CompoundTag save(@Nonnull CompoundTag tag) { net.minecraft.core.HolderLookup.Provider provider = com.stardew.craft.port.PortRegistries.lookup();
        if (orderDay>=0) {
            tag.putInt("GoldenParrotOrderDay",orderDay);
            tag.putInt("GoldenParrotGoldPaid",goldPaid);
            tag.putInt("GoldenParrotDelivered",delivered);
            tag.putBoolean("ActivatedGoldenParrot",goldenParrotActivated);
        }
        tag.putBoolean("GoldenCoconutCracked", goldenCoconutCracked);
        if (!migrateCoconutFarms) {
            var legacy = new net.minecraft.nbt.ListTag();
            for (UUID id : legacyCoconutFarms) legacy.add(net.minecraft.nbt.NbtUtils.createUUID(id));
            tag.put("LegacyCoconutFarms", legacy);
        }
        if (pendingShrineNuts > 0) tag.putInt("PendingShrineNuts", pendingShrineNuts);
        if (pendingCrystalNuts > 0) tag.putInt("PendingCrystalNuts", pendingCrystalNuts);
        tag.putInt("Found", found);
        tag.putInt("Balance", balance);
        if (exchangedForQiGems > 0) tag.putLong("WalnutsExchangedForQiGems", exchangedForQiGems);
        if (treeHitTick >= 0) tag.putLong("PendingHutTree", treeHitTick);
        if (!hintName.isEmpty()) {
            tag.putInt("HutHintDay", hintDay);
            tag.putString("HutHintName", hintName);
        }
        tag.putLong("FirstParrotStart", firstParrotStart);
        tag.putBoolean("FirstParrotFed", firstParrotFed);
        if (firstParrotPaid > 0) tag.putInt("FirstParrotPaid", firstParrotPaid);
        tag.putLong("BananaOfferingStart", bananaOfferingStart);
        tag.putString("BananaAltarDimension", bananaAltarDimension);
        tag.putLong("BananaAltarPosition", bananaAltarPosition);
        writeSources(tag);
        if (sourcesBeforeDelivery!=null) tag.put("BeforeGoldenParrotDelivery",sourcesBeforeDelivery.copy());
        var prizes = new net.minecraft.nbt.ListTag();
        pendingDarts.forEach((player, prize) -> {
            var entry = new CompoundTag();
            entry.putUUID("Player", player);
            entry.putUUID("Ticket", prize.ticket);
            entry.putBoolean("Perfect", prize.perfect);
            prizes.add(entry);
        });
        tag.put("PendingDartsPrizes", prizes);
        return tag;
    }

    private void writeSources(CompoundTag tag) {
        var collected = new net.minecraft.nbt.ListTag();
        for (String key : collectedNuts) collected.add(net.minecraft.nbt.StringTag.valueOf(key));
        tag.put("CollectedNuts", collected);
        var limits = new CompoundTag();
        limitedDrops.forEach(limits::putInt);
        tag.put("LimitedDrops", limits);
    }

    private void migrateStoneQuota(String key, int previous) {
        if (goldenParrotActivated && limitedDrops(key)==EXHAUSTED) return;
        int count = com.stardew.craft.port.PortJava.clamp(Math.max(previous, limitedDrops(key)), 0, 5);
        if (count > 0) limitedDrops.put(key, count);
    }

    public static GoldenWalnutData load(CompoundTag tag, HolderLookup.Provider provider) {
        GoldenWalnutData data = new GoldenWalnutData();
        if (tag.contains("BeforeGoldenParrotDelivery",net.minecraft.nbt.Tag.TAG_COMPOUND))
            data.sourcesBeforeDelivery=tag.getCompound("BeforeGoldenParrotDelivery").copy();
        data.orderDay=tag.contains("GoldenParrotOrderDay") ? tag.getInt("GoldenParrotOrderDay") : -1;
        data.goldPaid=tag.getInt("GoldenParrotGoldPaid");
        data.delivered=tag.getInt("GoldenParrotDelivered");
        data.goldenParrotActivated=tag.getBoolean("ActivatedGoldenParrot");
        data.goldenCoconutCracked = tag.getBoolean("GoldenCoconutCracked");
        data.migrateCoconutFarms = data.goldenCoconutCracked && !tag.contains("LegacyCoconutFarms");
        for (var entry : tag.getList("LegacyCoconutFarms", net.minecraft.nbt.Tag.TAG_INT_ARRAY)) {
            data.legacyCoconutFarms.add(net.minecraft.nbt.NbtUtils.loadUUID(entry));
        }
        data.found = Math.max(0, tag.getInt("Found"));
        data.treeHitTick = tag.contains("PendingHutTree") ? tag.getLong("PendingHutTree") : -1;
        data.hintDay = tag.getInt("HutHintDay");
        data.hintName = tag.getString("HutHintName");
        data.balance = Math.max(0, tag.getInt("Balance"));
        data.exchangedForQiGems = Math.max(0L, tag.getLong("WalnutsExchangedForQiGems"));
        data.firstParrotFed = tag.getBoolean("FirstParrotFed");
        data.firstParrotPaid = tag.getInt("FirstParrotPaid");
        data.firstParrotStart = !data.firstParrotFed && tag.contains("FirstParrotStart") ? tag.getLong("FirstParrotStart") : -1;
        data.bananaOfferingStart = tag.contains("BananaOfferingStart") ? tag.getLong("BananaOfferingStart") : -1;
        data.bananaAltarDimension = tag.getString("BananaAltarDimension");
        data.bananaAltarPosition = tag.getLong("BananaAltarPosition");
        for (var value : tag.getList("CollectedNuts", net.minecraft.nbt.Tag.TAG_STRING)) {
            if (!value.getAsString().isBlank()) data.collectedNuts.add(value.getAsString());
        }
        if (data.isCollected("IslandShrinePuzzle"))
            data.pendingShrineNuts = com.stardew.craft.port.PortJava.clamp(tag.getInt("PendingShrineNuts"), 0, 5);
        if (data.isCollected("IslandWestCavePuzzle"))
            data.pendingCrystalNuts = com.stardew.craft.port.PortJava.clamp(tag.getInt("PendingCrystalNuts"), 0, 3);
        CompoundTag limits = tag.getCompound("LimitedDrops");
        for (String key : limits.getAllKeys()) if (!key.isBlank()) data.limitedDrops.put(key, Math.max(0, limits.getInt(key)));
        // Previous saves kept these same lifetime quotas outside LimitedDrops.
        // In mixed saves both counters describe the same awards.
        data.migrateStoneQuota("MusselStone", tag.getInt("MusselStoneDrops"));
        data.migrateStoneQuota("VolcanoMining", tag.getInt("VolcanoMiningDrops"));
        var prizes = tag.getList("PendingDartsPrizes", net.minecraft.nbt.Tag.TAG_COMPOUND);
        for (int i = 0; i < prizes.size() && data.dartsStage() < 3; i++) {
            var entry = prizes.getCompound(i);
            if (entry.hasUUID("Player") && entry.hasUUID("Ticket")) {
                data.pendingDarts.put(entry.getUUID("Player"), new DartsPrize(entry.getUUID("Ticket"), entry.getBoolean("Perfect")));
            }
        }
        return data;
    }
}
