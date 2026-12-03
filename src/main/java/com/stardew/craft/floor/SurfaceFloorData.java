package com.stardew.craft.floor;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Set;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.saveddata.SavedData;
import com.stardew.craft.port.net.neoforged.neoforge.network.PacketDistributor;

/** Dimension-owned surface data; the support block and the space above remain untouched. */
public final class SurfaceFloorData extends SavedData {
    public record Cover(SurfaceFloorType type, int variant) {
        // Unspecified quilt pieces connect freely; the annual layout can also request one of 16 sewn panels.
        public Cover {
            if (type != SurfaceFloorType.EGG_FESTIVAL_QUILT || variant != -1) variant = Math.floorMod(variant, type.isPrizeRug() ? type.atlasCells() : 16);
        }

        public CompoundTag save() {
            var tag = new CompoundTag();
            tag.putString("Type", type.id);
            tag.putInt("Variant", variant);
            return tag;
        }

        public static Cover readRequired(CompoundTag tag) {
            var type = SurfaceFloorType.byId(tag.getString("Type"));
            int variant = tag.getInt("Variant");
            if (type == null || !tag.contains("Variant", Tag.TAG_INT)
                    || variant < (type == SurfaceFloorType.EGG_FESTIVAL_QUILT ? -1 : 0) || variant >= (type.isPrizeRug() ? type.atlasCells() : 16)) {
                throw new IllegalArgumentException("Invalid saved surface floor " + tag);
            }
            return new Cover(type, variant);
        }
    }
    private static final String ID = "stardew_surface_floors";
    private static final com.stardew.craft.port.PortSavedData.Factory<SurfaceFloorData> FACTORY = new com.stardew.craft.port.PortSavedData.Factory<>(SurfaceFloorData::new, SurfaceFloorData::load);
    private final Map<Long, Map<Long, Cover>> chunks = new HashMap<>();

    private Set<BlockPos> batchChanges;

    /** Publish only the final surface at each touched cell of a multi-cell venue operation. */
    public void batchSync(ServerLevel level, Runnable edit) {
        if (batchChanges != null) {
            edit.run();
            return;
        }
        var changed = new HashSet<BlockPos>();
        batchChanges = changed;
        try {
            edit.run();
        } finally {
            batchChanges = null;
            Map<ChunkPos, List<SurfaceFloorPacket.Entry>> byChunk = new HashMap<>();
            for (var pos : changed) {
                byChunk.computeIfAbsent(new ChunkPos(pos), unused -> new ArrayList<>())
                        .add(SurfaceFloorPacket.Entry.of(pos, at(pos)));
            }
            byChunk.forEach((chunk, entries) -> {
                for (int i = 0; i < entries.size(); i += SurfaceFloorPacket.MAX_ENTRIES) {
                    var packet = new SurfaceFloorPacket(level.dimension().location(), chunk.toLong(), false,
                            entries.subList(i, Math.min(entries.size(), i + SurfaceFloorPacket.MAX_ENTRIES)));
                    PacketDistributor.sendToPlayersTrackingChunk(level, chunk, packet);
                }
            });
        }
    }

    public static SurfaceFloorData get(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(com.stardew.craft.port.PortSavedData.loader(FACTORY), com.stardew.craft.port.PortSavedData.constructor(FACTORY), ID);
    }

    public static void supportChanged(ServerLevel level, BlockPos pos) {
        SurfaceFloorData data = level.getDataStorage().get(com.stardew.craft.port.PortSavedData.loader(FACTORY), ID);
        if (data == null || data.at(pos) == null
                || SurfaceFloorItem.supports(level, pos, level.getBlockState(pos))) return;
        if (level.captureBlockSnapshots) {
            // Placement/tool transactions can roll back; only remove after their final state is known.
            BlockPos stablePos = pos.immutable();
            level.getServer().tell(new net.minecraft.server.TickTask(level.getServer().getTickCount(),
                    () -> supportChanged(level, stablePos)));
        } else {
            data.remove(level, pos, true);
        }
    }

