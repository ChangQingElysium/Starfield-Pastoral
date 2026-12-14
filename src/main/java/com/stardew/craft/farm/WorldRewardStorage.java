package com.stardew.craft.farm;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import java.util.regex.Pattern;
import net.minecraft.nbt.*;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.chunk.storage.RegionFileVersion;

/** Read-only bootstrap for storage which has never loaded during this server session. */
final class WorldRewardStorage {
    record Place(ResourceKey<Level> level, ChunkPos chunk) {}
    record Held(Place place, StoredWorldRewards items) {}
    final Map<Place, StoredWorldRewards> chunks = new HashMap<>();
    final Map<UUID, Held> entities = new HashMap<>();
    final Map<UUID, StoredWorldRewards> players = new HashMap<>();

    static WorldRewardStorage read(Map<ResourceKey<Level>, Path> levels, Path players) throws IOException {
        var result = new WorldRewardStorage();
        for (var world : levels.entrySet()) {
            for (var area : List.of("region", "entities")) {
                Path directory = world.getValue().resolve(area);
                if (Files.notExists(directory)) continue;
                try (var regions = Files.newDirectoryStream(directory, "r.*.*.mca")) {
                    for (var region : regions) result.region(world.getKey(), area.equals("entities"), region);
                }
            }
        }
        if (Files.exists(players)) try (var files = Files.newDirectoryStream(players, "*.dat")) {
            for (var file : files) {
                String name = file.getFileName().toString();
                UUID player;
                try { player = UUID.fromString(name.substring(0, name.length() - 4)); }
                catch (IllegalArgumentException unrelated) { continue; }
                var nbt = NbtIo.readCompressed(file, NbtAccounter.unlimitedHeap());
                var held = playerItems(nbt);
                if (held.any()) result.players.put(player, held);
            }
        }
        return result;
    }

    static StoredWorldRewards playerItems(CompoundTag tag) {
        var held = new StoredWorldRewards();
        held.stacks(tag.get("Inventory"));
        held.stacks(tag.get("EnderItems"));
        return held;
    }

    private static final Pattern REGION = Pattern.compile("r\\.(-?\\d+)\\.(-?\\d+)\\.mca");
    private static final byte[] STATUE = StoredWorldRewards.ITEM.getBytes(StandardCharsets.US_ASCII);
    private static final byte[] PENDANT = StoredWorldRewards.PENDANT.getBytes(StandardCharsets.US_ASCII);

    private static final byte[] RARECROW = StoredWorldRewards.RARECROW_PREFIX.getBytes(StandardCharsets.US_ASCII);

    private void region(ResourceKey<Level> level, boolean entityFile, Path path) throws IOException {
        var name = REGION.matcher(path.getFileName().toString());
        if (!name.matches()) return;
        int baseX = Integer.parseInt(name.group(1)) * 32;
        int baseZ = Integer.parseInt(name.group(2)) * 32;
        try (var file = new RandomAccessFile(path.toFile(), "r")) {
            if (file.length() == 0) return;
            var offsets = new int[1024];
            for (int i = 0; i < offsets.length; i++) offsets[i] = file.readInt();
            for (int i = 0; i < offsets.length; i++) {
                if (offsets[i] == 0) continue;
                var pos = new ChunkPos(baseX + (i & 31), baseZ + (i >> 5));
                file.seek((long)(offsets[i] >>> 8) * 4096);
                int bytes = file.readInt() - 1;
                int type = file.readUnsignedByte();
                var codec = RegionFileVersion.fromId(type & 127);
                if (bytes < 0 || bytes > (offsets[i] & 255) * 4096 - 5 || codec == null || codec == RegionFileVersion.VERSION_CUSTOM)
                    throw new IOException("Invalid chunk in " + path + " at " + pos);
                byte[] compressed;
                if ((type & 128) != 0) {
                    compressed = Files.readAllBytes(path.resolveSibling("c." + pos.x + "." + pos.z + ".mcc"));
                } else {
                    compressed = new byte[bytes];
                    file.readFully(compressed);
                }
                // Most terrain contains no such item. Skip decoding its (often very large) palettes and heightmaps.
                try (var stream = codec.wrap(new ByteArrayInputStream(compressed))) {
                    if (!mentionsReward(stream)) continue;
                }
                try (var input = new DataInputStream(codec.wrap(new ByteArrayInputStream(compressed)))) {
                    var tag = NbtIo.read(input);
                    var place = new Place(level, pos);
                    if (entityFile) {
                        for (var entity : tag.getList("Entities", Tag.TAG_COMPOUND)) storedEntity(place, (CompoundTag) entity);
                    } else {
                        var held = StoredWorldRewards.chunk(tag);
                        if (held.any()) chunks.put(place, held);
                    }
                }
            }
        }
    }

    private static boolean mentionsReward(InputStream input) throws IOException {
        byte[] buffer = new byte[8192];
        int statue = 0, pendant = 0, rarecrow = 0;
        for (int count; (count = input.read(buffer)) != -1;) {
            for (int i = 0; i < count; i++) {
                byte value = buffer[i];
                statue = value == STATUE[statue] ? statue + 1 : value == STATUE[0] ? 1 : 0;
                pendant = value == PENDANT[pendant] ? pendant + 1 : value == PENDANT[0] ? 1 : 0;
                rarecrow = value == RARECROW[rarecrow] ? rarecrow + 1 : value == RARECROW[0] ? 1 : 0;
                if (statue == STATUE.length || pendant == PENDANT.length || rarecrow == RARECROW.length) return true;
            }
        }
        return false;
    }

    private void storedEntity(Place place, CompoundTag tag) {
        // Passengers move independently once the vehicle is loaded.
        var passengers = tag.getList("Passengers", Tag.TAG_COMPOUND);
        tag.remove("Passengers");
        var held = new StoredWorldRewards();
        held.stacks(tag);
        if (held.rarecrows() != 0) {
            var position = tag.getList("Pos", Tag.TAG_DOUBLE);
            held.locateRarecrows(net.minecraft.core.BlockPos.containing(position.getDouble(0), position.getDouble(1), position.getDouble(2)), held.rarecrows());
        }
        if (held.any() && tag.hasUUID("UUID")) entities.put(tag.getUUID("UUID"), new Held(place, held));
        for (var passenger : passengers) storedEntity(place, (CompoundTag) passenger);
    }
}
