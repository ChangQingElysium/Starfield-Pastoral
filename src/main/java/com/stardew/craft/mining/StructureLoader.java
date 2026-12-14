package com.stardew.craft.mining;

import com.stardew.craft.block.decor.DesertPrizeFurniture;
import com.stardew.craft.block.decor.MapDecorStaticBlock;

import com.stardew.craft.StardewCraft;
import com.stardew.craft.world.StructureLighting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderGetter;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.EmptyBlockGetter;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.Property;
import net.minecraft.core.Vec3i;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;

import java.io.InputStream;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

/**
 * NBT 结构加载器 - 使用原版结构系统
 */
@SuppressWarnings("null")
public final class StructureLoader {
    private static final int SCHEMATIC_BULK_FLAGS = Block.UPDATE_CLIENTS
        | Block.UPDATE_KNOWN_SHAPE
        | Block.UPDATE_SUPPRESS_DROPS;

    private StructureLoader() {}

    /**
     * Loads a namespaced structure resource from
     * {@code data/<namespace>/structures/<path>}.
     */
    public static boolean loadAndPlaceWithResult(
            ServerLevel level,
            ResourceLocation structureId,
            BlockPos pos
    ) {
        return loadAndPlaceResource(level, structureId, pos, false);
    }

    /**
     * Farm-only bulk path. It avoids per-block client notifications while no
     * player is present. Authored schematic block states are kept unchanged.
     */
    public static boolean loadAndPlaceFarmSchematicWithResult(
            ServerLevel level,
            ResourceLocation structureId,
            BlockPos pos
    ) {
        return loadAndPlaceResource(level, structureId, pos, true);
    }

    private static boolean loadAndPlaceResource(
            ServerLevel level,
            ResourceLocation structureId,
            BlockPos pos,
            boolean farmBulk
    ) {
        ResourceLocation resourceId =
                new ResourceLocation(
                        structureId.getNamespace(),
                        "structures/" + structureId.getPath());
        var resource = level.getServer().getResourceManager()
                .getResource(resourceId);
        if (resource.isPresent()) {
            try (InputStream stream = resource.get().open()) {
                return loadAndPlaceFromStream(
                        level, stream,
                        "data/" + resourceId.getNamespace()
                                + "/" + resourceId.getPath(),
                        pos,
                        farmBulk);
            } catch (Exception exception) {
                StardewCraft.LOGGER.error(
                        "Failed to open structure resource {}: {}",
                        resourceId,
                        exception.getMessage(),
                        exception);
                return false;
            }
        }
        // Compatibility fallback for callers whose resource was historically
        // exposed only through the mod class path.
        if (farmBulk) {
            StardewCraft.LOGGER.error(
                    "Farm schematic resource not found: {}", resourceId);
            return false;
        }
        return loadAndPlaceWithResult(level,
                "data/" + structureId.getNamespace()
                        + "/structures/" + structureId.getPath(), pos);
    }

    @SuppressWarnings("null")
    public static boolean loadAndPlaceWithResult(ServerLevel level, String structurePath, BlockPos pos) {
        try (InputStream stream = StructureLoader.class.getClassLoader()
                .getResourceAsStream(structurePath)) {
            if (stream == null) {
                StardewCraft.LOGGER.error("Structure file not found: {}", structurePath);
                return false;
            }
            return loadAndPlaceFromStream(
                    level, stream, structurePath, pos, false);
        } catch (Exception e) {
            StardewCraft.LOGGER.error("Failed to load/place structure {}: {}", structurePath, e.getMessage(), e);
            return false;
        }
    }

    private static boolean loadAndPlaceFromStream(
            ServerLevel level,
            InputStream stream,
            String structurePath,
            BlockPos pos,
            boolean farmBulk
    ) {
        if (structurePath.toLowerCase(Locale.ROOT)
                .endsWith(".schem")) {
            return loadAndPlaceSchematic(
                    level, stream, structurePath, pos, farmBulk);
        }
        try {
            CompoundTag nbt = com.stardew.craft.port.PortNbtIo.readCompressed(
                    stream, NbtAccounter.UNLIMITED);
            StructureTemplate template = new StructureTemplate();
            template.load(
                    level.holderLookup(
                            net.minecraft.core.registries.Registries.BLOCK),
                    nbt);
            Vec3i size = template.getSize();
            ensureChunksLoaded(
                    level, pos,
                    Math.max(1, size.getX()),
                    Math.max(1, size.getZ()));
            StructurePlaceSettings settings =
                    new StructurePlaceSettings()
                            .setIgnoreEntities(false);
            template.placeInWorld(
                    level, pos, pos, settings, level.random, 3);
            publishLighting(level, pos, size.getX(), size.getZ());
            StardewCraft.LOGGER.info(
                    "Successfully placed structure {} at {}",
                    structurePath, pos);
            return true;
        } catch (Exception exception) {
            StardewCraft.LOGGER.error(
                    "Failed to load/place structure {}: {}",
                    structurePath,
                    exception.getMessage(),
                    exception);
            return false;
        }
    }

