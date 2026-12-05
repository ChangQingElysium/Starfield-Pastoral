package com.stardew.craft.animal.runtime;

import com.stardew.craft.port.PortItemStacks;
import com.stardew.craft.building.runtime.BuildingRecord;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;
import java.util.*;

/** Server-thread ledger. Legacy imports and their receipts are saved with the resulting state. */
public final class LivestockWorldData extends SavedData {
    private static final String DATA_NAME = "stardew_livestock";

    public void checkpoint(MinecraftServer server) {
        com.stardew.craft.util.SavedDataCheckpoint.write(server, DATA_NAME, this);
    }

    // Only one wallet delivery can be outstanding. Keep its acknowledgement even after a sale.
    private UUID lastDelivery;
    private long retryDeliveryAt;
    long retrySaleAt;
    final LivestockPickups pickups = new LivestockPickups();
    private final Map<UUID, LivestockRecord> animals = new LinkedHashMap<>();
    // A machine chunk may lag behind a sale. Older residents have no origin flag,
    // so keep removed identities even when we cannot tell whether they hatched.
    private final Set<UUID> retired = new LinkedHashSet<>();
    // Receipts outlive sales, collection and farm deletion. They are never regenerated from live rows.
    private final Map<String, UUID> legacyImports = new LinkedHashMap<>();
    public UUID legacyImport(String source) { return legacyImports.get(source); }
    public boolean importLegacyAnimal(String source, LivestockRecord animal, boolean newborn) {
        if (legacyImports.containsKey(source)) return false;
        if (animals.containsKey(animal.id())) throw new IllegalStateException("Legacy animal UUID collision");
        put(animal); newborn(animal.id(), newborn); legacyImports.put(source, animal.id()); setDirty(); return true;
    }
    public boolean importLegacyProduct(String source, Product product) {
        if (legacyImports.containsKey(source)) return false;
        if (eggs.containsKey(product.id())) throw new IllegalStateException("Legacy product UUID collision");
        product(product); legacyImports.put(source, product.id()); setDirty(); return true;
    }
    public void importLegacyHay(String source, UUID farm, int amount) {
        if (legacyImports.containsKey(source)) return;
        hay(farm, Math.addExact(hay(farm), Math.max(0, amount)));
        legacyImports.put(source, farm); setDirty();
    }
    public void importLegacyHome(String source, UUID home, boolean doorOpen, int day) {
        if (legacyImports.containsKey(source)) return;
        outdoorsAllowed(home, doorOpen); feedDays.put(home, Math.max(feedDay(home), day));
        legacyImports.put(source, home); setDirty();
    }
    private final Map<UUID, Product> eggs = new LinkedHashMap<>();
    private final Map<UUID,Integer> birthDays = new HashMap<>();
    private final Set<UUID> newborns = new HashSet<>();
    public int birthDay(UUID farm) { return birthDays.getOrDefault(farm,-1); }
    public void birthDay(UUID farm,int day) { birthDays.put(farm,day);setDirty(); }
    public boolean newborn(UUID id) { return newborns.contains(id); }
    public void newborn(UUID id,boolean value) { if(value)newborns.add(id);else newborns.remove(id);setDirty(); }
    // Homes on the same farm share an absolute silo balance. Never have two in flight.
    private final Map<UUID, Batch> pending = new LinkedHashMap<>();
    private record Failure(String reason, Component hint) {}
    private final Map<UUID, Failure> failures = new HashMap<>();
    List<Batch> batches() { return List.copyOf(pending.values()); }
    public boolean pendingHome(UUID home) { return pending.containsKey(home); }
    public boolean pendingFarm(UUID farm) {
        return pending.values().stream().anyMatch(batch -> farm.equals(batch.farm()));
    }
    boolean failed(UUID home) { return failures.containsKey(home); }
    Component repairHint(UUID home) {
        var failure = failures.get(home);
        return failure == null ? null : failure.hint();
    }
    void failed(Batch batch, RuntimeException failure, Component hint) {
        var reason = new Failure(failure.toString(), hint);
        if (!reason.equals(failures.put(batch.home(), reason)))
            com.stardew.craft.StardewCraft.LOGGER.error("Livestock settlement deferred for farm {}, home {}, day {}. Will retry after repair.",
                    batch.farm(), batch.home(), batch.day(), failure);
    }
    private long nextRandomId = 2;
    private final Map<UUID, Integer> hay = new HashMap<>();
    private final Map<UUID, Integer> feedDays = new HashMap<>();
    // Only the 18:00 cutoff affects recall. Old saves without a recorded bedtime keep
    // their late-night default. Periodic catch-up must not overwrite an actual early night.
    private final Set<Integer> earlyNights = new HashSet<>();
    void recordBedtime(int day, int minutes) {
        if (minutes <= 1080 ? earlyNights.add(day) : earlyNights.remove(day)) setDirty();
    }
    boolean earlyBedtime(int day) { return earlyNights.contains(day); }
    void forgetSettledBedtimes() {
        if (earlyNights.isEmpty()) return;
        int through = animals.values().stream().filter(a -> a.species().known())
                .mapToInt(a -> Math.max(a.settledDay(), pausedHomes.getOrDefault(a.home(), -1)))
                .min().orElse(Integer.MAX_VALUE);
        if (earlyNights.removeIf(day -> day <= through)) setDirty();
    }
    private final Map<UUID, Integer> spouseFeedDays = new HashMap<>();

