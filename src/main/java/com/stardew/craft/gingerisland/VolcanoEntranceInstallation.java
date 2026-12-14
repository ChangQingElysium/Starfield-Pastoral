package com.stardew.craft.gingerisland;

import com.stardew.craft.StardewCraft;
import com.stardew.craft.block.ModBlocks;
import java.util.ArrayList;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import net.minecraft.Util;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.TicketType;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/** Validate the buried template first, then install it in short slices on the server thread. */
final class VolcanoEntranceInstallation {
    enum Result { PENDING, READY, FAILED }
    private static final TicketType<ChunkPos> LOAD = TicketType.create("volcano_entrance_placement",
            java.util.Comparator.comparingLong((ChunkPos p) -> p.toLong()), 100);
    private final BlockPos origin;
    private final String template;
    // Checking a visited floor mostly compares existing blocks. Let these
    // cheap comparisons use the same 3 ms slice as first-time placement.
    private final int cellsPerSlice;
    private final CompletableFuture<CompoundTag> source;
    private final ArrayList<Cell> ordinary = new ArrayList<>(), fluids = new ArrayList<>();
    private final java.util.Map<BlockPos,Integer> treasureSeeds = new java.util.LinkedHashMap<>();
    int[] plannedBirths;
    boolean sourceMarks;
    private ListTag blocks;
    private BlockState[] palette, previousPalette;
    private final java.util.Map<BlockPos,BlockState> oldPassages;
    private int checked, placed;
    private static final boolean PROFILE = Boolean.getBoolean("stardewcraft.profileTownDoor");
    private int samples;
    private long peakNanos, totalNanos;

    VolcanoEntranceInstallation(ServerLevel level) {
        this(level, VolcanoPassages.ZERO, "zero", null, null, null, null, null);
    }

    VolcanoEntranceInstallation(ServerLevel level, BlockPos origin, String template, java.util.List<BlockPos> switches,
            String previous, java.util.List<BlockPos> previousSwitches, VolcanoMinerals.Roll minerals, VolcanoMinerals.Roll previousMinerals) {
        this.origin = origin;
        oldPassages = previous == null ? java.util.Map.of() : VolcanoPassageLighting.replacements(previous);
        this.template = template;
        this.cellsPerSlice = previous == null ? 768 : 3072;
        var resources = level.getServer().getResourceManager();
        source = CompletableFuture.supplyAsync(() -> {
            try {
                var next = VolcanoRoomTemplates.readSavedFloor(resources, template, switches);
                VolcanoMinerals.populate(next, VolcanoDailyPieces.plan(template), minerals);
                if (previous == null) return next;
                var old = VolcanoRoomTemplates.readSavedFloor(resources, previous, previousSwitches);
                VolcanoMinerals.populate(old, VolcanoDailyPieces.plan(previous), previousMinerals);
                return VolcanoRoomTemplates.renewal(old, next);
            } catch (java.io.IOException e) {
                throw new CompletionException(e);
            }
        }, Util.ioPool());
    }

    boolean untouched() { return placed == 0; }

    Result advance(ServerLevel level) {
        if (!PROFILE) return advanceSlice(level);
        long start = System.nanoTime();
        var result = advanceSlice(level);
        long elapsed = System.nanoTime() - start;
        samples++;
        totalNanos += elapsed;
        peakNanos = Math.max(peakNanos, elapsed);
        if (result != Result.PENDING) StardewCraft.LOGGER.info(
                "[VOLCANO-ENTRANCE] result={} cells={} ticks={} totalMs={} maxSliceMs={}",
                result, placed, samples, totalNanos / 1e6, peakNanos / 1e6);
        return result;
    }