    /**
     * 从 resources 加载并放置 NBT 结构文件
     * 
     * @param level 服务端世界
     * @param structurePath 结构文件路径（相对于 resources，如 "data/stardewcraft/structures/mine_entrance.nbt"）
     * @param pos 放置位置（结构的左下角）
     */
    @SuppressWarnings("null")
    public static void loadAndPlace(ServerLevel level, String structurePath, BlockPos pos) {
        loadAndPlaceWithResult(level, structurePath, pos);
    }

    @SuppressWarnings("null")
    private static boolean loadAndPlaceSchematic(ServerLevel level, String structurePath, BlockPos origin) {
        try (InputStream stream = StructureLoader.class.getClassLoader().getResourceAsStream(structurePath)) {
            if (stream == null) {
                StardewCraft.LOGGER.error("Schematic file not found: {}", structurePath);
                return false;
            }

            return loadAndPlaceSchematic(
                    level, stream, structurePath, origin, false);
        } catch (Exception e) {
            StardewCraft.LOGGER.error("Failed to load/place schematic {}: {}", structurePath, e.getMessage(), e);
            return false;
        }
    }

    private static boolean loadAndPlaceSchematic(
            ServerLevel level,
            InputStream stream,
            String structurePath,
            BlockPos origin,
            boolean farmBulk
    ) {
        try {
            CompoundTag root = com.stardew.craft.port.PortNbtIo.readCompressed(stream, NbtAccounter.UNLIMITED);
            CompoundTag schematic = root;
            if ((readDimension(root, "Width") == 0 || readDimension(root, "Height") == 0 || readDimension(root, "Length") == 0)
                && root.contains("Schematic", Tag.TAG_COMPOUND)) {
                schematic = root.getCompound("Schematic");
            }

            int width = readDimension(schematic, "Width");
            int height = readDimension(schematic, "Height");
            int length = readDimension(schematic, "Length");
            if (width <= 0 || height <= 0 || length <= 0) {
                StardewCraft.LOGGER.error("Invalid schematic size for {}: {}x{}x{}, rootKeys={}, schematicKeys={}",
                    structurePath, width, height, length, root.getAllKeys(), schematic.getAllKeys());
                return false;
            }

            CompoundTag paletteTag = schematic.getCompound("Palette");
            byte[] blockDataRaw = schematic.getByteArray("BlockData");

            if ((paletteTag.isEmpty() || blockDataRaw.length == 0) && schematic.contains("Blocks", Tag.TAG_COMPOUND)) {
                CompoundTag blocksTag = schematic.getCompound("Blocks");
                if (paletteTag.isEmpty()) {
                    paletteTag = blocksTag.getCompound("Palette");
                }
                if (blockDataRaw.length == 0) {
                    blockDataRaw = blocksTag.getByteArray("Data");
                }
            }

            if (paletteTag.isEmpty()) {
                StardewCraft.LOGGER.error("Schematic {} has empty palette, keys={}", structurePath, schematic.getAllKeys());
                return false;
            }

            int paletteMax = Math.max(1, schematic.getInt("PaletteMax"));
            BlockState[] paletteStates = new BlockState[Math.max(paletteMax, paletteTag.size()) + 1];
            boolean[] variedTerrain = new boolean[paletteStates.length];
            boolean[] fullBlocks = new boolean[paletteStates.length];
            for (String stateString : paletteTag.getAllKeys()) {
                int paletteId = paletteTag.getInt(stateString);
                if (paletteId < 0 || paletteId >= paletteStates.length) {
                    continue;
                }
                paletteStates[paletteId] = parseBlockState(stateString);
                variedTerrain[paletteId] = !stateString.contains("variant=");
                fullBlocks[paletteId] = isFullSchematicBlock(
                        paletteStates[paletteId]);
            }

            int expected = width * height * length;
            int[] blockIndices = decodeVarIntArray(blockDataRaw, expected);
            if (blockIndices.length < expected) {
                StardewCraft.LOGGER.error("Schematic {} block data too short: {} < {}", structurePath, blockIndices.length, expected);
                return false;
            }

            ensureChunksLoaded(level, origin, width, length);
            LoadedChunkGrid chunkGrid = farmBulk
                    ? loadedChunkGrid(level, origin, width, length)
                    : null;
            placeSchematicBlocks(
                    level, origin, width, height, length, paletteStates,
                    blockIndices, variedTerrain, fullBlocks, false,
                    chunkGrid);

            applySchematicBlockEntities(level, origin, root, schematic, width, height, length);

            if (!farmBulk) publishLighting(level, origin, width, length);
            StardewCraft.LOGGER.info("Successfully placed schematic {} at {} ({}x{}x{})", structurePath, origin, width, height, length);
            return true;
        } catch (Exception e) {
            StardewCraft.LOGGER.error("Failed to load/place schematic {}: {}", structurePath, e.getMessage(), e);
            return false;
        }
    }

