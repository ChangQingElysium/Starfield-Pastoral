package com.stardew.craft.dimension;

import com.mojang.serialization.Codec;
import com.stardew.craft.gingerisland.IslandInstanceSlots;
import java.io.*;
import java.util.*;
import java.util.concurrent.CompletableFuture;
import java.util.zip.InflaterInputStream;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.*;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.NoiseColumn;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.*;
import net.minecraft.world.level.levelgen.*;
import net.minecraft.world.level.levelgen.blending.Blender;
import net.minecraft.world.level.levelgen.flat.FlatLevelGeneratorSettings;

/** Generate each requested chunk from the same verified initial region used by the mainland installer. */
public final class IslandTemplateTerrain extends FlatLevelSource {
    public static final Codec<IslandTemplateTerrain> CODEC=FlatLevelGeneratorSettings.CODEC
            .fieldOf("settings").xmap(IslandTemplateTerrain::new,IslandTemplateTerrain::settings).codec();
    private final com.stardew.craft.gingerisland.CalderaTerrain summit;

    public IslandTemplateTerrain(FlatLevelGeneratorSettings settings) {
        super(settings);
        summit = new com.stardew.craft.gingerisland.CalderaTerrain(settings, true);
    }
    @Override protected Codec<? extends ChunkGenerator> codec() { return CODEC; }

    private static final class Template {
        private static byte[] region;
        private static final Map<ChunkPos, Blueprint> cache = new LinkedHashMap<>(32, .75f, true);
        private static byte[] load() {
            try (var input=Objects.requireNonNull(Template.class.getResourceAsStream("/pregen/stardew_valley/region/r.0.3.mca"))) {
                return StardewValleyPrebuiltRegionInstaller.initialIsland(input.readAllBytes());
            } catch (Exception failure) { throw new IllegalStateException("Reading initial Ginger Island region",failure); }
        }
        static synchronized Blueprint at(BlockPos world) {
            BlockPos local = IslandInstanceSlots.local(world);
            var pos = new ChunkPos(local);
            if (pos.x < 3 || pos.x > 20 || pos.z < 109 || pos.z > 122) return null;
            if (cache.containsKey(pos)) return cache.get(pos);
            if (region == null) region = load();
            var tag = chunk(pos.x, pos.z);
            var result = tag == null ? null : new Blueprint(tag);
            cache.put(pos, result);
            if (cache.size() > 32) cache.remove(cache.keySet().iterator().next());
            return result;
        }
        private static CompoundTag chunk(int x,int z) {
            int index=4*((x&31)+32*(z&31));
            int offset=((region[index]&255)<<16 | (region[index+1]&255)<<8 | region[index+2]&255)*4096;
            if (offset==0) return null;
            int length=java.nio.ByteBuffer.wrap(region,offset,4).getInt();
            if (region[offset+4]!=2 || length<2 || offset+4+length>region.length)
                throw new IllegalStateException("Invalid island chunk header");
            try (var in=new DataInputStream(new InflaterInputStream(new ByteArrayInputStream(region,offset+5,length-1)))) {
                var tag=NbtIo.read(in,new NbtAccounter(32L<<20));
                if (tag.getInt("xPos")!=x || tag.getInt("zPos")!=z) throw new IOException("Island chunk position mismatch");
                return tag;
            } catch (IOException failure) { throw new IllegalStateException("Reading island chunk "+x+","+z,failure); }
        }
    }

    /** Only the unbuilt ocean outside the authored coastline is backed by flat-generator rock. */
    public boolean isOceanSubstrate(net.minecraft.server.level.ServerLevel level, BlockPos pos, BlockState state) {
        int layer = pos.getY() - level.getMinBuildHeight();
        var layers = settings().getLayers();
        return layer >= 0 && layer < layers.size() && layers.get(layer) == state
                && state.is(Blocks.STONE) && Template.at(pos) == null;
    }

    private record Section(int bottom, BlockState[] palette, int bits, long[] words) {
        BlockState state(int cell) {
            if (palette.length == 1) return palette[0];
            int perWord = 64 / bits;
            int index = (int) (words[cell / perWord] >>> (bits * (cell % perWord))) & ((1 << bits) - 1);
            return palette[index];
        }
    }

    private static final class Blueprint {
        final List<Section> sections = new ArrayList<>();
        final ListTag entities;

