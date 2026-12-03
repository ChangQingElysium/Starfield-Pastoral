package com.stardew.craft.festival;

import com.stardew.craft.floor.SurfaceFloorData;
import net.minecraft.nbt.CompoundTag;

public final class FestivalMapOverlayState {
    private final String overlayId;
    private String festivalId;
    private int year;
    private int season;
    private int day;
    private FestivalMapOverlayPhase phase;
    private int cursor;
    // Old saves and fully applied venues restore every entry.
    private int restoreLimit = -1;
    private FestivalMapPatch runtimePatch;
    private CompoundTag unreadablePatch;
    private boolean refreshWinterCarpet;

    boolean takeWinterCarpetRefresh() {
        boolean pending = refreshWinterCarpet;
        refreshWinterCarpet = false;
        return pending;
    }
    // Sparse: only changed supports that actually displaced a player's surface.
    private CompoundTag displacedFloors = new CompoundTag();

    void rememberFloor(int index, SurfaceFloorData.Cover cover) {
        displacedFloors.put(Integer.toString(index), cover.save());
    }

    SurfaceFloorData.Cover displacedFloor(int index) {
        if (displacedFloors.isEmpty()) return null;
        String key = Integer.toString(index);
        if (!displacedFloors.contains(key)) return null;
        var saved = displacedFloors.getCompound(key);
        return SurfaceFloorData.Cover.readRequired(saved);
    }

    boolean hasUnreadablePatch() {
        return unreadablePatch != null;
    }

    public FestivalMapOverlayState(String overlayId) {
        this.overlayId = overlayId == null ? "" : overlayId;
        this.phase = FestivalMapOverlayPhase.NONE;
    }

    public String overlayId() {
        return overlayId;
    }

    public String festivalId() {
        return festivalId;
    }

    public int year() {
        return year;
    }

    public int season() {
        return season;
    }

    public int day() {
        return day;
    }

    public FestivalMapOverlayPhase phase() {
        return phase;
    }

    public int cursor() {
        return cursor;
    }

    public FestivalMapPatch runtimePatch() {
        return runtimePatch;
    }

    boolean coversDate(FestivalDefinition festival, int year, int season, int day) {
        if (!festival.id().equalsIgnoreCase(festivalId) || !festival.mapOverlayId().equalsIgnoreCase(overlayId)
            || this.year != year || this.season != season) return false;
        // The snapshot date is the day the physical venue was first installed.
        // Later daily sessions in this same run share that snapshot, including its unfinished cursor.
        return this.day == day || (this.day < day && festival.hasAllDayVenue()
            && festival.isDate(season, this.day) && festival.isDate(season, day));
    }

    public void begin(String festivalId, int year, int season, int day, FestivalMapOverlayPhase phase) {
        this.festivalId = festivalId == null ? "" : festivalId;
        this.year = year;
        this.season = season;
        this.day = day;
        this.phase = phase == null ? FestivalMapOverlayPhase.NONE : phase;
        this.cursor = 0;
        this.restoreLimit = -1;
        this.displacedFloors = new CompoundTag();
    }

    void beginRestore() {
        restoreLimit = phase == FestivalMapOverlayPhase.APPLYING ? cursor : -1;
        cursor = 0;
        phase = FestivalMapOverlayPhase.RESTORING;
    }

    int entryLimit(int patchSize) {
        return phase == FestivalMapOverlayPhase.RESTORING && restoreLimit >= 0
            ? Math.min(restoreLimit, patchSize) : patchSize;
    }

    public void setRuntimePatch(FestivalMapPatch runtimePatch) {
        this.runtimePatch = runtimePatch;
    }

    public void clearRuntimePatch() {
        this.runtimePatch = null;
        this.displacedFloors = new CompoundTag();
    }

    public void setPhase(FestivalMapOverlayPhase phase) {
        this.phase = phase == null ? FestivalMapOverlayPhase.NONE : phase;
    }

