package com.stardew.craft.weather.ecology;

import com.mojang.serialization.Codec;
import com.stardew.craft.StardewCraft;
import com.stardew.craft.api.v1.world.StardewLocations;
import com.stardew.craft.block.ModBlocks;
import com.stardew.craft.building.runtime.BuildingProtection;
import com.stardew.craft.farm.FarmDebrisPlacementRules;
import com.stardew.craft.farm.FarmInstance;
import com.stardew.craft.farm.FarmInstanceRegistry;
import com.stardew.craft.time.StardewTimeManager;
import com.stardew.craft.weather.WeatherManager;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.Heightmap;
import com.stardew.craft.port.net.neoforged.neoforge.attachment.AttachmentType;
import com.stardew.craft.port.net.neoforged.neoforge.registries.DeferredHolder;
import com.stardew.craft.port.net.neoforged.neoforge.registries.DeferredRegister;
import com.stardew.craft.port.net.neoforged.neoforge.registries.NeoForgeRegistries;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;

/** The recorded green-rain day travels with its chunk. No tickets, respawns on relog, or farm-wide clears. */
public final class GreenRainVegetation {
    public static final DeferredRegister<AttachmentType<?>> ATTACHMENTS =
            DeferredRegister.create(NeoForgeRegistries.Keys.ATTACHMENT_TYPES, StardewCraft.MODID);
    public static final DeferredHolder<AttachmentType<?>, AttachmentType<Integer>> BLOOM_DAY =
            ATTACHMENTS.register("green_rain_bloom_day", () -> AttachmentType.builder(() -> 0).serialize(Codec.INT).build());
    // GameLocation uses the original map layer area, not the size of the Minecraft bounding box.
    private static final Map<String, Integer> AREAS = Map.of("backwoods", 50 * 40, "bus_stop", 65 * 30,
            "forest", 120 * 120, "mountain", 135 * 41, "railroad", 70 * 62, "secret_woods", 60 * 32);

    private GreenRainVegetation() {}

    private record Site(String id, BlockPos min, BlockPos max, int sourceArea, FarmInstance farm) {
        boolean contains(BlockPos p) {
            return p.getX() >= min.getX() && p.getX() <= max.getX() && p.getZ() >= min.getZ() && p.getZ() <= max.getZ()
                    && p.getY() >= min.getY() && p.getY() <= max.getY() + 1;
        }
    }

    private static List<Site> sites(ServerLevel level) {
        List<Site> result = new ArrayList<>();
        for (var place : StardewLocations.all()) {
            String id = place.id().getPath();
            if (AREAS.containsKey(id) && !place.indoor() && place.dimension().equals(level.dimension().location()))
                result.add(new Site(id, place.min(), place.max(), AREAS.get(id), null));
        }
        for (var farm : FarmInstanceRegistry.get(level.getServer()).getAllFarms()) {
            if (!farm.isInitialized()) continue;
            int area = switch (farm.getFarmType()) {
                case MEADOWLANDS -> 100 * 75;
                case FOUR_CORNERS -> 80 * 80;
                case BEACH -> 110 * 110;
                default -> 80 * 65;
            };
            result.add(new Site("farm", farm.getFarmBoundsMin(), farm.getFarmBoundsMax(), area, farm));
        }
        return result;
    }

    public static void dawn(ServerLevel level, boolean wasGreenRain) {
        boolean raining = "GreenRain".equals(WeatherManager.getCurrentWeather(level));
        if (!raining && !wasGreenRain) return;
        if (raining) GreenRainTreeSites.bloom(level, null);
        var sites = sites(level);
        var seen = new HashSet<Long>();
        for (var site : sites) {
            for (int x = site.min.getX() >> 4; x <= site.max.getX() >> 4; x++) {
                for (int z = site.min.getZ() >> 4; z <= site.max.getZ() >> 4; z++) {
                    if (!seen.add(ChunkPos.asLong(x,z))) continue;
                    var chunk = level.getChunkSource().getChunkNow(x,z);
                    if (chunk != null) {
                        if (raining) com.stardew.craft.tree.prefab.PrefabTreeRegistry.get(level)
                                .recoverMapTrees(level, chunk, StardewTimeManager.get().getAbsoluteDay());
                        reconcile(level, chunk, raining, sites);
                    }
                }
            }
        }
    }