    /** 一个结构单元：相对原点的偏移 + 方块状态。 */
    public record PositionedState(int dx, int dy, int dz, BlockState state) {}

    /** 解析后的结构内容（仅含非空气方块）。 */
    public record StructureBlocks(int width, int height, int length, java.util.List<PositionedState> states) {}

    /**
     * 只读取 vanilla NBT 结构（结构方块导出格式）的方块内容（不放置），用于预制树等需要先拿到
     * 全部方块再自行摆放/登记的场景。返回的偏移以结构自身原点 (0,0,0) 为基准；过滤掉空气。
     *
     * @return 解析结果，失败返回 null
     */
    @SuppressWarnings("null")
    public static StructureBlocks readStructureNbtBlocks(String structurePath) {
        if (structurePath == null) {
            return null;
        }
        try (InputStream stream = StructureLoader.class.getClassLoader().getResourceAsStream(structurePath)) {
            if (stream == null) {
                return null;
            }
            CompoundTag root = com.stardew.craft.port.PortNbtIo.readCompressed(stream, NbtAccounter.UNLIMITED);

            // size: [x, y, z]
            ListTag sizeTag = root.getList("size", Tag.TAG_INT);
            int width = sizeTag.size() > 0 ? sizeTag.getInt(0) : 0;
            int height = sizeTag.size() > 1 ? sizeTag.getInt(1) : 0;
            int length = sizeTag.size() > 2 ? sizeTag.getInt(2) : 0;

            // palette（单调色板）或 palettes（多调色板，取第一个）
            ListTag paletteTag = root.getList("palette", Tag.TAG_COMPOUND);
            if (paletteTag.isEmpty() && root.contains("palettes", Tag.TAG_LIST)) {
                ListTag palettes = root.getList("palettes", Tag.TAG_LIST);
                if (!palettes.isEmpty()) {
                    paletteTag = palettes.getList(0);
                }
            }
            if (paletteTag.isEmpty()) {
                StardewCraft.LOGGER.error("Structure {} has empty palette", structurePath);
                return null;
            }

            HolderGetter<Block> lookup = BuiltInRegistries.BLOCK.asLookup();
            BlockState[] paletteStates = new BlockState[paletteTag.size()];
            for (int i = 0; i < paletteTag.size(); i++) {
                paletteStates[i] = NbtUtils.readBlockState(lookup, paletteTag.getCompound(i));
            }

            ListTag blocks = root.getList("blocks", Tag.TAG_COMPOUND);
            java.util.List<PositionedState> states = new java.util.ArrayList<>(blocks.size());
            int maxX = 0;
            int maxY = 0;
            int maxZ = 0;
            for (int i = 0; i < blocks.size(); i++) {
                CompoundTag b = blocks.getCompound(i);
                int paletteIndex = b.getInt("state");
                if (paletteIndex < 0 || paletteIndex >= paletteStates.length) {
                    continue;
                }
                BlockState state = paletteStates[paletteIndex];
                if (state == null || state.isAir()) {
                    continue;
                }
                ListTag pos = b.getList("pos", Tag.TAG_INT);
                if (pos.size() < 3) {
                    continue;
                }
                int x = pos.getInt(0);
                int y = pos.getInt(1);
                int z = pos.getInt(2);
                maxX = Math.max(maxX, x);
                maxY = Math.max(maxY, y);
                maxZ = Math.max(maxZ, z);
                states.add(new PositionedState(x, y, z, state));
            }
            if (states.isEmpty()) {
                StardewCraft.LOGGER.error("Structure {} has no non-air blocks", structurePath);
                return null;
            }
            if (width <= 0) width = maxX + 1;
            if (height <= 0) height = maxY + 1;
            if (length <= 0) length = maxZ + 1;
            return new StructureBlocks(width, height, length, states);
        } catch (Exception e) {
            StardewCraft.LOGGER.error("Failed to read structure blocks {}: {}", structurePath, e.getMessage(), e);
            return null;
        }
    }

