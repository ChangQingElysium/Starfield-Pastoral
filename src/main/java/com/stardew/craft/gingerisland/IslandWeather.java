package com.stardew.craft.gingerisland;

import com.stardew.craft.core.ModDimensions;
import com.stardew.craft.time.StardewTimeManager;
import com.stardew.craft.util.StardewDeterministicRandom;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;

/** The Island location context belongs to the host farm, including when a guest uses a rain totem. */
public final class IslandWeather extends SavedData {
    private int firstNaturalDay = Integer.MAX_VALUE;
    private int forcedDay = -1;
    private int previousForcedDay = -1;
    private int birdCalendarDay;
    private int rainyDays;
    private int startledDay = -1;
    private int cachedDay = -1;
    private Forecast cached;

    public record Forecast(boolean rain, boolean rainTomorrow) {}
    public static final Forecast CLEAR = new Forecast(false, false);

    private IslandWeather() {}

    private static IslandWeather load(CompoundTag tag, HolderLookup.Provider lookup) {
        var data = new IslandWeather();
        data.firstNaturalDay = tag.getInt("FirstNaturalDay");
        data.birdCalendarDay = tag.getInt("BirdCalendarDay");
        data.rainyDays = tag.getInt("BirdRainyDays");
        data.startledDay = tag.contains("BirdStartledDay") ? tag.getInt("BirdStartledDay") : -1;
        data.forcedDay = tag.getInt("TotemDay");
        data.previousForcedDay = tag.getInt("PreviousTotemDay");
        return data;
    }

    @Override public CompoundTag save(CompoundTag tag) { net.minecraft.core.HolderLookup.Provider lookup = com.stardew.craft.port.PortRegistries.lookup();
        tag.putInt("BirdCalendarDay", birdCalendarDay);
        tag.putInt("BirdRainyDays", rainyDays);
        tag.putInt("BirdStartledDay", startledDay);
        tag.putInt("FirstNaturalDay", firstNaturalDay);
        tag.putInt("TotemDay", forcedDay);
        tag.putInt("PreviousTotemDay", previousForcedDay);
        return tag;
    }

    private static IslandWeather get(ServerLevel level, UUID farm) {
        return level.getServer().overworld().getDataStorage().computeIfAbsent(com.stardew.craft.port.PortSavedData.loader(new com.stardew.craft.port.PortSavedData.Factory<>(() -> {
            var data = new IslandWeather();
            var valley = level.getServer().getLevel(ModDimensions.STARDEW_VALLEY);
            // Saves predating island forecasts may already have an established landing.
            if (valley != null && WillyDockLanding.recordedOwner(valley).filter(farm::equals).isPresent()) {
                data.firstNaturalDay = 1;
            }
            return data;
        }, IslandWeather::load)), com.stardew.craft.port.PortSavedData.constructor(new com.stardew.craft.port.PortSavedData.Factory<>(() -> {
            var data = new IslandWeather();
            var valley = level.getServer().getLevel(ModDimensions.STARDEW_VALLEY);
            // Saves predating island forecasts may already have an established landing.
            if (valley != null && WillyDockLanding.recordedOwner(valley).filter(farm::equals).isPresent()) {
                data.firstNaturalDay = 1;
            }
            return data;
        }, IslandWeather::load)), "stardewcraft_island_weather_" + farm);
    }

    static void arrived(ServerLevel level, UUID farm) {
        var data = get(level, farm);
        if (data.firstNaturalDay != Integer.MAX_VALUE) return;
        // Visited_Island is delivered tomorrow. Today's and tomorrow's forecasts already exist.
        data.firstNaturalDay = StardewTimeManager.get().getAbsoluteDay() + 2;
        data.cached = null;
        data.setDirty();
    }

    /** Position binding wins over the authored island's default host. */
    public static Optional<UUID> host(ServerLevel level, BlockPos pos) {
        var bound = IslandContext.farmInstance(level, pos);
        if (bound.isPresent() || !IslandClimate.contains(level.dimension(), pos) || IslandContext.isBound(level, pos)) return bound;
        var valley = level.getServer().getLevel(ModDimensions.STARDEW_VALLEY);
        return valley == null ? Optional.empty() : WillyDockLanding.recordedOwner(valley);
    }

    public static Forecast forecast(ServerLevel level, UUID farm) {
        var data = get(level, farm);
        int day = StardewTimeManager.get().getAbsoluteDay();
        if (data.cached == null || data.cachedDay != day) {
            long seed = level.getServer().overworld().getSeed();
            data.cached = new Forecast(data.rainOn(seed, farm, day), data.rainOn(seed, farm, day + 1));
            data.cachedDay = day;
        }
        return data.cached;
    }

    /** Morning settlement uses yesterday's rain for growth and today's rain for the new soil state. */
    public static boolean fieldRainOn(ServerLevel level, BlockPos soil, int day) {
        if (!IslandFarmField.soil(level, soil)) return false;
        return host(level, soil).map(id -> get(level, id).rainOn(level.getServer().overworld().getSeed(), id, day))
                .orElse(false);
    }

    private boolean rainOn(long seed, UUID farm, int day) {
        if (day == forcedDay || day == previousForcedDay) return true;
        return day >= firstNaturalDay && StardewDeterministicRandom.create(seed, day, farm.getMostSignificantBits(),
                farm.getLeastSignificantBits(), 0x49534c44).nextDouble() < .24;
    }

    /** Advance even rain days spent on the mainland. A totem forecast is settled before replacement. */
    static int birdIndex(ServerLevel level, UUID farm, int day) {
        var data = get(level, farm);
        long seed = level.getServer().overworld().getSeed();
        if (day > data.birdCalendarDay) {
            for (int date = data.birdCalendarDay + 1; date <= day; date++)
                if (data.rainOn(seed, farm, date)) data.rainyDays++;
            data.birdCalendarDay = day;
            data.setDirty();
        }
        return day == data.birdCalendarDay && data.startledDay != day && data.rainOn(seed, farm, day)
                ? Math.floorMod(data.rainyDays - 1, 4) : -1;
    }

    static void startledBird(ServerLevel level, UUID farm, int day) {
        var data = get(level, farm);
        data.startledDay = day;
        data.setDirty();
    }

    public static void rainTomorrow(ServerLevel level, UUID farm) {
        var data = get(level, farm);
        int tomorrow = StardewTimeManager.get().getAbsoluteDay() + 1;
        if (data.forcedDay == tomorrow) return;
        birdIndex(level, farm, tomorrow - 1);
        data.previousForcedDay = data.forcedDay;
        data.forcedDay = tomorrow;
        data.cached = null;
        data.setDirty();
    }

    /** Called for a player physically in the island context, including bound totem/obelisk arrivals. */
    public static Forecast visit(ServerLevel level, UUID host) {
        arrived(level, host);
        return forecast(level, host);
    }
}
