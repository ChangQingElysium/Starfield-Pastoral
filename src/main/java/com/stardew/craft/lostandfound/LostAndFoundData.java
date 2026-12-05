package com.stardew.craft.lostandfound;

import com.stardew.craft.port.PortItemStacks;
import com.stardew.craft.festival.desert.CalicoEggs;
import com.stardew.craft.festival.FairGrange;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.saveddata.SavedData;

import javax.annotation.Nonnull;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Farm-team shared storage for items returned through Lewis's lost-and-found service. */
public final class LostAndFoundData extends SavedData {
    private static final String DATA_NAME = "stardew_lost_and_found";

    private final Map<UUID, TeamReturns> returnsByFarm = new LinkedHashMap<>();

    final Map<net.minecraft.core.BlockPos, MartReturns.Placement> mart = new LinkedHashMap<>();

    private record GrangeKey(UUID farm, boolean debug) {}
    private final Map<GrangeKey, FairGrange> granges = new LinkedHashMap<>();

    public FairGrange grange(UUID farm, int day, boolean debug) {
        var key = new GrangeKey(farm, debug);
        var current = granges.get(key);
        if (current != null && current.day == day) return current;
        if (current != null) returnExhibits(current);
        var fresh = new FairGrange(farm, day, debug);
        granges.put(key, fresh);
        setDirty();
        return fresh;
    }

    public FairGrange judging(int day, boolean debug) {
        for (var display : granges.values()) {
            if (display.day == day && display.debug == debug && display.beingJudged()) return display;
        }
        return null;
    }

    public void closeGranges(int day, boolean debug) {
        granges.values().removeIf(display -> {
            if (display.day != day || display.debug != debug) return false;
            returnExhibits(display);
            return true;
        });
    }

    void returnPastGranges(int today) {
        granges.values().removeIf(display -> {
            if (display.day >= today) return false;
            returnExhibits(display);
            return true;
        });
    }

    private void returnExhibits(FairGrange display) {
        if (!display.exhibits.isEmpty()) {
            var team = returns(display.farm);
            for (var stack : com.stardew.craft.port.PortItemStacks.items(display.exhibits)) {
                if (!stack.isEmpty()) team.items.add(new StoredReturn(stack.copy(), display.day + 1, false));
            }
            team.changed();
        }
        setDirty();
    }

    public static LostAndFoundData get(ServerLevel level) {
        ServerLevel overworld = level.getServer().getLevel(Level.OVERWORLD);
        ServerLevel storageLevel = overworld == null ? level : overworld;
        return storageLevel.getDataStorage().computeIfAbsent(com.stardew.craft.port.PortSavedData.loader(factory()), com.stardew.craft.port.PortSavedData.constructor(factory()), DATA_NAME);
    }

    /** Unclaimed team property stays with the farm when the registry key changes. */
    public void transferReturns(UUID from, UUID to) {
        if (from.equals(to)) return;
        var old = returnsByFarm.remove(from);
        if (old == null) return;
        var next = returns(to);
        next.items.addAll(old.items);
        next.revision = Math.max(next.revision, old.revision) + 1;
        setDirty();
    }

    TeamReturns returns(UUID farmId) {
        return returnsByFarm.computeIfAbsent(farmId, ignored -> new TeamReturns());
    }

    TeamReturns returnsIfPresent(UUID farmId) {
        return returnsByFarm.get(farmId);
    }

    void removeIfEmpty(UUID farmId) {
        TeamReturns returns = returnsByFarm.get(farmId);
        if (returns != null && returns.items.isEmpty()) {
            returnsByFarm.remove(farmId);
            setDirty();
        }
    }

    public void removeCalicoEggs() {
        for (var team : returnsByFarm.values()) {
            int removed = 0;
            for (var item : team.items) removed += CalicoEggs.remove(item.stack);
            if (removed > 0) {
                team.items.removeIf(item -> item.stack.isEmpty());
                team.changed();
                setDirty();
            }
        }
        for (var display : granges.values()) if (CalicoEggs.remove(display.exhibits) > 0) setDirty();
    }

    public void removeFarm(UUID farmId) {
        boolean exhibitsRemoved = granges.keySet().removeIf(key -> key.farm().equals(farmId));
        if (returnsByFarm.remove(farmId) != null || exhibitsRemoved) setDirty();
    }