    private static BlockState parseBlockState(String stateString) {
        String blockId = stateString;
        String propsPart = null;

        int bracketStart = stateString.indexOf('[');
        if (bracketStart >= 0 && stateString.endsWith("]")) {
            blockId = stateString.substring(0, bracketStart);
            propsPart = stateString.substring(bracketStart + 1, stateString.length() - 1);
        }

        ResourceLocation id = ResourceLocation.tryParse(blockId);
        if (id == null) {
            return net.minecraft.world.level.block.Blocks.AIR.defaultBlockState();
        }

        Block block = BuiltInRegistries.BLOCK.get(id);
        BlockState state = block.defaultBlockState();
        if (propsPart == null || propsPart.isBlank()) {
            return state;
        }

        Map<String, String> values = new HashMap<>();
        for (String token : propsPart.split(",")) {
            String[] kv = token.split("=", 2);
            if (kv.length == 2) {
                values.put(kv[0].trim(), kv[1].trim());
            }
        }

        for (Property<?> property : state.getProperties()) {
            String value = values.get(property.getName());
            if (value == null) {
                continue;
            }
            state = setPropertySafely(state, property, value);
        }

        // Older schematics identify extensions by their cell index alone.
        if (block instanceof DesertPrizeFurniture && !values.containsKey("part")
                && state.getValue(DesertPrizeFurniture.CELL) > 0) {
            state = state.setValue(MapDecorStaticBlock.PART, MapDecorStaticBlock.Part.EXTENSION);
        }
        return state;
    }

    private static <T extends Comparable<T>> BlockState setPropertySafely(BlockState state, Property<T> property, String value) {
        return property.getValue(value).map(v -> state.setValue(property, v)).orElse(state);
    }

    /** Read a small set of world cells without placing the schematic or loading its chunks. */
    public static Map<BlockPos, BlockState> readSchematicCells(ServerLevel level, ResourceLocation id,
                                                               BlockPos origin, java.util.Set<BlockPos> cells) {
        if (cells.isEmpty()) return Map.of();
        try (var stream = level.getServer().getResourceManager().open(id.withPrefix("structures/"))) {
            var root = com.stardew.craft.port.PortNbtIo.readCompressed(stream, new net.minecraft.nbt.NbtAccounter(64L << 20));
            var schematic = root.contains("Schematic", Tag.TAG_COMPOUND) ? root.getCompound("Schematic") : root;
            int width = readDimension(schematic, "Width");
            int height = readDimension(schematic, "Height");
            int length = readDimension(schematic, "Length");
            var blocks = schematic.contains("Blocks", Tag.TAG_COMPOUND) ? schematic.getCompound("Blocks") : schematic;
            var palette = blocks.getCompound("Palette");
            var bytes = blocks.getByteArray(blocks == schematic ? "BlockData" : "Data");
            var indices = new HashMap<BlockPos, Integer>();
            int end = 0;
            for (var pos : cells) {
                var local = pos.subtract(origin);
                int x = local.getX(), y = local.getY(), z = local.getZ();
                if (x < 0 || x >= width || y < 0 || y >= height || z < 0 || z >= length) continue;
                long index = ((long) y * length + z) * width + x;
                if (index >= bytes.length || index >= (16L << 20)) return Map.of();
                indices.put(pos, (int) index);
                end = Math.max(end, (int) index + 1);
            }
            int[] decoded = decodeVarIntArray(bytes, end);
            if (decoded.length < end) return Map.of();
            var names = new HashMap<Integer, String>();
            for (var name : palette.getAllKeys()) names.put(palette.getInt(name), name);
            var states = new HashMap<String, BlockState>();
            var result = new HashMap<BlockPos, BlockState>();
            indices.forEach((pos, index) -> {
                String name = names.get(decoded[index]);
                if (name == null) return;
                var state = states.computeIfAbsent(name, StructureLoader::parseBlockState);
                result.put(pos, name.contains("variant=") ? state :
                        com.stardew.craft.block.terrain.TerrainWorldUpgrade.varied(state, level.getSeed(), pos));
            });
            return result;
        } catch (java.io.IOException | RuntimeException e) {
            StardewCraft.LOGGER.warn("Could not read original terrain from {}", id, e);
            return Map.of();
        }
    }

    private static int[] decodeVarIntArray(byte[] data, int expectedCount) {
        int[] out = new int[expectedCount];
        int outIndex = 0;
        int byteIndex = 0;

        while (byteIndex < data.length && outIndex < expectedCount) {
            int value = 0;
            int shift = 0;
            while (true) {
                if (byteIndex >= data.length) {
                    return Arrays.copyOf(out, outIndex);
                }
                int current = data[byteIndex++] & 0xFF;
                value |= (current & 0x7F) << shift;
                if ((current & 0x80) == 0) {
                    break;
                }
                shift += 7;
                if (shift > 35) {
                    return Arrays.copyOf(out, outIndex);
                }
            }
            out[outIndex++] = value;
        }

        return outIndex == expectedCount ? out : Arrays.copyOf(out, outIndex);
    }

