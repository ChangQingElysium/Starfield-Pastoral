package com.stardew.craft.farm;

import com.mojang.serialization.Codec;
import com.stardew.craft.StardewCraft;
import com.stardew.craft.animal.runtime.LivestockHomes;
import com.stardew.craft.building.runtime.BuildingWorldData;
import com.stardew.craft.block.nature.PastureGrassBlock;
import com.stardew.craft.block.nature.TeaBushBlock;
import com.stardew.craft.block.tree.MushroomTreeSaplingBlock;
import com.stardew.craft.block.tree.WildTreeSaplingBlock;
import com.stardew.craft.block.tree.fruit.FruitTreeBlock;
import com.stardew.craft.block.tree.fruit.FruitTreeSaplingBlock;
import com.stardew.craft.block.utility.GardenPotBlock;
import com.stardew.craft.core.ModDimensions;
import com.stardew.craft.greenhouse.GreenhouseManager;
import com.stardew.craft.interior.InteriorSubspaceManager;
import it.unimi.dsi.fastutil.longs.LongArrayList;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.WeakHashMap;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.function.Consumer;
import net.minecraft.Util;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.FarmBlock;
import net.minecraft.world.level.block.FenceBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.level.chunk.PalettedContainer;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import com.stardew.craft.port.net.neoforged.fml.common.EventBusSubscriber;
import net.minecraftforge.event.level.ChunkEvent;

/** The sparse field objects used by NPC.marriageDuties, including chunks outside player view. */
@EventBusSubscriber(modid = StardewCraft.MODID)
public final class FarmChoreTiles {
    private record Tiles(long[] objects, long[] terrain) {}
    private static final Tiles EMPTY = new Tiles(new long[0], new long[0]);
    private static final Codec<PalettedContainer<BlockState>> STATES = PalettedContainer.codecRW(
            Block.BLOCK_STATE_REGISTRY, BlockState.CODEC, PalettedContainer.Strategy.SECTION_STATES, Blocks.AIR.defaultBlockState());

    // Only the server thread updates this bounded cache. Live chunks always take precedence.
    private static final Map<ServerLevel, LinkedHashMap<ChunkPos, Tiles>> STORED = new WeakHashMap<>();

    enum Kind { OBJECT, TERRAIN }

    public static boolean outdoors(ServerLevel level, FarmInstance farm, BlockPos pos) {
        if (!farm.contains(pos) || SpouseResidence.interiorAt(level, farm, pos) != null
                || GreenhouseManager.isInGreenhouseInterior(level, pos) || InteriorSubspaceManager.isInteriorRegion(level, pos)) return false;
        var buildings = BuildingWorldData.get(level.getServer());
        var id = buildings.occupying(level.dimension().location(), pos);
        var building = id == null ? null : buildings.find(id);
        if (building != null && LivestockHomes.accepts(building) && LivestockHomes.bounds(building).contains(pos)) return false;
        var cave = farm.getFarmLayout().caveClearBox();
        return cave == null || !net.minecraft.world.phys.AABB.of(net.minecraft.world.level.levelgen.structure.BoundingBox.fromCorners(cave.min(), cave.max())).contains(pos.subtract(farm.getOrigin()).getCenter());
    }

    private static boolean terrain(BlockState state) {
        var block = state.getBlock();
        if (block instanceof FruitTreeSaplingBlock || block instanceof TeaBushBlock)
            return state.getValue(BlockStateProperties.DOUBLE_BLOCK_HALF) == DoubleBlockHalf.LOWER;
        return block instanceof FarmBlock && !(block instanceof GardenPotBlock) || block instanceof PastureGrassBlock
                || block instanceof WildTreeSaplingBlock || block instanceof MushroomTreeSaplingBlock || block instanceof FruitTreeBlock;
    }

    /** Terrain features represented by blocks, counted in a loaded map without acquiring chunk tickets. */
    public static int countLoadedTerrain(LevelChunk chunk, java.util.function.Predicate<BlockPos> area) {
        int count = 0;
        var pos = new BlockPos.MutableBlockPos();
        for (int i = 0; i < chunk.getSectionsCount(); i++) {
            var section = chunk.getSection(i);
            if (section.hasOnlyAir() || !section.maybeHas(FarmChoreTiles::terrain)) continue;
            int baseY = chunk.getSectionYFromSectionIndex(i) << 4;
            for (int y = 0; y < 16; y++) {
                for (int z = 0; z < 16; z++) {
                    for (int x = 0; x < 16; x++) {
                        if (terrain(section.getBlockState(x, y, z)) && area.test(pos.set(
                                chunk.getPos().getMinBlockX() + x, baseY + y, chunk.getPos().getMinBlockZ() + z))) count++;
                    }
                }
            }
        }
        return count;
    }

    private static boolean object(BlockState state) {
        return FarmDebrisDailyService.isSpreadSource(state) || state.getBlock() instanceof FenceBlock || state.hasBlockEntity();
    }

    private static class SectionScan {
        final LongArrayList objects = new LongArrayList();
        final LongArrayList terrain = new LongArrayList();