    private Result advanceSlice(ServerLevel level) {
        if (!source.isDone()) return Result.PENDING;
        if (blocks == null) {
            final CompoundTag root;
            try {
                root = source.join();
            } catch (CompletionException e) {
                StardewCraft.LOGGER.error("Could not read volcano template " + template, e);
                return Result.FAILED;
            }
            plannedBirths = root.contains("VolcanoPopulation") ? root.getIntArray("VolcanoPopulation") : null;
            sourceMarks = root.getBoolean("VolcanoSourceMarks");
            blocks = root.getList("blocks", Tag.TAG_COMPOUND);
            var states = root.getList("palette", Tag.TAG_COMPOUND);
            var before = root.getList("previousPalette",Tag.TAG_COMPOUND);
            if (blocks.isEmpty() || states.isEmpty()) return Result.FAILED;
            palette = new BlockState[states.size()];
            var registry = level.holderLookup(Registries.BLOCK);
            previousPalette = new BlockState[before.size()];
            for (int i = 0; i < before.size(); i++) previousPalette[i] = NbtUtils.readBlockState(registry,before.getCompound(i));
            for (int i = 0; i < palette.length; i++) palette[i] = NbtUtils.readBlockState(registry, states.getCompound(i));
        }
        long deadline = System.nanoTime() + 3_000_000;
        for (int count = 0; count < cellsPerSlice && System.nanoTime() < deadline; count++) {
            if (checked < blocks.size()) {
                var block = blocks.getCompound(checked);
                var xyz = block.getList("pos", Tag.TAG_INT);
                var pos = origin.offset(xyz.getInt(0), xyz.getInt(1), xyz.getInt(2));
                if (!requestChunk(level, pos)) return Result.PENDING;
                var state = palette[block.getInt("state")];
                var cell = new Cell(pos,state,block.contains("nbt") ? block.getCompound("nbt") : null,
                        block.contains("before") ? previousPalette[block.getInt("before")] : null,
                        block.contains("beforeTag") ? block.getCompound("beforeTag") : null);
                if (!canPlace(level, cell)) {
                    StardewCraft.LOGGER.debug("Volcano {} cannot replace {} at {}", template, level.getBlockState(cell.pos), cell.pos);
                    return Result.FAILED;
                }
                (state.getFluidState().isEmpty() ? ordinary : fluids).add(cell);
                if (state.is(ModBlocks.VOLCANO_TREASURE.get()) && !state.getValue(VolcanoTreasureBlock.SUMMIT)) {
                    treasureSeeds.put(pos, cell.tag != null && cell.tag.contains("VolcanoChestSeed") ? cell.tag.getInt("VolcanoChestSeed") : null);
                }
                checked++;
            } else if (placed < blocks.size()) {
                var cell = placed < ordinary.size() ? ordinary.get(placed) : fluids.get(placed - ordinary.size());
                if (!requestChunk(level, cell.pos)) return Result.PENDING;
                if (!canPlace(level, cell)) {
                    StardewCraft.LOGGER.debug("Volcano {} cannot replace {} at {}", template, level.getBlockState(cell.pos), cell.pos);
                    return Result.FAILED;
                }
                boolean changed=level.getBlockState(cell.pos)!=cell.state;
                boolean replaceTag=false;
                if (!changed && cell.tag!=null && cell.beforeTag!=null && !cell.tag.equals(cell.beforeTag)) {
                    var be=level.getBlockEntity(cell.pos);
                    replaceTag=be!=null && be.saveWithId(level.registryAccess()).equals(cell.beforeTag);
                }
                if (changed) {
                    int flags = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE;
                    if (cell.before != null && cell.before.getBlock() instanceof com.stardew.craft.block.decor.MapDecorStaticBlock) {
                        com.stardew.craft.block.decor.MapDecorStaticBlock.replaceStructureCell(level,cell.pos,cell.state,flags);
                    } else level.setBlock(cell.pos,cell.state,flags);
                }
                if ((changed || replaceTag) && cell.tag!=null) {
                    var be=level.getBlockEntity(cell.pos);
                    if (be==null) return Result.FAILED;
                    be.loadWithComponents(cell.tag,level.registryAccess());
                    be.setChanged();
                    level.sendBlockUpdated(cell.pos,cell.state,cell.state,Block.UPDATE_CLIENTS);
                }
                placed++;
            } else return Result.READY;
        }
        return Result.PENDING;
    }

    void prepareTreasures(ServerLevel level, net.minecraft.server.level.ServerPlayer farmer, int floor, int day) {
        for (var entry : treasureSeeds.entrySet()) {
            if (level.getBlockEntity(entry.getKey()) instanceof VolcanoTreasureBlock.Treasure chest) {
                chest.newDay(farmer, floor, day, entry.getValue());
            }
        }
    }

    static boolean requestChunk(ServerLevel level, BlockPos pos) {
        if (level.hasChunkAt(pos)) return true;
        var chunk = new ChunkPos(pos);
        level.getChunkSource().addRegionTicket(LOAD, chunk, 0, chunk);
        return false;
    }

