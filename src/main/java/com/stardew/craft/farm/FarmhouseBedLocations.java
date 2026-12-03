package com.stardew.craft.farm;

import com.stardew.craft.block.ModBlocks;
import com.stardew.craft.block.decor.MapDecorStaticBlock;
import com.stardew.craft.block.decor.BedDecorBlock;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Stream;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;

/** FarmHouse.GetBed indexes furniture in insertion order, even when a different bed is closer. */
public final class FarmhouseBedLocations extends SavedData {
    private final Set<BlockPos> beds = new LinkedHashSet<>();

    public static FarmhouseBedLocations forChildren(ServerLevel level) {
        return get(level,"stardew_child_beds");
    }

    public static FarmhouseBedLocations forDoubleBeds(ServerLevel level) {
        return get(level,"stardew_double_beds");
    }

    private static FarmhouseBedLocations get(ServerLevel level, String key) {
        return level.getDataStorage().computeIfAbsent(com.stardew.craft.port.PortSavedData.loader(new com.stardew.craft.port.PortSavedData.Factory<>(FarmhouseBedLocations::new,
                FarmhouseBedLocations::load)), com.stardew.craft.port.PortSavedData.constructor(new com.stardew.craft.port.PortSavedData.Factory<>(FarmhouseBedLocations::new,
                FarmhouseBedLocations::load)), key);
    }

    public void placed(BlockPos pos) {
        if (beds.add(pos.immutable())) setDirty();
    }

    public void removed(BlockPos pos) {
        if (beds.remove(pos)) setDirty();
        for (var room : oldRooms.values()) room.legacyBeds.remove(pos);
    }

    private record Layout(BlockPos origin, int tier, int flags, boolean wingOpen, boolean westFacing) {}
    private static final class OldRoom {
        final Layout layout;
        final Map<ChunkPos,List<BlockPos>> unread = new LinkedHashMap<>();
        final List<BlockPos> legacyBeds = new ArrayList<>();

        OldRoom(Layout layout, ServerLevel level, SpouseResidence home) {
            this.layout = layout;
            FarmhouseInterior.floorLocations(level,home).forEach(pos ->
                    unread.computeIfAbsent(new ChunkPos(pos), ignored -> new ArrayList<>()).add(pos));
        }
    }

    // Transient per-layout survey. Sleeping NPCs validate their support every tick.
    private final Map<UUID,OldRoom> oldRooms = new HashMap<>();

    Stream<BlockPos> doubleBedOrder(ServerLevel level, SpouseResidence home, boolean loadChunks) {
        var homes = FarmhouseUpgrades.get(level.getServer());
        var cabin = home.cabin();
        var layout = new Layout(home.position(0,0,0), cabin==null ? homes.layout(home.id()) : cabin.tier(),
                cabin==null ? homes.renovations(home.id()) : cabin.flags(),
                cabin==null ? homes.interior(home.id())==FarmhouseInterior.OPEN : cabin.open(),
                cabin==null && home.farm().westFacingHouse());
        var room = oldRooms.get(home.id());
        if (room==null || !room.layout.equals(layout)) {
            room = new OldRoom(layout,level,home);
            oldRooms.put(home.id(),room);
        }
        int previousCount=room.legacyBeds.size();
        for (var iter=room.unread.entrySet().iterator(); iter.hasNext();) {
            var entry=iter.next();
            var chunk=entry.getKey();
            if (!loadChunks && !level.hasChunk(chunk.x,chunk.z)) continue;
            for (var pos : entry.getValue()) {
                if (!beds.contains(pos) && isDoubleBedRoot(level,pos)) room.legacyBeds.add(pos);
            }
            iter.remove();
        }
        if (room.legacyBeds.size()!=previousCount) {
            var stock=home.position(20,1,2);
            room.legacyBeds.sort(Comparator.<BlockPos,Boolean>comparing(pos -> !pos.equals(stock)).thenComparing(BlockPos::compareTo));
        }
        return Stream.concat(room.legacyBeds.stream().filter(pos -> !beds.contains(pos)),beds.stream().filter(pos -> home.contains(pos) && home.hasChildFloor(level,pos)));
    }

    public enum BedPresence { PRESENT, ABSENT, UNKNOWN }

    /** Morning dialogue checks for furniture ownership, even if the walking approach is blocked. */
    public BedPresence residentDoubleBed(ServerLevel level, SpouseResidence home) {
        var roots = doubleBedOrder(level,home,false).iterator();
        var room = oldRooms.get(home.id());
        boolean unknown = room.layout.tier() < 0 || !room.unread.isEmpty();
        while (roots.hasNext()) {
            var root = roots.next();
            if (!level.hasChunkAt(root)) unknown = true;
            else if (isDoubleBedRoot(level,root)) return BedPresence.PRESENT;
        }
        return unknown ? BedPresence.UNKNOWN : BedPresence.ABSENT;
    }

    static boolean isDoubleBedRoot(ServerLevel level, BlockPos pos) {
        var state=level.getBlockState(pos);
        return state.getBlock() instanceof BedDecorBlock bed && bed.isDoubleBed()
                && state.getValue(MapDecorStaticBlock.PART)==MapDecorStaticBlock.Part.MAIN;
    }

    public BlockPos pillow(ServerLevel level, SpouseResidence home, int index) {
        if (index < 0) return null;
        for (var foot : beds) {
            if (!home.contains(foot) || !home.hasChildFloor(level, foot)) continue;
            if (index-- > 0) continue;
            if (!level.hasChunkAt(foot)) return null;
            var state = level.getBlockState(foot);
            if (!state.is(ModBlocks.CHILD_BED.get()) || state.getValue(MapDecorStaticBlock.PART) != MapDecorStaticBlock.Part.MAIN) return null;
            var pillow = foot.relative(state.getValue(MapDecorStaticBlock.FACING).getOpposite());
            if (!level.hasChunkAt(pillow)) return null;
            var head = level.getBlockState(pillow);
            return head.is(state.getBlock()) && head.getValue(MapDecorStaticBlock.PART) == MapDecorStaticBlock.Part.EXTENSION
                    && head.getValue(MapDecorStaticBlock.FACING) == state.getValue(MapDecorStaticBlock.FACING) ? pillow : null;
        }
        return null;
    }

    @Override public CompoundTag save(CompoundTag tag) { net.minecraft.core.HolderLookup.Provider registries = com.stardew.craft.port.PortRegistries.lookup();
        tag.putLongArray("Beds", beds.stream().mapToLong(BlockPos::asLong).toArray());
        return tag;
    }

    static FarmhouseBedLocations load(CompoundTag tag, HolderLookup.Provider registries) {
        var data = new FarmhouseBedLocations();
        for (long pos : tag.getLongArray("Beds")) data.beds.add(BlockPos.of(pos));
        return data;
    }
}
