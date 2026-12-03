package com.stardew.craft.mining;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;

final class DangerousMineData extends SavedData {
    private static final String NAME = "stardew_dangerous_mines";
    private final Map<UUID, FarmMines> farms = new HashMap<>();
    private final Map<Integer, UUID> owners = new HashMap<>();
    private int nextWing = 1;

    static DangerousMineData get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(com.stardew.craft.port.PortSavedData.loader(new com.stardew.craft.port.PortSavedData.Factory<>(
                DangerousMineData::new, DangerousMineData::load)), com.stardew.craft.port.PortSavedData.constructor(new com.stardew.craft.port.PortSavedData.Factory<>(
                DangerousMineData::new, DangerousMineData::load)), NAME);
    }

    FarmMines farm(UUID farm) { return farms.get(farm); }
    UUID owner(int wing) { return owners.get(wing); }

    boolean hasRoom(UUID farm) {
        return farms.containsKey(farm) || nextWing <= MineFloorAddress.MAX_WING;
    }

    FarmMines allocate(UUID farm) {
        var existing = farms.get(farm);
        if (existing != null) return existing;
        if (!hasRoom(farm)) throw new IllegalStateException("No room for farm " + farm + " in the mine dimension");
        var assigned = new FarmMines(nextWing++, new Mine(), new Mine());
        farms.put(farm, assigned);
        owners.put(assigned.wing(), farm);
        setDirty();
        return assigned;
    }

    void advanceDay(int day) {
        for (var farm : farms.values()) {
            boolean minesChanged = farm.mines().advanceDay(day);
            boolean skullChanged = farm.skull().advanceDay(day);
            if (minesChanged || skullChanged) setDirty();
        }
    }

    record FarmMines(int wing, Mine mines, Mine skull) {
        Mine state(DangerousMines.Kind kind) {
            return kind == DangerousMines.Kind.MINES ? mines : skull;
        }
    }

    static final class Mine {
        private int orderUntil;
        private int orderDepth;
        private int shrineAvailableDay;
        private int shrineToggleDay;
        private boolean shrineOn;

        int difficulty(int day) {
            return (shrineOn(day) ? 1 : 0) + (inChallenge(day) ? 1 : 0);
        }

        boolean inChallenge(int day) { return orderUntil > day; }
        int orderDepth() { return orderDepth; }
        boolean shrineRevealed() { return shrineAvailableDay > 0; }
        boolean shrineUnlocked(int day) { return shrineAvailableDay > 0 && shrineAvailableDay <= day; }
        boolean shrinePending(int day) { return shrineToggleDay > day; }
        boolean shrineOn(int day) { return shrineOn ^ (shrineToggleDay > 0 && shrineToggleDay <= day); }

        void start(int dueDay) {
            orderUntil = dueDay;
            orderDepth = 0;
        }

        void finish(int day) { orderUntil = Math.min(orderUntil, day + 1); }

        boolean reach(int depth) {
            if (depth <= orderDepth) return false;
            orderDepth = depth;
            return true;
        }

        boolean unlockShrine(int day) {
            if (shrineAvailableDay != 0 && shrineAvailableDay <= day) return false;
            shrineAvailableDay = day;
            return true;
        }

        boolean toggleTomorrow(int day) {
            if (!shrineUnlocked(day) || shrinePending(day)) return false;
            advanceDay(day);
            shrineToggleDay = day + 1;
            return true;
        }

        boolean cancelToggle(int day) {
            if (!shrinePending(day)) return false;
            shrineToggleDay = 0;
            return true;
        }

        boolean advanceDay(int day) {
            boolean changed = false;
            if (orderUntil > 0 && orderUntil <= day) {
                orderUntil = 0;
                orderDepth = 0;
                changed = true;
            }
            if (shrineToggleDay > 0 && shrineToggleDay <= day) {
                shrineOn = !shrineOn;
                shrineToggleDay = 0;
                changed = true;
            }
            return changed;
        }

        CompoundTag save() {
            var tag = new CompoundTag();
            tag.putInt("OrderUntil", orderUntil);
            tag.putInt("OrderDepth", orderDepth);
            tag.putInt("ShrineAvailableDay", shrineAvailableDay);
            tag.putInt("ShrineToggleDay", shrineToggleDay);
            tag.putBoolean("ShrineOn", shrineOn);
            return tag;
        }

        static Mine load(CompoundTag tag) {
            var state = new Mine();
            state.orderUntil = tag.getInt("OrderUntil");
            state.orderDepth = tag.getInt("OrderDepth");
            state.shrineAvailableDay = tag.getInt("ShrineAvailableDay");
            state.shrineToggleDay = tag.getInt("ShrineToggleDay");
            state.shrineOn = tag.getBoolean("ShrineOn");
            return state;
        }
    }

    static DangerousMineData load(CompoundTag tag, HolderLookup.Provider provider) {
        var data = new DangerousMineData();
        data.nextWing = Math.max(1, tag.getInt("NextWing"));
        var farms = tag.getCompound("Farms");
        for (String key : farms.getAllKeys()) {
            var entry = farms.getCompound(key);
            int wing = entry.getInt("Wing");
            var owner = UUID.fromString(key);
            if (wing < 1 || wing > MineFloorAddress.MAX_WING || data.owners.containsKey(wing)) {
                throw new IllegalStateException("Invalid dangerous mine assignment for " + owner);
            }
            data.farms.put(owner, new FarmMines(wing, Mine.load(entry.getCompound("Mines")),
                    Mine.load(entry.getCompound("Skull"))));
            data.owners.put(wing, owner);
            data.nextWing = Math.max(data.nextWing, wing + 1);
        }
        return data;
    }

    @Override
    public CompoundTag save(CompoundTag tag) { net.minecraft.core.HolderLookup.Provider provider = com.stardew.craft.port.PortRegistries.lookup();
        var entries = new CompoundTag();
        farms.forEach((owner, farm) -> {
            var entry = new CompoundTag();
            entry.putInt("Wing", farm.wing());
            entry.put("Mines", farm.mines().save());
            entry.put("Skull", farm.skull().save());
            entries.put(owner.toString(), entry);
        });
        tag.put("Farms", entries);
        tag.putInt("NextWing", nextWing);
        return tag;
    }
}