    boolean spouseFedHome(UUID home, int day) { return spouseFeedDays.getOrDefault(home, -1) == day; }

    void prepareSpouseFeeding(Batch batch) {
        prepare(batch);
        spouseFeedDays.put(batch.home(), batch.day());
    }

    private final Map<UUID, Integer> pausedHomes = new HashMap<>();
    private final Set<UUID> closedHomes = new HashSet<>();
    public boolean outdoorsAllowed(UUID home) { return !closedHomes.contains(home); }
    public void outdoorsAllowed(UUID home, boolean allowed) { if (allowed) closedHomes.remove(home); else closedHomes.add(home); setDirty(); }
    public int hay(UUID farm) { return hay.getOrDefault(farm, 0); }
    public void hay(UUID farm, int amount) { if (amount < 0) throw new IllegalArgumentException("Negative hay"); hay.put(farm, amount); setDirty(); }
    public int feedDay(UUID home) { return feedDays.getOrDefault(home, -1); }

    /** Missing/temporarily hidden housing pauses care instead of banking future starvation days. */
    public void pauseHome(UUID home, int day) {
        if (pausedHomes.getOrDefault(home, -1) < day) { pausedHomes.put(home, day); setDirty(); }
        if (feedDay(home) < day) { feedDays.put(home, day); setDirty(); }
    }
    LivestockRecord resumeResident(LivestockRecord animal) {
        int day = pausedHomes.getOrDefault(animal.home(), animal.settledDay());
        return day > animal.settledDay() ? animal.withCare(day, animal.care()) : animal;
    }
    public void resumeHome(UUID home, UUID farm, int environmentStamp) {
        if (!pausedHomes.containsKey(home)) return;
        for (var animal : all()) if (animal.home().equals(home) && animal.farm().equals(farm)) {
            var location = animal.location();
            var resumed = resumeResident(animal);
            if (location != null) resumed = resumed.at(new LivestockLocation(location.position(), location.homeAnchor(),
                    location.outside(), Math.max(environmentStamp, location.environmentStamp()), location.leftOut()));
            put(resumed);
        }
        pausedHomes.remove(home);
        setDirty();
    }