    public int countPaths(ChunkPos chunk, java.util.function.Predicate<BlockPos> area) {
        var covers = chunks.get(chunk.toLong());
        if (covers == null) return 0;
        int count = 0;
        for (var entry : covers.entrySet()) {
            var type = entry.getValue().type();
            if (type.hasItem() && !type.isPrizeRug() && area.test(BlockPos.of(entry.getKey()))) count++;
        }
        return count;
    }

    public Cover at(BlockPos pos) {
        var chunk = chunks.get(ChunkPos.asLong(pos));
        return chunk == null ? null : chunk.get(pos.asLong());
    }

    public boolean place(ServerLevel level, BlockPos pos, SurfaceFloorType type, ServerPlayer player) {
        if (type.isPrizeRug()) return placeRug(level, pos, type, player);
        Cover previous = at(pos);
        if (previous != null && previous.type().isPrizeRug()) return false;
        if (!type.hasItem() || (previous != null && (!previous.type().hasItem() || previous.type() == type))) return false;
        int variant = type == SurfaceFloorType.STEPPING_STONE_PATH ? level.random.nextInt(16) : 0;
        var cover = new Cover(type, variant);
        chunks.computeIfAbsent(ChunkPos.asLong(pos), key -> new HashMap<>()).put(pos.asLong(), cover);
        setDirty();
        if (previous != null && !player.isCreative()) Block.popResource(level, pos.above(), new ItemStack(previous.type().item()));
        sync(level, pos, cover);
        level.playSound(null, pos, SoundEvents.WOOD_PLACE, SoundSource.BLOCKS, .7f, 1.15f);
        return true;
    }

    private boolean placeRug(ServerLevel level, BlockPos origin, SurfaceFloorType type, ServerPlayer player) {
        boolean tall = type == SurfaceFloorType.DESERT_RUG && player.getDirection().getAxis() == Direction.Axis.X;
        int width = type == SurfaceFloorType.DESERT_RUG && !tall ? 4 : 3;
        int count = type.atlasCells() == 9 ? 9 : 12;
        for (int i = 0; i < count; i++) {
            var pos = origin.offset(i % width, 0, i / width);
            if (!level.hasChunkAt(pos) || at(pos) != null || !SurfaceFloorItem.mayEdit(player,pos)
                    || !SurfaceFloorItem.supports(level,pos,level.getBlockState(pos))) return false;
        }
        batchSync(level, () -> {
            for (int i = 0; i < count; i++) restore(level, origin.offset(i % width, 0, i / width),
                    new Cover(type, (tall ? 12 : 0) + i));
        });
        level.playSound(null, origin, net.minecraft.sounds.SoundEvents.WOOL_PLACE, SoundSource.BLOCKS, .7f, 1f);
        return true;
    }

    public boolean remove(ServerLevel level, BlockPos pos, boolean drop) {
        Cover rug = at(pos);
        if (rug != null && rug.type().isPrizeRug()) {
            int base = rug.variant() >= 12 ? 12 : 0;
            int width = rug.type() == SurfaceFloorType.DESERT_RUG && base == 0 ? 4 : 3;
            int count = rug.type() == SurfaceFloorType.SANDY_RUG ? 9 : 12;
            int index = rug.variant() - base;
            var origin = pos.offset(-(index % width), 0, -(index / width));
            batchSync(level, () -> {
                for (int i = 0; i < count; i++) {
                    var part = origin.offset(i % width, 0, i / width);
                    if (new Cover(rug.type(), base + i).equals(at(part))) removeCell(level,part,false);
                }
            });
            if (drop) Block.popResource(level,pos.above(),new ItemStack(rug.type().item()));
            return true;
        }
        return removeCell(level,pos,drop);
    }