    /**
     * Places full collision blocks before blocks whose survival or shape depends on neighbours,
     * suppressing neighbour reactions until the entire structure exists. This mirrors vanilla
     * StructureTemplate ordering and prevents wall decorations from seeing a transient unsupported
     * state while their backing wall is still being placed.
     */
    private static void placeSchematicBlocks(ServerLevel level,
                                             BlockPos origin,
                                             int width,
                                             int height,
                                             int length,
                                             BlockState[] paletteStates,
                                             int[] blockIndices,
                                             boolean[] variedTerrain,
                                             boolean[] fullBlocks,
                                             boolean rotateClockwise90,
                                             LoadedChunkGrid chunkGrid) {
        for (int pass = 0; pass < 2; pass++) {
            boolean placeFullBlocks = pass == 0;
            int index = 0;
            for (int y = 0; y < height; y++) {
                for (int z = 0; z < length; z++) {
                    for (int x = 0; x < width; x++) {
                        int paletteIndex = blockIndices[index++];
                        if (paletteIndex < 0 || paletteIndex >= paletteStates.length) {
                            continue;
                        }
                        BlockState state = paletteStates[paletteIndex];
                        if (state == null) {
                            continue;
                        }
                        if (fullBlocks[paletteIndex] != placeFullBlocks) {
                            continue;
                        }

                        BlockPos target;
                        if (rotateClockwise90) {
                            target = origin.offset(length - 1 - z, y, x);
                            state = rotateCW90(state);
                        } else {
                            target = origin.offset(x, y, z);
                        }
                        // Preserve air-clearing semantics for recycled farm slots,
                        // but avoid millions of no-op air writes in fresh void slots.
                        if (state.isAir() && level.isEmptyBlock(target)) {
                            continue;
                        }
                        if (variedTerrain[paletteIndex]) {
                            state = com.stardew.craft.block.terrain.TerrainWorldUpgrade
                                    .varied(state, level.getSeed(), target);
                        }
                        if (chunkGrid != null) {
                            chunkGrid.chunkAt(target).setBlockState(
                                    target, state, false);
                        } else {
                            level.setBlock(
                                    target, state, SCHEMATIC_BULK_FLAGS);
                        }
                    }
                }
            }
        }
        updateSchematicShapes(level, origin, width, height, length,
                paletteStates, blockIndices, fullBlocks, rotateClockwise90);
    }

    private static void publishLighting(ServerLevel level, BlockPos origin, int width, int length) {
        var first = new ChunkPos(origin);
        var last = new ChunkPos(origin.offset(width - 1, 0, length - 1));
        StructureLighting.afterPlacement(level, ChunkPos.rangeClosed(first, last));
    }

    private static boolean isFullSchematicBlock(BlockState state) {
        return !state.getBlock().hasDynamicShape()
            && state.isCollisionShapeFullBlock(EmptyBlockGetter.INSTANCE, BlockPos.ZERO);
    }

    private static void updateSchematicShapes(ServerLevel level,
                                              BlockPos origin,
                                              int width,
                                              int height,
                                              int length,
                                              BlockState[] paletteStates,
                                              int[] blockIndices,
                                              boolean[] fullBlocks,
                                              boolean rotateClockwise90) {
        int index = 0;
        for (int y = 0; y < height; y++) {
            for (int z = 0; z < length; z++) {
                for (int x = 0; x < width; x++) {
                    int paletteIndex = blockIndices[index++];
                    if (paletteIndex < 0 || paletteIndex >= paletteStates.length) {
                        continue;
                    }
                    BlockState schematicState = paletteStates[paletteIndex];
                    if (schematicState == null || schematicState.isAir()
                            || fullBlocks[paletteIndex]) {
                        continue;
                    }

                    BlockPos target = rotateClockwise90
                        ? origin.offset(length - 1 - z, y, x)
                        : origin.offset(x, y, z);
                    BlockState current = level.getBlockState(target);
                    BlockState updated = Block.updateFromNeighbourShapes(current, level, target);
                    if (current != updated) {
                        level.setBlock(target, updated, SCHEMATIC_BULK_FLAGS);
                    }
                    level.blockUpdated(target, updated.getBlock());
                }
            }
        }
    }

    private static int readDimension(CompoundTag tag, String name) {
        if (tag.contains(name, Tag.TAG_SHORT)) {
            return tag.getShort(name) & 0xFFFF;
        }
        if (tag.contains(name, Tag.TAG_INT)) {
            return tag.getInt(name);
        }

        String lower = name.toLowerCase(Locale.ROOT);
        if (tag.contains(lower, Tag.TAG_SHORT)) {
            return tag.getShort(lower) & 0xFFFF;
        }
        if (tag.contains(lower, Tag.TAG_INT)) {
            return tag.getInt(lower);
        }
        return 0;
    }