    public void setCursor(int cursor) {
        this.cursor = Math.max(0, cursor);
    }

    CompoundTag save() {
        CompoundTag tag = new CompoundTag();
        tag.putString("OverlayId", overlayId);
        tag.putString("FestivalId", festivalId == null ? "" : festivalId);
        tag.putInt("Year", year);
        tag.putInt("Season", season);
        tag.putInt("Day", day);
        tag.putString("Phase", phase.name());
        tag.putInt("Cursor", cursor);
        if (phase == FestivalMapOverlayPhase.RESTORING && restoreLimit >= 0) {
            tag.putInt("RestoreLimit", restoreLimit);
        }
        if (refreshWinterCarpet) tag.putBoolean("RefreshWinterCarpet", true);
        if (!displacedFloors.isEmpty()) tag.put("DisplacedFloors", displacedFloors.copy());
        if (runtimePatch != null) {
            tag.put("RuntimePatch", runtimePatch.save());
        } else if (unreadablePatch != null) {
            tag.put("RuntimePatch", unreadablePatch.copy());
        }
        return tag;
    }

    static FestivalMapOverlayState load(CompoundTag tag) {
        FestivalMapOverlayState state = new FestivalMapOverlayState(tag.getString("OverlayId"));
        state.festivalId = tag.getString("FestivalId");
        state.year = tag.getInt("Year");
        state.season = tag.getInt("Season");
        state.day = tag.getInt("Day");
        state.phase = parsePhase(tag.getString("Phase"));
        state.setCursor(tag.getInt("Cursor"));
        if (tag.contains("RestoreLimit", net.minecraft.nbt.Tag.TAG_INT)) {
            state.restoreLimit = Math.max(0, tag.getInt("RestoreLimit"));
        }
        if (tag.contains("RuntimePatch", net.minecraft.nbt.Tag.TAG_COMPOUND)) {
            CompoundTag raw = tag.getCompound("RuntimePatch");
            state.displacedFloors = tag.getCompound("DisplacedFloors").copy();
            try {
                var patch = FestivalMapPatch.load(raw);
                if (!state.overlayId.equalsIgnoreCase(patch.overlayId())) {
                    throw new IllegalArgumentException("Snapshot belongs to " + patch.overlayId());
                }
                for (String key : state.displacedFloors.getAllKeys()) {
                    int index = Integer.parseInt(key);
                    var cover = state.displacedFloors.getCompound(key);
                    SurfaceFloorData.Cover.readRequired(cover);
                    if (index < 0 || index >= patch.entries().size()) {
                        throw new IllegalArgumentException("Unavailable surface floor at entry " + key);
                    }
                }
                state.runtimePatch = patch;
                state.refreshWinterCarpet = tag.getBoolean("RefreshWinterCarpet");
                if ("Town-Christmas".equals(state.overlayId)
                        && (state.phase == FestivalMapOverlayPhase.APPLIED || state.phase == FestivalMapOverlayPhase.APPLYING)
                        && patch.entries().stream().map(FestivalMapPatchEntry::festivalState)
                              .anyMatch(WinterStarSceneryBlock::isRetiredCarpet)) {
                    // Finish the saved visit's undo log before capturing a fresh surface-only template.
                    state.beginRestore();
                    state.refreshWinterCarpet = true;
                }
            } catch (IllegalArgumentException ex) {
                state.unreadablePatch = raw.copy();
                com.stardew.craft.StardewCraft.LOGGER.warn("[FESTIVAL_OVERLAY] Preserving unreadable snapshot for {}: {}",
                    state.overlayId, ex.getMessage());
            }
        }
        return state;
    }

    private static FestivalMapOverlayPhase parsePhase(String value) {
        try {
            return FestivalMapOverlayPhase.valueOf(value);
        } catch (IllegalArgumentException ex) {
            return FestivalMapOverlayPhase.NONE;
        }
    }
}