    private boolean removeCell(ServerLevel level, BlockPos pos, boolean drop) {
        var chunk = chunks.get(ChunkPos.asLong(pos));
        Cover old = chunk == null ? null : chunk.remove(pos.asLong());
        if (old == null) return false;
        if (chunk.isEmpty()) chunks.remove(ChunkPos.asLong(pos));
        setDirty();
        sync(level, pos, null);
        if (drop && old.type().hasItem()) Block.popResource(level, pos.above(), new ItemStack(old.type().item()));
        return true;
    }

    /** Exact transactional replay used when moving a whole building, without drops or random variation. */
    public void restore(ServerLevel level, BlockPos pos, Cover cover) {
        chunks.computeIfAbsent(ChunkPos.asLong(pos), key -> new HashMap<>()).put(pos.asLong(), cover);
        setDirty(); sync(level, pos, cover);
    }

    /** Removes virtual floor covers during an authoritative region deletion without spawning drops. */
    public void removeRegion(BlockPos min, BlockPos max) {
        boolean changed = false;
        for (var chunkEntry : new ArrayList<>(chunks.entrySet())) {
            var covers = chunkEntry.getValue();
            changed |= covers.keySet().removeIf(key -> {
                BlockPos pos = BlockPos.of(key);
                return pos.getX() >= min.getX() && pos.getX() <= max.getX()
                        && pos.getY() >= min.getY() && pos.getY() <= max.getY()
                        && pos.getZ() >= min.getZ() && pos.getZ() <= max.getZ();
            });
            if (covers.isEmpty()) chunks.remove(chunkEntry.getKey());
        }
        if (changed) setDirty();
    }

    private void sync(ServerLevel level, BlockPos pos, Cover cover) {
        if (batchChanges != null) {
            batchChanges.add(pos.immutable());
            return;
        }
        PacketDistributor.sendToPlayersTrackingChunk(level, new ChunkPos(pos),
                new SurfaceFloorPacket(level.dimension().location(), new ChunkPos(pos).toLong(), false,
                        List.of(SurfaceFloorPacket.Entry.of(pos, cover))));
    }

    public void sendChunk(ServerLevel level, ChunkPos pos, ServerPlayer player) {
        var entries = new ArrayList<SurfaceFloorPacket.Entry>();
        var chunk = chunks.get(pos.toLong());
        if (chunk != null) chunk.forEach((key, cover) -> entries.add(SurfaceFloorPacket.Entry.of(BlockPos.of(key), cover)));
        // Bounded batches also handle tall, densely covered chunks without oversize custom packets.
        for (int offset = 0; offset < Math.max(1, entries.size()); offset += SurfaceFloorPacket.MAX_ENTRIES) {
            PacketDistributor.sendToPlayer(player, new SurfaceFloorPacket(level.dimension().location(), pos.toLong(), offset == 0,
                    entries.subList(offset, Math.min(entries.size(), offset + SurfaceFloorPacket.MAX_ENTRIES))));
        }
    }

    @Override public CompoundTag save(CompoundTag tag) { net.minecraft.core.HolderLookup.Provider registries = com.stardew.craft.port.PortRegistries.lookup();
        var list = new ListTag();
        chunks.values().forEach(chunk -> chunk.forEach((pos, cover) -> {
            var entry = cover.save();
            entry.putLong("Pos", pos);
            list.add(entry);
        }));
        tag.put("Floors", list);
        return tag;
    }

    public static SurfaceFloorData load(CompoundTag tag, HolderLookup.Provider registries) {
        var data = new SurfaceFloorData();
        for (Tag raw : tag.getList("Floors", Tag.TAG_COMPOUND)) {
            CompoundTag entry = (CompoundTag) raw;
            SurfaceFloorType type = SurfaceFloorType.byId(entry.getString("Type"));
            if (type == null) continue;
            BlockPos pos = BlockPos.of(entry.getLong("Pos"));
            data.chunks.computeIfAbsent(ChunkPos.asLong(pos), key -> new HashMap<>())
                    .put(pos.asLong(), new Cover(type, entry.getInt("Variant")));
        }
        return data;
    }
}