    private static void applySchematicBlockEntities(ServerLevel level,
                                                    BlockPos origin,
                                                    CompoundTag root,
                                                    CompoundTag schematic,
                                                    int width,
                                                    int height,
                                                    int length) {
        ListTag blockEntities = findBlockEntityList(root, schematic);
        if (blockEntities == null || blockEntities.isEmpty()) {
            return;
        }

        int restored = 0;
        for (int i = 0; i < blockEntities.size(); i++) {
            CompoundTag raw = blockEntities.getCompound(i);
            int[] relative = resolveRelativePos(raw);
            if (relative == null || relative.length < 3) {
                continue;
            }

            int rx = relative[0];
            int ry = relative[1];
            int rz = relative[2];
            if (rx < 0 || ry < 0 || rz < 0 || rx >= width || ry >= height || rz >= length) {
                continue;
            }

            BlockPos worldPos = origin.offset(rx, ry, rz);
            BlockState state = level.getBlockState(worldPos);

            CompoundTag normalized = normalizeSchematicBlockEntity(raw, worldPos);

            if (!normalized.contains("id", Tag.TAG_STRING)) {
                continue;
            }

            BlockEntity blockEntity = BlockEntity.loadStatic(worldPos, state, normalized);
            if (blockEntity == null) {
                continue;
            }

            level.setBlockEntity(blockEntity);
            blockEntity.setChanged();
            restored++;
        }

        StardewCraft.LOGGER.info("Restored {} schematic block entities at {}", restored, origin);
    }

    private static CompoundTag normalizeSchematicBlockEntity(
            CompoundTag raw, BlockPos worldPos) {
        // Sponge v3 stores the actual block-entity payload under Data, with
        // Id/Pos beside it.  Older schematics commonly keep the payload flat.
        CompoundTag normalized = raw.contains("Data", Tag.TAG_COMPOUND)
                ? raw.getCompound("Data").copy()
                : raw.copy();
        if (!normalized.contains("id", Tag.TAG_STRING)) {
            if (raw.contains("Id", Tag.TAG_STRING)) {
                normalized.putString("id", raw.getString("Id"));
            } else if (raw.contains("id", Tag.TAG_STRING)) {
                normalized.putString("id", raw.getString("id"));
            }
        }
        normalized.putInt("x", worldPos.getX());
        normalized.putInt("y", worldPos.getY());
        normalized.putInt("z", worldPos.getZ());
        return normalized;
    }

    private static ListTag findBlockEntityList(CompoundTag root, CompoundTag schematic) {
        if (schematic.contains("BlockEntities", Tag.TAG_LIST)) {
            return schematic.getList("BlockEntities", Tag.TAG_COMPOUND);
        }

        if (schematic.contains("Blocks", Tag.TAG_COMPOUND)) {
            CompoundTag blocksTag = schematic.getCompound("Blocks");
            if (blocksTag.contains("BlockEntities", Tag.TAG_LIST)) {
                return blocksTag.getList("BlockEntities", Tag.TAG_COMPOUND);
            }
        }

        if (root.contains("BlockEntities", Tag.TAG_LIST)) {
            return root.getList("BlockEntities", Tag.TAG_COMPOUND);
        }

        return null;
    }

    private static int[] resolveRelativePos(CompoundTag tag) {
        if (tag.contains("Pos", Tag.TAG_INT_ARRAY)) {
            return tag.getIntArray("Pos");
        }

        if (tag.contains("x", Tag.TAG_INT) && tag.contains("y", Tag.TAG_INT) && tag.contains("z", Tag.TAG_INT)) {
            return new int[] { tag.getInt("x"), tag.getInt("y"), tag.getInt("z") };
        }

        if (tag.contains("X", Tag.TAG_INT) && tag.contains("Y", Tag.TAG_INT) && tag.contains("Z", Tag.TAG_INT)) {
            return new int[] { tag.getInt("X"), tag.getInt("Y"), tag.getInt("Z") };
        }

        return null;
    }

    private static void ensureChunksLoaded(ServerLevel level, BlockPos origin, int sizeX, int sizeZ) {
        int minChunkX = origin.getX() >> 4;
        int minChunkZ = origin.getZ() >> 4;
        int maxChunkX = (origin.getX() + Math.max(0, sizeX - 1)) >> 4;
        int maxChunkZ = (origin.getZ() + Math.max(0, sizeZ - 1)) >> 4;

        for (int chunkX = minChunkX; chunkX <= maxChunkX; chunkX++) {
            for (int chunkZ = minChunkZ; chunkZ <= maxChunkZ; chunkZ++) {
                level.getChunk(chunkX, chunkZ);
            }
        }
    }