    public static void loaded(ServerLevel level, LevelChunk chunk) {
        boolean raining = "GreenRain".equals(WeatherManager.getCurrentWeather(level));
        if (!raining && !com.stardew.craft.port.PortAttachments.hasData(chunk, BLOOM_DAY)) return;
        if (raining) {
            var registry = com.stardew.craft.tree.prefab.PrefabTreeRegistry.get(level);
            int day = StardewTimeManager.get().getAbsoluteDay();
            for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++) {
                var near = level.getChunkSource().getChunkNow(chunk.getPos().x + dx, chunk.getPos().z + dz);
                if (near != null) registry.recoverMapTrees(level, near, day);
            }
            GreenRainTreeSites.bloom(level, chunk.getPos());
        }
        reconcile(level, chunk, raining, raining ? sites(level) : List.of());
    }

    private static void reconcile(ServerLevel level, LevelChunk chunk, boolean raining, List<Site> sites) {
        int today = StardewTimeManager.get().getAbsoluteDay();
        if (com.stardew.craft.port.PortAttachments.hasData(chunk, BLOOM_DAY)) {
            if (raining && com.stardew.craft.port.PortAttachments.getData(chunk, BLOOM_DAY) == today) return;
            var stale = new ArrayList<BlockPos>();
            chunk.findBlocks(state -> state.is(ModBlocks.GREEN_RAIN_WEEDS.get()) || state.is(ModBlocks.GREEN_RAIN_CLUMP.get()), (pos,state) -> stale.add(pos.immutable()));
            stale.forEach(pos -> level.removeBlock(pos, false));
            com.stardew.craft.port.PortAttachments.removeData(chunk, BLOOM_DAY);
            chunk.setUnsaved(true);
        }
        if (!raining) return;
        ChunkPos cp = chunk.getPos();
        var saplings = new ArrayList<BlockPos>();
        chunk.findBlocks(state -> state.getBlock() instanceof com.stardew.craft.block.tree.WildTreeSaplingBlock
                || state.getBlock() instanceof com.stardew.craft.block.tree.MushroomTreeSaplingBlock,
                (pos, state) -> saplings.add(pos.immutable()));
        for (var pos : saplings) {
            if (sites.stream().anyMatch(site -> site.contains(pos)) && com.stardew.craft.weather.GreenRainTrees.canGrowAt(level, pos))
                com.stardew.craft.manager.TreeGrowthManager.get(level).growInGreenRain(level, pos);
        }
        for (var site : sites) {
            int x0 = Math.max(cp.getMinBlockX(), site.min.getX()), x1 = Math.min(cp.getMaxBlockX(), site.max.getX());
            int z0 = Math.max(cp.getMinBlockZ(), site.min.getZ()), z1 = Math.min(cp.getMaxBlockZ(), site.max.getZ());
            if (x0 > x1 || z0 > z1) continue;
            if (site.farm == null || !site.farm.hasActiveGoldClock()) grow(level, chunk, site, x0, x1, z0, z1, today);
            com.stardew.craft.port.PortAttachments.setData(chunk, BLOOM_DAY, today);
            chunk.setUnsaved(true);
        }
    }

    private static void grow(ServerLevel level, LevelChunk chunk, Site site, int x0, int x1, int z0, int z1, int day) {
        var rand = RandomSource.create(level.getSeed() ^ (0x9e3779b97f4a7c15L * day) ^ (chunk.getPos().toLong() * 0xbf58476d1ce4e5b9L)
                ^ site.min.asLong());
        int width = x1-x0+1, depth = z1-z0+1;
        double fraction = (double)width*depth / ((1+site.max.getX()-site.min.getX())*(1+site.max.getZ()-site.min.getZ()));
        // performGreenRainUpdate: mapArea/16 open-ground attempts and mapArea/8 spread attempts, doubled in rain.
        int seeds = (int)(2*(site.sourceArea/16)*fraction + rand.nextDouble());
        int spreads = (int)(2*(site.sourceArea/8)*fraction + rand.nextDouble());
        var sources = new ArrayList<BlockPos>();
        chunk.findBlocks(s -> s.is(ModBlocks.WILD_WEEDS.get()), (p,s) -> { if (site.contains(p)) sources.add(p.immutable()); });
        for (int i=0; i<seeds; i++) {
            int x=x0+rand.nextInt(width), z=z0+rand.nextInt(depth);
            if (site.id.equals("mountain") && (x-site.min.getX())*135/(site.max.getX()-site.min.getX()+1)>100) continue;
            int y=level.getHeight(Heightmap.Types.WORLD_SURFACE,x,z);
            var p=new BlockPos(x,y,z);
            if (plant(level,site,p,rand,true)) sources.add(p);
        }
        for (int i=0; i<spreads && !sources.isEmpty(); i++) {
            BlockPos old = sources.get(rand.nextInt(sources.size()));
            int offset=rand.nextInt(8);
            if (offset>=4) offset++;
            int x=old.getX()+offset%3-1, z=old.getZ()+offset/3-1;
            if (x<x0 || x>x1 || z<z0 || z>z1) continue;
            var p=new BlockPos(x,level.getHeight(Heightmap.Types.WORLD_SURFACE,x,z),z);
            if (Math.abs(p.getY()-old.getY())<=1 && plant(level,site,p,rand,false)) sources.add(p);
        }
        // Check the original 2x2 footprint within this site's loaded patch.
        int groupAttempts = (int) ((site.sourceArea / 4) * fraction + rand.nextDouble());
        for (int i = 0; i < groupAttempts; i++) {
            int x = x0 + rand.nextInt(width), z = z0 + rand.nextInt(depth);
            if (x == x1 || z == z1) continue;
            var root = new BlockPos(x, level.getHeight(Heightmap.Types.WORLD_SURFACE, x, z) - 1, z);
            if (site.contains(root)) GreenRainClumpBlock.assemble(level, root, rand.nextBoolean());
        }
    }

    private static boolean plant(ServerLevel level, Site site, BlockPos pos, RandomSource random, boolean firstPass) {
        if (!site.contains(pos) || !level.isEmptyBlock(pos) || BuildingProtection.protects(level,pos)) return false;
        if (site.farm != null) {
            if (!FarmDebrisPlacementRules.isBareFarmableGround(level.getBlockState(pos.below()))
                    || !FarmDebrisPlacementRules.isCompletelyOpen(level,pos)) return false;
            if (firstPass && random.nextDouble() < .05) {
                var species = switch (random.nextInt(3)) {
                    case 0 -> com.stardew.craft.tree.WildTrees.OAK;
                    case 1 -> com.stardew.craft.tree.WildTrees.MAPLE;
                    default -> com.stardew.craft.tree.WildTrees.PINE;
                };
                com.stardew.craft.manager.TreeGrowthManager.get(level).plantFarmSeedling(level, pos, species, random.nextInt(3));
                return false;
            }
        } else {
            var place=StardewLocations.find(level.dimension().location(),pos).orElse(null);
            if (place==null || place.indoor() || !site.id.equals(place.id().getPath())) return false;
            var kind=FarmDebrisPlacementRules.groundKind(level.getBlockState(pos.below()));
            if (kind!=FarmDebrisPlacementRules.GroundKind.GRASS && kind!=FarmDebrisPlacementRules.GroundKind.DARK_GRASS) return false;
        }
        return level.setBlock(pos,ModBlocks.GREEN_RAIN_WEEDS.get().defaultBlockState()
                .setValue(GreenRainWeedsBlock.VARIANT,random.nextInt(8)),Block.UPDATE_CLIENTS);
    }
}