        void add(ChunkPos chunk, int baseY, PalettedContainer<BlockState> states) {
            if (!states.maybeHas(state -> terrain(state) || object(state))) return;
            for (int y = 0; y < 16; y++) {
                for (int z = 0; z < 16; z++) {
                    for (int x = 0; x < 16; x++) {
                        var state = states.get(x, y, z);
                        if (state.isAir()) continue;
                        long pos = BlockPos.asLong(chunk.getMinBlockX() + x, baseY + y, chunk.getMinBlockZ() + z);
                        if (terrain(state)) terrain.add(pos);
                        else if (object(state)) objects.add(pos);
                    }
                }
            }
        }

        Tiles finish() {
            return objects.isEmpty() && terrain.isEmpty() ? EMPTY : new Tiles(objects.toLongArray(), terrain.toLongArray());
        }
    }

    private static Tiles live(LevelChunk chunk) {
        var scan = new SectionScan();
        for (int i = 0; i < chunk.getSectionsCount(); i++) {
            var section = chunk.getSection(i);
            if (!section.hasOnlyAir()) scan.add(chunk.getPos(), chunk.getSectionYFromSectionIndex(i) << 4, section.getStates());
        }
        return scan.finish();
    }

    private static Tiles stored(ChunkPos pos, CompoundTag chunk) {
        var scan = new SectionScan();
        for (var entry : chunk.getList("sections", Tag.TAG_COMPOUND)) {
            var section = (CompoundTag) entry;
            if (section.contains("block_states", Tag.TAG_COMPOUND))
                scan.add(pos, section.getByte("Y") << 4, com.stardew.craft.port.PortDataResults.getOrThrow(STATES.parse(NbtOps.INSTANCE, section.getCompound("block_states"))));
        }
        return scan.finish();
    }

    private static void remember(LinkedHashMap<ChunkPos, Tiles> cache, ChunkPos pos, Tiles tiles) {
        cache.put(pos, tiles);
        if (cache.size() > 4096) com.stardew.craft.port.PortJava.pollFirstEntry(cache);
    }

    @SubscribeEvent
    public static void unload(ChunkEvent.Unload event) {
        if (!(event.getLevel() instanceof ServerLevel level) || level.dimension() != ModDimensions.STARDEW_VALLEY
                || level.getServer().isStopped() || !(event.getChunk() instanceof LevelChunk chunk)) return;
        var pos = chunk.getPos();
        if (!FarmInstanceAllocator.isInFarmInstanceRegion(new BlockPos(pos.getMaxBlockX(),0,pos.getMaxBlockZ()))) return;
        var farms = FarmInstanceRegistry.get(level.getServer());
        if (farms.getOwnerAt(new BlockPos(pos.getMinBlockX(), 0, pos.getMinBlockZ())) == null
                && farms.getOwnerAt(new BlockPos(pos.getMaxBlockX(), 0, pos.getMaxBlockZ())) == null
                && farms.getOwnerAt(new BlockPos(pos.getMinBlockX(), 0, pos.getMaxBlockZ())) == null
                && farms.getOwnerAt(new BlockPos(pos.getMaxBlockX(), 0, pos.getMinBlockZ())) == null) return;
        var cache = STORED.computeIfAbsent(level, unused -> new LinkedHashMap<>(64, .75f, true));
        // The unload callback runs before the new region data is necessarily visible to a reader.
        remember(cache, pos, live(chunk));
    }

    public static int countTerrain(ServerLevel level, FarmInstance farm) {
        return visit(level, farm, Kind.TERRAIN, null);
    }

    static int visit(ServerLevel level, FarmInstance farm, Kind kind, Consumer<BlockPos> visitor) {
        var cache = STORED.computeIfAbsent(level, unused -> new LinkedHashMap<>(64, .75f, true));
        var min = new ChunkPos(farm.getFarmBoundsMin());
        var max = new ChunkPos(farm.getFarmBoundsMax());
        int count = 0;
        for (int x = min.x; x <= max.x; x++) {
            // Prefetch one strip without acquiring tickets. Consume it in coordinate order so
            // the same random draw selects the same object with any mix of live and stored chunks.
            var reads = new LinkedHashMap<ChunkPos, CompletableFuture<Tiles>>();
            for (int z = min.z; z <= max.z; z++) {
                var pos = new ChunkPos(x, z);
                var chunk = level.getChunkSource().getChunkNow(x, z);
                var tiles = chunk == null ? cache.get(pos) : live(chunk);
                if (tiles != null) reads.put(pos, CompletableFuture.completedFuture(tiles));
                else reads.put(pos, level.getChunkSource().chunkMap.read(pos)
                        .thenApplyAsync(raw -> raw.map(tag -> stored(pos, tag)).orElse(EMPTY), Util.backgroundExecutor()));
            }
            for (var entry : reads.entrySet()) {
                var pos = entry.getKey();
                Tiles tiles;
                try {
                    tiles = entry.getValue().join();
                } catch (CompletionException error) {
                    StardewCraft.LOGGER.warn("Reading farm chore tiles through the chunk loader at {}", pos, error);
                    tiles = live(level.getChunk(pos.x, pos.z));
                }
                if (level.getChunkSource().getChunkNow(pos.x, pos.z) == null) remember(cache, pos, tiles);
                for (long packed : kind == Kind.OBJECT ? tiles.objects : tiles.terrain) {
                    var tile = BlockPos.of(packed);
                    if (!outdoors(level, farm, tile)) continue;
                    count++;
                    if (visitor != null) visitor.accept(tile);
                }
            }
        }
        return count;
    }

    private FarmChoreTiles() {}
}