    public record Product(UUID id, UUID animal, UUID home, boolean large, int quality, String item, int count, BlockPos position, CompoundTag stackData) {
        public Product {stackData=stackData.copy();}
        @Override public CompoundTag stackData(){return stackData.copy();}
        public Product at(BlockPos pos) {
            return new Product(id, animal, home, large, quality, item, count, pos, stackData);
        }
        public boolean truffle() {
            return item.equals("truffle") || item.equals("stardewcraft:truffle");
        }
        public Product(UUID id,UUID animal,UUID home,boolean large,int quality,String item,int count,BlockPos position){this(id,animal,home,large,quality,item,count,position,new CompoundTag());}
        public static Product fromStack(net.minecraft.server.level.ServerLevel level,LivestockRecord animal,net.minecraft.world.item.ItemStack stack){
            return new Product(UUID.randomUUID(),animal.id(),animal.home(),false,com.stardew.craft.item.quality.QualityHelper.getQuality(stack),net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(stack.getItem()).toString(),stack.getCount(),null,(CompoundTag)PortItemStacks.save(stack, level.registryAccess()));
        }
        public Product(UUID id, UUID animal, UUID home, boolean large, int quality) { this(id, animal, home, large, quality, large ? "large_egg_white" : "egg_white", 1, null); }
        public CompoundTag save() {
            var tag = new CompoundTag(); tag.putUUID("Id", id); tag.putUUID("Animal", animal); tag.putUUID("Home", home);
            tag.putBoolean("Large", large); tag.putInt("Quality", quality); tag.put("Stack",stackData.copy()); tag.putString("Item", item); tag.putInt("Count", count); if (position != null) tag.putLong("Position", position.asLong()); return tag;
        }
        public static Product load(CompoundTag tag) { return new Product(tag.getUUID("Id"), tag.getUUID("Animal"), tag.getUUID("Home"), tag.getBoolean("Large"), tag.getInt("Quality"), tag.contains("Item") ? tag.getString("Item") : tag.getBoolean("Large") ? "large_egg_white" : "egg_white", tag.contains("Count") ? tag.getInt("Count") : 1, tag.contains("Position") ? BlockPos.of(tag.getLong("Position")) : null, tag.getCompound("Stack")); }
    }
    /** Write-ahead day result + exact local troughs to empty, replayed before projection/interaction. */
    public record Batch(UUID home, List<LivestockRecord> animals, List<Product> eggs, List<BlockPos> consumed, List<BlockPos> filled, UUID farm, int hayAfter, int day, Map<BlockPos, CompoundTag> collectors, CompoundTag statTargets) {
        public Batch(UUID home,List<LivestockRecord> animals,List<Product> eggs,List<BlockPos> consumed,List<BlockPos> filled,UUID farm,int hayAfter,int day,Map<BlockPos,CompoundTag> collectors){this(home,animals,eggs,consumed,filled,farm,hayAfter,day,collectors,new CompoundTag());}
        @Override public CompoundTag statTargets(){return statTargets.copy();}
        public Batch(UUID home, List<LivestockRecord> animals, List<Product> eggs, List<BlockPos> consumed, List<BlockPos> filled, UUID farm, int hayAfter, int day) { this(home, animals, eggs, consumed, filled, farm, hayAfter, day, Map.of()); }
        public Batch(UUID home, List<LivestockRecord> animals, List<Product> eggs, List<BlockPos> consumed) { this(home, animals, eggs, consumed, List.of(), null, 0, -1, Map.of()); }
        public Batch { statTargets=statTargets.copy();animals = List.copyOf(animals); eggs = List.copyOf(eggs); consumed = List.copyOf(consumed); filled = List.copyOf(filled); collectors = LivestockSettlement.plansWithReceipts(collectors); }
        CompoundTag save() {
            var tag = new CompoundTag(); tag.putUUID("Home", home);tag.put("StatTargets",statTargets.copy());
            var rows = new ListTag(); animals.forEach(a -> rows.add(a.save())); tag.put("Animals", rows);
            var products = new ListTag(); eggs.forEach(e -> products.add(e.save())); tag.put("Eggs", products);
            tag.putLongArray("Consumed", consumed.stream().mapToLong(BlockPos::asLong).toArray());
            tag.putLongArray("Filled", filled.stream().mapToLong(BlockPos::asLong).toArray());
            if (farm != null) tag.putUUID("Farm", farm); tag.putInt("HayAfter", hayAfter); tag.putInt("Day", day);
            var boxes = new ListTag(); collectors.forEach((pos, state) -> { var box = new CompoundTag(); box.putLong("Pos", pos.asLong()); box.put("State", state.copy()); boxes.add(box); }); tag.put("Collectors", boxes); return tag;
        }
        static Batch load(CompoundTag tag) {
            var boxes = new LinkedHashMap<BlockPos, CompoundTag>(); for (var entry : tag.getList("Collectors", Tag.TAG_COMPOUND)) { var box = (CompoundTag)entry; boxes.put(BlockPos.of(box.getLong("Pos")), box.getCompound("State")); }
            return new Batch(tag.getUUID("Home"), tag.getList("Animals", Tag.TAG_COMPOUND).stream().map(t -> LivestockRecord.load((CompoundTag)t)).toList(),
                    tag.getList("Eggs", Tag.TAG_COMPOUND).stream().map(t -> Product.load((CompoundTag)t)).toList(),
                    Arrays.stream(tag.getLongArray("Consumed")).mapToObj(BlockPos::of).toList(),
                    Arrays.stream(tag.getLongArray("Filled")).mapToObj(BlockPos::of).toList(), tag.hasUUID("Farm") ? tag.getUUID("Farm") : null, tag.getInt("HayAfter"), tag.getInt("Day"), boxes,tag.getCompound("StatTargets"));
        }
    }
    public static LivestockWorldData get(MinecraftServer server) {
        if (!server.isSameThread()) throw new IllegalStateException("Livestock access requires server thread");
        return server.overworld().getDataStorage().computeIfAbsent(com.stardew.craft.port.PortSavedData.loader(new com.stardew.craft.port.PortSavedData.Factory<>(LivestockWorldData::new, LivestockWorldData::load)), com.stardew.craft.port.PortSavedData.constructor(new com.stardew.craft.port.PortSavedData.Factory<>(LivestockWorldData::new, LivestockWorldData::load)), DATA_NAME);
    }
    public void removeFarm(UUID farm, Set<UUID> homes) {
        pending.values().removeIf(batch -> farm.equals(batch.farm()) || homes.contains(batch.home()));
        failures.keySet().retainAll(pending.keySet());
        var removed = animals.values().stream().filter(a -> a.farm().equals(farm)).map(LivestockRecord::id).collect(java.util.stream.Collectors.toSet());
        retired.addAll(removed);
        animals.keySet().removeAll(removed); newborns.removeAll(removed);
        eggs.values().removeIf(e -> homes.contains(e.home()) || removed.contains(e.animal()));
        hay.remove(farm); birthDays.remove(farm); feedDays.keySet().removeAll(homes); spouseFeedDays.keySet().removeAll(homes); pausedHomes.keySet().removeAll(homes); closedHomes.removeAll(homes); setDirty();
    }
    /** Utility.areThereAnyOtherAnimalsWithThisName: exact name match among the farm's other animals. */
    public boolean nameTaken(UUID farm, String name, UUID except) {
        return animals.values().stream().anyMatch(a -> a.farm().equals(farm) && !a.id().equals(except) && a.name().equals(name));
    }
    public List<LivestockRecord> all() { return List.copyOf(animals.values()); }
    public LivestockRecord find(UUID id) { return animals.get(id); }
    public int occupancy(BuildingRecord home) {
        return (int) animals.values().stream().filter(a -> a.livesIn(home)).count();
    }
    /** Raw references are still relevant when guarding destructive removal of a building. */
    public int occupancy(UUID home) { return (int) animals.values().stream().filter(a -> a.home().equals(home)).count(); }
    public void put(LivestockRecord animal) { animals.put(animal.id(), animal); setDirty(); }
    boolean recoverPurchase(MinecraftServer server) {
        var wallet = com.stardew.craft.money.SharedMoneyData.get(server);
        if (server.getTickCount() < retryDeliveryAt) return false;
        var paid = wallet.pendingAnimal();
        if (paid == null) return true;
        // Replay the exact grant, even if the shop, membership or prices have changed.
        deliverPurchase(paid);
        try {
            // A failed asynchronous autosave may have cleared the dirty flag since our last attempt.
            setDirty();
            checkpoint(server);
        } catch (java.io.UncheckedIOException failure) {
            // The debit and grant are already durable together. Keep the receipt and
            // let the player use the animal, but never replace it with a second payment.
            retryDeliveryAt = server.getTickCount() + 100L;
            com.stardew.craft.StardewCraft.LOGGER.error("Will retry livestock delivery {}", paid.id(), failure);
            return false;
        }
        wallet.finishAnimalDelivery(paid.id());
        return true;
    }