    private boolean canPlace(ServerLevel level, Cell cell) {
        var current = level.getBlockState(cell.pos);
        if (!level.getWorldBorder().isWithinBounds(cell.pos) || level.isOutsideBuildHeight(cell.pos)) return false;
        if (current == cell.state) return true;
        // A previously flooded room still needs to renew from its saved layout.
        if (cell.before != null && current.is(Blocks.WATER)
                && !cell.before.hasBlockEntity() && level.getBlockEntity(cell.pos) == null) return true;
        var waterlogged = net.minecraft.world.level.block.state.properties.BlockStateProperties.WATERLOGGED;
        if (cell.before != null && !cell.before.hasBlockEntity() && current.hasProperty(waterlogged)
                && current.getValue(waterlogged) && current.setValue(waterlogged, false) == cell.before) return true;
        if (cell.before != null && cell.before.is(Blocks.LAVA)
                && (current.is(Blocks.OBSIDIAN) || current.is(Blocks.COBBLESTONE) || current.is(Blocks.STONE))) return true;
        var owned = oldPassages.get(cell.pos.subtract(origin));
        if (owned == current && (level.getBlockEntity(cell.pos) == null
                || level.getBlockEntity(cell.pos) instanceof com.stardew.craft.blockentity.MineLampBlockEntity)) return true;
        if (cell.before != null && cell.before.getBlock() instanceof VolcanoGatePartBlock) {
            int original=cell.before.getValue(VolcanoGatePartBlock.PART);
            if (original==1 && current.isAir()) return true;
            if (current.getBlock()==cell.before.getBlock()) {
                int now=current.getValue(VolcanoGatePartBlock.PART);
                if (original==0 && now==2 || original==3 && VolcanoGatePartBlock.panel(now)) return true;
            }
        }
        if (cell.before!=null && current.getBlock()==cell.before.getBlock()) {
            if (current.getBlock() instanceof VolcanoTreasureBlock && !current.getValue(VolcanoTreasureBlock.SUMMIT)
                    && cell.beforeTag!=null && level.getBlockEntity(cell.pos) instanceof VolcanoTreasureBlock.Treasure) return true;
            if (current.getBlock() instanceof VolcanoFloorSwitchBlock && current.setValue(VolcanoFloorSwitchBlock.PRESSED,false)==cell.before)
                return true;
            if (VolcanoCanisterBlock.managed(level,cell.pos,current)) return true;
        }
        if (cell.before == null) {
            if (current.is(ModBlocks.DIRT.get()) && level.getBlockEntity(cell.pos) == null) return true;
            if (level.getChunkSource().getGenerator() instanceof com.stardew.craft.dimension.IslandTemplateTerrain terrain
                    && current.is(net.minecraft.world.level.block.Blocks.STONE)
                    && VolcanoFloorRooms.at(IslandInstanceSlots.local(cell.pos)) != null
                    && terrain.isOceanSubstrate(level, cell.pos, current) && level.getBlockEntity(cell.pos) == null) return true;
        } else if (current == cell.before) {
            var be = level.getBlockEntity(cell.pos);
            if (be == null && cell.beforeTag == null) return true;
            if (be != null && cell.beforeTag != null) {
                var saved = be.saveWithId(level.registryAccess());
                if (cell.beforeTag.equals(saved)) return true;
            }
        } else if (cell.before.isAir() && current.getBlock() instanceof CooledLavaBlock
                && level.getBlockState(cell.pos.below()).is(net.minecraft.world.level.block.Blocks.LAVA)) return true;
        else if (cell.before.is(ModBlocks.MINE_LAVA_SOIL.get())
                && (current == GingerIslandBlocks.get("ginger_volcano_floor").defaultBlockState()
                    || current == ModBlocks.MINE_LAVA_LOOSE_SOIL.get().defaultBlockState())) return true;
        else if (current.isAir() && (cell.before.getBlock() instanceof com.stardew.craft.block.mine.MineStoneBlock
                || cell.before.getBlock() instanceof com.stardew.craft.block.decor.MapDecorStaticBlock
                || cell.before.is(ModBlocks.LOOSE_DRAGON_TOOTH.get())
                || cell.before.is(ModBlocks.VOLCANO_CAVE_FUNGUS.get())
                || cell.before.is(ModBlocks.FORAGE_MAGMA_CAP.get()))) return true;
        StardewCraft.LOGGER.warn("Volcano entrance retained conflicting block {} at {}", current, cell.pos);
        return false;
    }

    private record Cell(BlockPos pos, BlockState state, CompoundTag tag, BlockState before, CompoundTag beforeTag) {}
}