    private static LoadedChunkGrid loadedChunkGrid(
            ServerLevel level,
            BlockPos origin,
            int width,
            int length
    ) {
        int minChunkX = origin.getX() >> 4;
        int minChunkZ = origin.getZ() >> 4;
        int maxChunkX = (origin.getX() + width - 1) >> 4;
        int maxChunkZ = (origin.getZ() + length - 1) >> 4;
        int chunksWide = maxChunkX - minChunkX + 1;
        LevelChunk[] chunks = new LevelChunk[
                chunksWide * (maxChunkZ - minChunkZ + 1)];
        for (int chunkZ = minChunkZ; chunkZ <= maxChunkZ; chunkZ++) {
            for (int chunkX = minChunkX; chunkX <= maxChunkX; chunkX++) {
                chunks[(chunkZ - minChunkZ) * chunksWide
                        + chunkX - minChunkX] = level.getChunk(
                                chunkX, chunkZ);
            }
        }
        return new LoadedChunkGrid(
                minChunkX, minChunkZ, chunksWide, chunks);
    }

    private record LoadedChunkGrid(
            int minChunkX,
            int minChunkZ,
            int chunksWide,
            LevelChunk[] chunks
    ) {
        private LevelChunk chunkAt(BlockPos pos) {
            return chunks[((pos.getZ() >> 4) - minChunkZ) * chunksWide
                    + (pos.getX() >> 4) - minChunkX];
        }
    }

    // ═══════════════════════════════════════════════════════════════
    //  顺时针 90° 旋转放置 (俯视视角)
    // ═══════════════════════════════════════════════════════════════

    /**
     * 加载 .schem 文件并以俯视顺时针 90° 旋转放置。
     * <p>
     * 坐标映射：原始 (x, y, z) → (length-1-z, y, x)
     * 旋转后实际占地：宽=oldLength, 深=oldWidth
     * 方块朝向也会旋转（NORTH→EAST, EAST→SOUTH, SOUTH→WEST, WEST→NORTH, axis X↔Z）。
     */
    public static boolean loadAndPlaceCW90(ServerLevel level, String structurePath, BlockPos origin) {
        if (structurePath == null || !structurePath.toLowerCase(Locale.ROOT).endsWith(".schem")) {
            StardewCraft.LOGGER.error("loadAndPlaceCW90 only supports .schem files: {}", structurePath);
            return false;
        }
        try (InputStream stream = StructureLoader.class.getClassLoader().getResourceAsStream(structurePath)) {
            if (stream == null) {
                StardewCraft.LOGGER.error("Schematic file not found: {}", structurePath);
                return false;
            }

            CompoundTag root = com.stardew.craft.port.PortNbtIo.readCompressed(stream, NbtAccounter.UNLIMITED);
            CompoundTag schematic = root;
            if ((readDimension(root, "Width") == 0 || readDimension(root, "Height") == 0 || readDimension(root, "Length") == 0)
                && root.contains("Schematic", Tag.TAG_COMPOUND)) {
                schematic = root.getCompound("Schematic");
            }

            int width  = readDimension(schematic, "Width");
            int height = readDimension(schematic, "Height");
            int length = readDimension(schematic, "Length");
            if (width <= 0 || height <= 0 || length <= 0) {
                StardewCraft.LOGGER.error("Invalid schematic size for {}: {}x{}x{}", structurePath, width, height, length);
                return false;
            }

            CompoundTag paletteTag = schematic.getCompound("Palette");
            byte[] blockDataRaw = schematic.getByteArray("BlockData");
            if ((paletteTag.isEmpty() || blockDataRaw.length == 0) && schematic.contains("Blocks", Tag.TAG_COMPOUND)) {
                CompoundTag blocksTag = schematic.getCompound("Blocks");
                if (paletteTag.isEmpty()) paletteTag = blocksTag.getCompound("Palette");
                if (blockDataRaw.length == 0) blockDataRaw = blocksTag.getByteArray("Data");
            }
            if (paletteTag.isEmpty()) {
                StardewCraft.LOGGER.error("Schematic {} has empty palette", structurePath);
                return false;
            }

            int paletteMax = Math.max(1, schematic.getInt("PaletteMax"));
            BlockState[] paletteStates = new BlockState[Math.max(paletteMax, paletteTag.size()) + 1];
            boolean[] variedTerrain = new boolean[paletteStates.length];
            boolean[] fullBlocks = new boolean[paletteStates.length];
            for (String stateString : paletteTag.getAllKeys()) {
                int paletteId = paletteTag.getInt(stateString);
                if (paletteId >= 0 && paletteId < paletteStates.length) {
                    paletteStates[paletteId] = parseBlockState(stateString);
                    variedTerrain[paletteId] = !stateString.contains("variant=");
                    fullBlocks[paletteId] = isFullSchematicBlock(
                            paletteStates[paletteId]);
                }
            }

            int expected = width * height * length;
            int[] blockIndices = decodeVarIntArray(blockDataRaw, expected);
            if (blockIndices.length < expected) {
                StardewCraft.LOGGER.error("Schematic {} block data too short: {} < {}", structurePath, blockIndices.length, expected);
                return false;
            }

            // 旋转后占地：宽=length, 深=width
            ensureChunksLoaded(level, origin, length, width);

            placeSchematicBlocks(level, origin, width, height, length, paletteStates,
                    blockIndices, variedTerrain, fullBlocks, true, null);

            applySchematicBlockEntitiesCW90(level, origin, root, schematic, width, height, length);

            publishLighting(level, origin, length, width);
            StardewCraft.LOGGER.info("Successfully placed schematic {} at {} rotated CW90 ({}x{}x{} → {}x{}x{})",
                structurePath, origin, width, height, length, length, height, width);
            return true;
        } catch (Exception e) {
            StardewCraft.LOGGER.error("Failed to load/place schematic CW90 {}: {}", structurePath, e.getMessage(), e);
            return false;
        }
    }