    Map<UUID, TeamReturns> allReturns() {
        return returnsByFarm;
    }

    @Override
    @Nonnull
    public CompoundTag save(@Nonnull CompoundTag tag) { net.minecraft.core.HolderLookup.Provider registries = com.stardew.craft.port.PortRegistries.lookup();
        CompoundTag farms = new CompoundTag();
        for (Map.Entry<UUID, TeamReturns> farmEntry : returnsByFarm.entrySet()) {
            TeamReturns returns = farmEntry.getValue();
            if (returns.items.isEmpty()) {
                continue;
            }
            CompoundTag returnsTag = new CompoundTag();
            returnsTag.putLong("Revision", returns.revision);
            ListTag items = new ListTag();
            for (StoredReturn stored : returns.items) {
                if (stored.stack.isEmpty()) {
                    continue;
                }
                CompoundTag itemTag = new CompoundTag();
                itemTag.putInt("AvailableDay", stored.availableDay);
                itemTag.putBoolean("Announced", stored.announced);
                itemTag.put("Stack", PortItemStacks.saveOptional(stored.stack, registries));
                items.add(itemTag);
            }
            returnsTag.put("Items", items);
            farms.put(farmEntry.getKey().toString(), returnsTag);
        }
        tag.put("Farms", farms);
        tag.put("MartPlacements", MartReturns.save(mart));
        var displays = new ListTag();
        granges.values().forEach(display -> displays.add(display.save(registries)));
        tag.put("Granges", displays);
        return tag;
    }

    private static LostAndFoundData load(CompoundTag tag, HolderLookup.Provider registries) {
        LostAndFoundData data = new LostAndFoundData();
        MartReturns.load(data.mart, tag.getList("MartPlacements", Tag.TAG_COMPOUND));
        for (var raw : tag.getList("Granges", Tag.TAG_COMPOUND)) {
            var row = (CompoundTag) raw;
            if (!row.hasUUID("Farm")) continue;
            var display = FairGrange.load(row, registries);
            data.granges.put(new GrangeKey(display.farm, display.debug), display);
        }
        CompoundTag farms = tag.getCompound("Farms");
        for (String key : farms.getAllKeys()) {
            try {
                UUID farmId = UUID.fromString(key);
                CompoundTag returnsTag = farms.getCompound(key);
                TeamReturns returns = new TeamReturns();
                returns.revision = returnsTag.getLong("Revision");
                ListTag items = returnsTag.getList("Items", Tag.TAG_COMPOUND);
                for (int i = 0; i < items.size(); i++) {
                    CompoundTag itemTag = items.getCompound(i);
                    ItemStack stack = PortItemStacks.parseOptional(registries, itemTag.getCompound("Stack"));
                    if (!stack.isEmpty()) {
                        returns.items.add(new StoredReturn(
                            stack,
                            itemTag.getInt("AvailableDay"),
                            itemTag.getBoolean("Announced")));
                    }
                }
                if (!returns.items.isEmpty()) {
                    data.returnsByFarm.put(farmId, returns);
                }
            } catch (IllegalArgumentException ignored) {
            }
        }
        return data;
    }

    private static com.stardew.craft.port.PortSavedData.Factory<LostAndFoundData> factory() {
        return new com.stardew.craft.port.PortSavedData.Factory<>(LostAndFoundData::new, LostAndFoundData::load);
    }

    static final class TeamReturns {
        private long revision;
        private final List<StoredReturn> items = new ArrayList<>();

        long revision() {
            return revision;
        }

        List<StoredReturn> items() {
            return items;
        }

        void changed() {
            revision++;
        }
    }

    static final class StoredReturn {
        private ItemStack stack;
        private final int availableDay;
        private boolean announced;

        StoredReturn(ItemStack stack, int availableDay, boolean announced) {
            this.stack = stack;
            this.availableDay = availableDay;
            this.announced = announced;
        }

        ItemStack stack() {
            return stack;
        }

        int availableDay() {
            return availableDay;
        }

        boolean announced() {
            return announced;
        }

        void setStack(ItemStack stack) {
            this.stack = stack;
        }

        void markAnnounced() {
            this.announced = true;
        }
    }
}