        Blueprint(CompoundTag tag) {
            entities = tag.getList("block_entities", Tag.TAG_COMPOUND);
            for (var raw : tag.getList("sections", Tag.TAG_COMPOUND)) {
                var section = (CompoundTag) raw;
                var states = section.getCompound("block_states");
                var palette = states.getList("palette", Tag.TAG_COMPOUND);
                if (palette.isEmpty()) continue;
                var decoded = new BlockState[palette.size()];
                for (int i = 0; i < decoded.length; i++)
                    decoded[i] = NbtUtils.readBlockState(BuiltInRegistries.BLOCK.asLookup(), palette.getCompound(i));
                if (decoded.length == 1 && decoded[0].isAir()) continue;
                int bits = Math.max(4, 32 - Integer.numberOfLeadingZeros(decoded.length - 1));
                sections.add(new Section(section.getByte("Y") * 16, decoded, bits, states.getLongArray("data")));
            }
        }
    }

    @Override public CompletableFuture<ChunkAccess> fillFromNoise(java.util.concurrent.Executor executor, Blender blender, RandomState random, StructureManager structures, ChunkAccess chunk) {
        var origin = chunk.getPos().getWorldPosition();
        if (IslandInstanceSlots.summitTerrain(origin))
            return summit.fillAt(chunk, IslandInstanceSlots.summitOffset(origin));
        var blueprint = Template.at(origin);
        if (blueprint == null) return super.fillFromNoise(executor, blender, random, structures, chunk);
        var cursor = new BlockPos.MutableBlockPos();
        for (var section : blueprint.sections) {
            for (int i = 0; i < 4096; i++) {
                var state = section.state(i);
                if (state.isAir()) continue;
                cursor.set(origin.getX() + (i & 15), section.bottom + (i >> 8), origin.getZ() + ((i >> 4) & 15));
                chunk.setBlockState(cursor, state, false);
            }
        }
        var delta = origin.subtract(IslandInstanceSlots.local(origin));
        for (var raw : blueprint.entities) {
            var tag = ((CompoundTag) raw).copy();
            tag.putInt("x", tag.getInt("x") + delta.getX());
            tag.putInt("z", tag.getInt("z") + delta.getZ());
            tag.remove("keepPacked");
            chunk.setBlockEntityNbt(tag);
        }
        Heightmap.primeHeightmaps(chunk, EnumSet.of(Heightmap.Types.WORLD_SURFACE_WG, Heightmap.Types.OCEAN_FLOOR_WG));
        return CompletableFuture.completedFuture(chunk);
    }

    @Override public void applyBiomeDecoration(WorldGenLevel world, ChunkAccess chunk, StructureManager structures) {
        // Flat ocean water is installed as a biome feature. It must not flood the authored underground rooms.
        if (!IslandInstanceSlots.summitTerrain(chunk.getPos().getWorldPosition()) && Template.at(chunk.getPos().getWorldPosition()) == null) super.applyBiomeDecoration(world, chunk, structures);
    }

    @Override public NoiseColumn getBaseColumn(int x, int z, LevelHeightAccessor level, RandomState random) {
        var at = new BlockPos(x, 0, z);
        if (IslandInstanceSlots.summitTerrain(at)) {
            var local = at.subtract(IslandInstanceSlots.summitOffset(at));
            return summit.getBaseColumn(local.getX(), local.getZ(), level, random);
        }
        var blueprint = Template.at(at);
        if (blueprint == null) return super.getBaseColumn(x, z, level, random);
        var states = new BlockState[level.getHeight()];
        Arrays.fill(states, Blocks.AIR.defaultBlockState());
        int horizontal = (z & 15) * 16 + (x & 15);
        for (var section : blueprint.sections) {
            for (int y = 0; y < 16; y++) {
                int index = section.bottom + y - level.getMinBuildHeight();
                if (index >= 0 && index < states.length) states[index] = section.state(horizontal + y * 256);
            }
        }
        return new NoiseColumn(level.getMinBuildHeight(), states);
    }

    @Override public int getBaseHeight(int x, int z, Heightmap.Types type, LevelHeightAccessor level, RandomState random) {
        var at = new BlockPos(x, 0, z);
        if (IslandInstanceSlots.summitTerrain(at)) {
            var local = at.subtract(IslandInstanceSlots.summitOffset(at));
            return summit.getBaseHeight(local.getX(), local.getZ(), type, level, random);
        }
        if (Template.at(at) == null) return super.getBaseHeight(x, z, type, level, random);
        var column = getBaseColumn(x, z, level, random);
        for (int y = level.getMaxBuildHeight() - 1; y >= level.getMinBuildHeight(); y--)
            if (type.isOpaque().test(column.getBlock(y))) return y + 1;
        return level.getMinBuildHeight();
    }
}