    /**
     * 顺时针 90° 旋转方块状态的朝向属性。
     */
    private static BlockState rotateCW90(BlockState state) {
        // HORIZONTAL_FACING / FACING
        if (state.hasProperty(BlockStateProperties.HORIZONTAL_FACING)) {
            state = state.setValue(BlockStateProperties.HORIZONTAL_FACING,
                rotateDirCW90(state.getValue(BlockStateProperties.HORIZONTAL_FACING)));
        } else if (state.hasProperty(BlockStateProperties.FACING)) {
            Direction dir = state.getValue(BlockStateProperties.FACING);
            if (dir.getAxis().isHorizontal()) {
                state = state.setValue(BlockStateProperties.FACING, rotateDirCW90(dir));
            }
        }
        // AXIS
        if (state.hasProperty(BlockStateProperties.AXIS)) {
            Direction.Axis axis = state.getValue(BlockStateProperties.AXIS);
            if (axis == Direction.Axis.X) {
                state = state.setValue(BlockStateProperties.AXIS, Direction.Axis.Z);
            } else if (axis == Direction.Axis.Z) {
                state = state.setValue(BlockStateProperties.AXIS, Direction.Axis.X);
            }
        }
        return state;
    }

    private static Direction rotateDirCW90(Direction dir) {
        return switch (dir) {
            case NORTH -> Direction.EAST;
            case EAST  -> Direction.SOUTH;
            case SOUTH -> Direction.WEST;
            case WEST  -> Direction.NORTH;
            default    -> dir;
        };
    }

    /**
     * 对方块实体也执行 CW90 坐标旋转。
     */
    private static void applySchematicBlockEntitiesCW90(ServerLevel level,
                                                        BlockPos origin,
                                                        CompoundTag root,
                                                        CompoundTag schematic,
                                                        int width,
                                                        int height,
                                                        int length) {
        ListTag blockEntities = findBlockEntityList(root, schematic);
        if (blockEntities == null || blockEntities.isEmpty()) return;

        int restored = 0;
        for (int i = 0; i < blockEntities.size(); i++) {
            CompoundTag raw = blockEntities.getCompound(i);
            int[] relative = resolveRelativePos(raw);
            if (relative == null || relative.length < 3) continue;

            int rx = relative[0], ry = relative[1], rz = relative[2];
            if (rx < 0 || ry < 0 || rz < 0 || rx >= width || ry >= height || rz >= length) continue;

            // CW 90°: (rx,ry,rz) → (length-1-rz, ry, rx)
            int newRx = length - 1 - rz;
            int newRz = rx;
            BlockPos worldPos = origin.offset(newRx, ry, newRz);
            BlockState state = level.getBlockState(worldPos);

            CompoundTag normalized = normalizeSchematicBlockEntity(raw, worldPos);

            if (!normalized.contains("id", Tag.TAG_STRING)) continue;

            BlockEntity blockEntity = BlockEntity.loadStatic(worldPos, state, normalized);
            if (blockEntity == null) continue;

            level.setBlockEntity(blockEntity);
            blockEntity.setChanged();
            restored++;
        }

        StardewCraft.LOGGER.info("Restored {} schematic block entities (CW90) at {}", restored, origin);
    }
}