    void deliverPurchase(LivestockRecord animal) {
        if (animal.id().equals(lastDelivery)) return;
        if (animals.containsKey(animal.id())) throw new IllegalStateException("Purchase identity collision");
        put(animal);
        lastDelivery = animal.id();
    }

    public long allocateRandomId() { long id = nextRandomId; nextRandomId += 2; setDirty(); return id; }
    void rememberRetired(UUID id) {
        if (id != null && retired.add(id)) setDirty();
    }

    public void remove(UUID id) {
        // Recovery may already have saved the removal in an older ledger format.
        rememberRetired(id);
        if (animals.remove(id) != null) {
            newborns.remove(id);
            setDirty();
        }
    }

    public boolean claimedHatch(UUID receipt, String legacyKey) {
        return receipt != null && (animals.containsKey(receipt) || retired.contains(receipt))
                || !legacyKey.isEmpty() && legacyImports.containsKey(legacyKey);
    }

    /** The machine keeps its input until the resident and any legacy receipt are durable. */
    public void hatch(MinecraftServer server, LivestockRecord baby, String legacyKey) {
        if (claimedHatch(baby.id(), legacyKey)) throw new IllegalStateException("Already claimed hatch " + baby.id());
        put(baby);
        if (!legacyKey.isEmpty()) legacyImports.put(legacyKey, baby.id());
        try {
            checkpoint(server);
        } catch (RuntimeException failure) {
            // This was never a resident. Do not retire the receipt on rollback.
            animals.remove(baby.id());
            if (!legacyKey.isEmpty()) legacyImports.remove(legacyKey);
            setDirty();
            throw failure;
        }
    }
    public void product(Product egg) { eggs.put(egg.id(), egg); setDirty(); }
    public List<Product> eggs() { return List.copyOf(eggs.values()); }
    public Product egg(UUID id) { return eggs.get(id); }
    public boolean collect(UUID id) { boolean removed = eggs.remove(id) != null; if (removed) setDirty(); return removed; }
    public Batch pending() { return pending.isEmpty() ? null : pending.values().iterator().next(); }
    public void prepare(Batch batch) {
        if (pendingHome(batch.home()) || batch.farm() != null && pendingFarm(batch.farm()))
            throw new IllegalStateException("Farm already has a pending livestock settlement");
        pending.put(batch.home(), batch);
        setDirty();
    }
    public void finish() {
        if (pending.size() > 1) throw new IllegalStateException("Specify the settlement to finish");
        if (!pending.isEmpty()) finish(pending());
    }
    void finish(Batch batch) {
        if (pending.get(batch.home()) != batch) throw new IllegalStateException("Stale livestock settlement");
        batch.animals.forEach(this::put);
        batch.eggs.forEach(e -> eggs.put(e.id, e));
        if (batch.farm != null) {
            hay(batch.farm, batch.hayAfter);
            feedDays.merge(batch.home, batch.day, Math::max);
        }
        pending.remove(batch.home());
        failures.remove(batch.home());
        setDirty();
    }
    @Override public CompoundTag save(CompoundTag tag) { net.minecraft.core.HolderLookup.Provider registries = com.stardew.craft.port.PortRegistries.lookup();
        if (!earlyNights.isEmpty()) tag.putIntArray("EarlyNights", earlyNights.stream().mapToInt(Integer::intValue).sorted().toArray());
        pickups.save(tag);
        if (!retired.isEmpty()) {
            var ids = new ListTag();
            retired.forEach(id -> ids.add(net.minecraft.nbt.NbtUtils.createUUID(id)));
            tag.put("RetiredAnimals", ids);
        }
        if (lastDelivery != null) tag.putUUID("LastDelivery", lastDelivery);
        tag.putInt("Format", 1); tag.putLong("NextRandomId", nextRandomId);
        var imported = new CompoundTag(); legacyImports.forEach(imported::putUUID); tag.put("LegacyImports", imported);
        var rows = new ListTag(); animals.values().forEach(a -> rows.add(a.save())); tag.put("Animals", rows);
        var products = new ListTag(); eggs.values().forEach(e -> products.add(e.save())); tag.put("Eggs", products);
        var births = new CompoundTag(); birthDays.forEach((id,day)->births.putInt(id.toString(),day)); tag.put("BirthDays",births);
        var babies = new ListTag(); newborns.forEach(id->babies.add(net.minecraft.nbt.StringTag.valueOf(id.toString())));tag.put("Newborns",babies);
        var feed = new CompoundTag(); hay.forEach((id, amount) -> feed.putInt(id.toString(), amount)); tag.put("FarmHay", feed);
        var spouseDays = new CompoundTag();
        spouseFeedDays.forEach((id, day) -> spouseDays.putInt(id.toString(), day));
        tag.put("SpouseFeedDays", spouseDays);
        var days = new CompoundTag(); feedDays.forEach((id, day) -> days.putInt(id.toString(), day)); tag.put("FeedDays", days);
        var paused = new CompoundTag(); pausedHomes.forEach((id, day) -> paused.putInt(id.toString(), day)); tag.put("PausedHomes", paused);
        var doors = new ListTag(); closedHomes.forEach(id -> doors.add(net.minecraft.nbt.StringTag.valueOf(id.toString()))); tag.put("ClosedHomes", doors);
        // Keep the single-batch representation for existing worlds.
        if (!pending.isEmpty()) {
            var batches = pending.values().iterator();
            tag.put("Pending", batches.next().save());
            var more = new ListTag();
            batches.forEachRemaining(batch -> more.add(batch.save()));
            if (!more.isEmpty()) tag.put("AdditionalPending", more);
        }
        return tag;
    }
    public static LivestockWorldData load(CompoundTag tag, HolderLookup.Provider registries) {
        if (tag.getInt("Format") != 1) throw new IllegalArgumentException("Unsupported livestock format");
        var data = new LivestockWorldData();
        for (int day : tag.getIntArray("EarlyNights")) data.earlyNights.add(day);
        data.pickups.load(tag);
        for (var id : tag.getList("RetiredAnimals", Tag.TAG_INT_ARRAY))
            data.retired.add(net.minecraft.nbt.NbtUtils.loadUUID(id));
        if (tag.hasUUID("LastDelivery")) data.lastDelivery = tag.getUUID("LastDelivery");
        data.nextRandomId = tag.getLong("NextRandomId");
        var imported = tag.getCompound("LegacyImports");
        for (var key : imported.getAllKeys()) data.legacyImports.put(key, imported.getUUID(key));
        for (var row : tag.getList("Animals", Tag.TAG_COMPOUND)) { var a = LivestockRecord.load((CompoundTag)row); data.animals.put(a.id(), a); }
        for (var row : tag.getList("Eggs", Tag.TAG_COMPOUND)) { var e = Product.load((CompoundTag)row); data.eggs.put(e.id(), e); }
        var births = tag.getCompound("BirthDays");for(var key:births.getAllKeys())data.birthDays.put(UUID.fromString(key),births.getInt(key));
        for(var value:tag.getList("Newborns",Tag.TAG_STRING))data.newborns.add(UUID.fromString(value.getAsString()));
        var feed = tag.getCompound("FarmHay"); for (var key : feed.getAllKeys()) data.hay.put(UUID.fromString(key), feed.getInt(key));
        var spouseDays = tag.getCompound("SpouseFeedDays");
        for (var key : spouseDays.getAllKeys()) data.spouseFeedDays.put(UUID.fromString(key), spouseDays.getInt(key));
        var days = tag.getCompound("FeedDays"); for (var key : days.getAllKeys()) data.feedDays.put(UUID.fromString(key), days.getInt(key));
        var paused = tag.getCompound("PausedHomes"); for (var key : paused.getAllKeys()) data.pausedHomes.put(UUID.fromString(key), paused.getInt(key));
        for (var value : tag.getList("ClosedHomes", Tag.TAG_STRING)) data.closedHomes.add(UUID.fromString(value.getAsString()));
        if (tag.contains("Pending")) data.prepare(Batch.load(tag.getCompound("Pending")));
        for (var entry : tag.getList("AdditionalPending", Tag.TAG_COMPOUND))
            data.prepare(Batch.load((CompoundTag) entry));
        return data;
    }
}
