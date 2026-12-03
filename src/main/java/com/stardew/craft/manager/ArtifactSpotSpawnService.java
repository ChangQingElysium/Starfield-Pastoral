package com.stardew.craft.manager;

import com.stardew.craft.StardewCraft;
import com.stardew.craft.api.v1.world.*;
import com.stardew.craft.block.ModBlocks;
import com.stardew.craft.block.nature.SurfaceArtifactSpotBlock;
import com.stardew.craft.core.FarmAreaResolver;
import com.stardew.craft.core.ModDimensions;
import com.stardew.craft.farm.FarmInstanceRegistry;
import com.stardew.craft.time.StardewTimeManager;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import com.stardew.craft.port.net.neoforged.fml.common.EventBusSubscriber;
import net.minecraftforge.event.level.ChunkEvent;
import java.util.*;
import com.stardew.craft.farm.FarmDailyProcessHelper;
import com.stardew.craft.gingerisland.IslandClimate;
import com.stardew.craft.gingerisland.IslandInstanceSlots;
import com.stardew.craft.gingerisland.IslandFarmField;
import com.stardew.craft.gingerisland.IslandWeather;
import com.stardew.craft.gingerisland.SoutheastBeachPassage;

/** Location-level SDV lifecycle. Chunk loading only discovers markers; it never rolls spawns. */
@EventBusSubscriber(modid = StardewCraft.MODID)
public final class ArtifactSpotSpawnService {
    private ArtifactSpotSpawnService() {}
    private static final ResourceLocation OUTDOOR = new ResourceLocation("stardewcraft", "outdoor");
    private static final Map<String, String> LOCATION_NAMES = Map.ofEntries(
            Map.entry("town", "Town"), Map.entry("forest", "Forest"), Map.entry("mountain", "Mountain"),
            Map.entry("bus_stop", "BusStop"), Map.entry("backwoods", "Backwoods"),
            Map.entry("railroad", "Railroad"), Map.entry("beach", "Beach"),
            Map.entry("desert", "Desert"), Map.entry("secret_woods", "Woods"));

    private static final Set<String> ISLAND_OUTDOORS = Set.of("IslandWest", "IslandSouth", "IslandEast",
            "IslandNorth", "IslandSouthEast");

    public static boolean islandOutdoors(String name) {
        return name != null && ISLAND_OUTDOORS.contains(name);
    }

    public static String locationName(net.minecraft.world.level.Level level, BlockPos ground) {
        if (FarmAreaResolver.isInAnyFarm(level, ground)) return "Farm";
        var logical = StardewLocations.find(level, ground);
        if (logical.map(StardewLocation::indoor).orElse(false)) return "Default";
        if (logical.isPresent() && islandOutdoors(logical.get().ledgerId())) return logical.get().ledgerId();
        if (IslandFarmField.soil(level, ground)) return "IslandWest";
        if (level.dimension() == ModDimensions.STARDEW_VALLEY
                && SoutheastBeachPassage.onSoutheastShore(ground)) return "IslandSouthEast";
        String coast = IslandClimate.authoredCoast(level,ground);
        if (!coast.isEmpty()) return coast;
        return StardewRegions.find(level, ground).or(() -> StardewRegions.find(level, ground.above()))
                .map(r -> LOCATION_NAMES.getOrDefault(r.locationId() == null ? r.id().getPath() : r.locationId().getPath(), "Default"))
                .orElse("Default");
    }

    public static boolean isDiggableSurface(BlockState state) {
        // Deliberate project exception: grass is excluded even in winter.
        return state.is(ModBlocks.DIRT.get()) || state.is(ModBlocks.YELLOW_DIRT.get())
                || state.is(ModBlocks.MINE_EARTH_LOOSE_SOIL.get())
                || state.is(Blocks.DIRT) || state.is(Blocks.COARSE_DIRT) || state.is(Blocks.SAND) || state.is(ModBlocks.SAND.get());
    }

    public static boolean canPlace(ServerLevel level, BlockPos marker) {
        return isDiggableSurface(level.getBlockState(marker.below()))
                && level.getBlockState(marker).isAir() && surfaceMarker(level, marker.getX(), marker.getZ()).equals(marker)
                && !StardewLocations.find(level, marker.below()).map(StardewLocation::indoor).orElse(false);
    }

    /** Invisible map boundary ceilings are not scenery; real roofs, foliage and fluids still block spawning. */
    public static BlockPos surfaceMarker(ServerLevel level, int x, int z) {
        var cursor = new BlockPos.MutableBlockPos(x, level.getHeight(Heightmap.Types.WORLD_SURFACE, x, z) - 1, z);
        while (cursor.getY() >= level.getMinBuildHeight()) {
            var state = level.getBlockState(cursor);
            if (!state.isAir() && !state.is(Blocks.BARRIER)) return cursor.above();
            cursor.move(0, -1, 0);
        }
        return cursor.above();
    }

    public static boolean place(ServerLevel level, BlockPos marker, boolean seed) {
        return canPlace(level, marker) && level.setBlock(marker,
                (seed ? ModBlocks.SEED_SPOT : ModBlocks.ARTIFACT_SPOT).get().defaultBlockState(), Block.UPDATE_ALL);
    }

    public static void track(ServerLevel level, BlockPos pos) {
        if (data(level).spots.add(pos.asLong())) data(level).setDirty();
    }

    public static void untrack(ServerLevel level, BlockPos pos) {
        if (data(level).spots.remove(pos.asLong())) data(level).setDirty();
    }

    public static int totalDays() {
        return StardewTimeManager.get().getAbsoluteDay();
    }

    public static int dailyPasses(int day, int totalDays, boolean farm) {
        return 1 + (!farm && day % 7 == 0 ? 2 : 0) + (day == 1 ? 1 : 0) + (totalDays < 4 ? 1 : 0);
    }

    public static boolean maySpawn(int existing, boolean farm, int season) {
        return existing <= (farm ? 0 : 1) || season == 3 && existing <= 4;
    }

    /** Diggable Back cells of the five source TMX maps, excluding blocked or foreground-covered cells. */
    private record SourceGround(int x,int z,List<String> rows) {
        static Map<String,SourceGround> load() {
            var resource = ArtifactSpotSpawnService.class.getResourceAsStream("/data/stardewcraft/island_sites/artifact_ground.json");
            try (var reader = new java.io.InputStreamReader(Objects.requireNonNull(resource),java.nio.charset.StandardCharsets.UTF_8)) {
                var type = new com.google.gson.reflect.TypeToken<Map<String,SourceGround>>() {};
                return Map.copyOf(new com.google.gson.Gson().fromJson(reader,type));
            } catch (java.io.IOException ex) {
                throw new IllegalStateException("Reading island artifact ground",ex);
            }
        }

        BlockPos draw(RandomSource random,BlockPos offset) {
            int column = random.nextInt(com.stardew.craft.port.PortJava.getFirst(rows).length());
            int row = random.nextInt(rows.size());
            return rows.get(row).charAt(column) == '+' ? offset.offset(x+column,0,z+row) : null;
        }
    }

    private static final Map<String,SourceGround> SOURCE_GROUND = SourceGround.load();

    private record Zone(String key, String location, BlockPos min, BlockPos max, StardewRegion region) {
        boolean contains(ServerLevel level, BlockPos ground) {
            return ground.getX() >= min.getX() && ground.getX() <= max.getX()
                    && ground.getY() >= min.getY() - 1 && ground.getY() <= max.getY()
                    && ground.getZ() >= min.getZ() && ground.getZ() <= max.getZ()
                    && (region == null || region.contains(level.dimension().location(), ground)
                        || region.contains(level.dimension().location(), ground.above()))
                    && location.equals(locationName(level, ground));
        }
    }

    private static List<Zone> zones(ServerLevel level) {
        List<Zone> result = new ArrayList<>();
        for (var region : StardewRegions.withTag(OUTDOOR)) {
            if (!region.dimension().equals(level.dimension().location())) continue;
            String location = LOCATION_NAMES.get(region.locationId() == null ? region.id().getPath() : region.locationId().getPath());
            if (location == null) continue;
            BlockPos min = new BlockPos(region.includes().stream().mapToInt(b -> b.min().getX()).min().orElseThrow(),
                    region.includes().stream().mapToInt(b -> b.min().getY()).min().orElseThrow(),
                    region.includes().stream().mapToInt(b -> b.min().getZ()).min().orElseThrow());
            BlockPos max = new BlockPos(region.includes().stream().mapToInt(b -> b.max().getX()).max().orElseThrow(),
                    region.includes().stream().mapToInt(b -> b.max().getY()).max().orElseThrow(),
                    region.includes().stream().mapToInt(b -> b.max().getZ()).max().orElseThrow());
            result.add(new Zone(region.id().toString(), location, min, max, region));
        }
        for (var island : StardewLocations.all()) {
            if (!island.dimension().equals(level.dimension().location()) || island.indoor()
                    || !islandOutdoors(island.ledgerId())) continue;
            if (IslandWeather.host(level, island.min()).isEmpty()) continue;
            result.add(new Zone(island.id().toString(), island.ledgerId(), island.min(), island.max(), null));
        }
        addIslandZones(level,result,BlockPos.ZERO);
        for (var farm : FarmInstanceRegistry.get().getAllFarms()) {
            var min = farm.getFarmBoundsMin();
            result.add(new Zone("farm:" + min.asLong(), "Farm", min, farm.getFarmBoundsMax(), null));
        }
        return result;
    }

    private static void addIslandZones(ServerLevel level,List<Zone> result,BlockPos offset) {
        // The builder map has no logical location file of its own. Limit sampling to surveyed ground.
        addAuthoredIslandZone(level, result, "IslandWest", offset.offset(57, 56, 1838), offset.offset(166, 80, 1947));
        addAuthoredIslandZone(level, result, "IslandSouth", offset.offset(158,56,1874), offset.offset(206,80,1933));
        addAuthoredIslandZone(level, result, "IslandNorth", offset.offset(121,56,1760), offset.offset(207,80,1873));
        addAuthoredIslandZone(level, result, "IslandEast", offset.offset(206,56,1818), offset.offset(257,80,1879));
        addAuthoredIslandZone(level, result, "IslandSouthEast", offset.offset(207, 57, 1880), offset.offset(269, 78, 1929));
    }

    private static void addAuthoredIslandZone(ServerLevel level, List<Zone> zones, String name, BlockPos min, BlockPos max) {
        BlockPos center = BlockPos.containing((min.getX() + max.getX()) / 2, min.getY(), (min.getZ() + max.getZ()) / 2);
        if (IslandWeather.host(level, center).isEmpty()
                || zones.stream().anyMatch(zone -> zone.location.equals(name) && zone.min.getX() <= max.getX()
                && zone.max.getX() >= min.getX() && zone.min.getZ() <= max.getZ() && zone.max.getZ() >= min.getZ())) return;
        String key = "authored:" + name;
        if (level.dimension() == IslandInstanceSlots.DIMENSION) key += ":" + IslandInstanceSlots.translation(level,center).asLong();
        zones.add(new Zone(key, name, min, max, null));
    }

    public static void onNewDay(ServerLevel level, int season) {
        if (!level.dimension().equals(ModDimensions.STARDEW_VALLEY)) return;
        updateZones(level, season, zones(level),false);
    }

    @SubscribeEvent
    public static void onIslandTick(com.stardew.craft.port.net.neoforged.neoforge.event.tick.LevelTickEvent.Post event) {
        if (!(event.getLevel() instanceof ServerLevel level) || level.getGameTime() % 100 != 0
                || level.dimension() != IslandInstanceSlots.DIMENSION && level.dimension() != ModDimensions.STARDEW_VALLEY
                || level.players().isEmpty()) return;
        var offsets = new HashSet<BlockPos>();
        for (var visitor : level.players()) {
            var pos = visitor.blockPosition();
            if (IslandClimate.contains(level.dimension(),pos) && offsets.add(IslandInstanceSlots.translation(level,pos)))
                visitIsland(level,pos);
        }
    }

    /** Visiting a farm also advances it while its owner is offline. No island is loaded for an absent visitor. */
    public static void visitIsland(ServerLevel level,BlockPos pos) {
        if (!IslandClimate.contains(level.dimension(),pos)) return;
        var zones = new ArrayList<Zone>();
        addIslandZones(level,zones,IslandInstanceSlots.translation(level,pos));
        if (level.dimension() == ModDimensions.STARDEW_VALLEY)
            zones.removeIf(zone -> StardewLocations.all().stream().anyMatch(loc -> !loc.indoor()
                    && loc.dimension().equals(level.dimension().location()) && zone.location.equals(loc.ledgerId())
                    && loc.min().getX()<=zone.max.getX() && loc.max().getX()>=zone.min.getX()
                    && loc.min().getZ()<=zone.max.getZ() && loc.max().getZ()>=zone.min.getZ()));
        updateZones(level,IslandClimate.SUMMER,zones,true);
    }

    private static void updateZones(ServerLevel level,int season,List<Zone> zones,boolean visited) {
        var data = data(level);
        int today = totalDays();
        for (Zone zone : zones) {
            if (data.updated.getOrDefault(zone.key, -1) >= today) continue;
            if (islandOutdoors(zone.location)) {
                var center = BlockPos.containing((zone.min.getX() + zone.max.getX()) / 2, zone.min.getY(),
                        (zone.min.getZ() + zone.max.getZ()) / 2);
                var host = IslandWeather.host(level, center)
                        .map(id -> FarmInstanceRegistry.get(level.getServer()).getFarmByInstanceId(id));
                if (host.isEmpty() || !visited && !FarmDailyProcessHelper
                        .shouldProcessFarmForPlayer(level, host.get().getOwnerUUID())) continue;
            }
            int first = islandOutdoors(zone.location) ? data.updated.getOrDefault(zone.key,today - 1) + 1 : today;
            for (int date = first; date <= today && date < first + 3; date++)
                updateZone(level,zone,season,data,date);
        }
    }

    private static void updateZone(ServerLevel level,Zone zone,int season,SpotData data,int date) {
        RandomSource random = RandomSource.create(level.getSeed() + date * 777L + zone.key.hashCode());
        List<StardewRegion.Box> boxes = zone.region == null
                ? List.of(new StardewRegion.Box(zone.min, zone.max)) : zone.region.includes();
        int localSeason = islandOutdoors(zone.location) ? IslandClimate.SUMMER : season;
        int attempts = 0, placed = 0;
        int blockedPasses = 0;
        boolean noGround = false;
        int inspected = 0;
        BlockPos firstPlaced = null;
        var positionRandom = RandomSource.create(level.getSeed() ^ date * 777L ^ zone.key.hashCode() ^ 0x6A09E667F3BCC909L);
        for (int pass = 0; pass < dailyPasses((date - 1) % 28 + 1, date, zone.location.equals("Farm")); pass++) {
            int count = 0;
            for (long packed : List.copyOf(data.spots)) {
                BlockPos marker = BlockPos.of(packed);
                if (!zone.contains(level, marker.below())) continue;
                // Only known markers and random candidates are loaded, never a whole region scan.
                level.getChunk(marker.getX() >> 4, marker.getZ() >> 4);
                if (!(level.getBlockState(marker).getBlock() instanceof SurfaceArtifactSpotBlock)) {
                    untrack(level, marker);
                } else if (!("IslandNorth".equals(zone.location) && com.stardew.craft.gingerisland.NorthExcavation.persistentSpot(marker.subtract(IslandInstanceSlots.translation(level,marker)))) && random.nextDouble() < .15) {
                    level.removeBlock(marker, false);
                } else count++;
            }
            if (!maySpawn(count, zone.location.equals("Farm"), localSeason)) { blockedPasses++; continue; }
            boolean island = islandOutdoors(zone.location);
            var candidates = island ? null : new ArtifactSpotCandidatePool(boxes, positionRandom);
            double chance = 1;
            while (random.nextDouble() < chance) {
                attempts++;
                BlockPos marker;
                if (island) {
                    BlockPos column;
                    if (zone.key.startsWith("authored:")) {
                        column = SOURCE_GROUND.get(zone.location).draw(positionRandom,IslandInstanceSlots.translation(level,zone.min));
                    } else {
                        column = zone.min.offset(positionRandom.nextInt(zone.max.getX()-zone.min.getX()+1),0,
                                positionRandom.nextInt(zone.max.getZ()-zone.min.getZ()+1));
                    }
                    marker = null;
                    if (column != null) {
                        int x = column.getX(), z = column.getZ();
                        level.getChunk(x >> 4, z >> 4);
                        var surface = surfaceMarker(level,x,z);
                        if (zone.contains(level,surface.below()) && canPlace(level,surface)
                                && level.isUnobstructed(null,net.minecraft.world.phys.shapes.Shapes.block().move(x,surface.getY(),z)))
                            marker = surface;
                    }
                    inspected++;
                } else {
                    marker = candidates.next(level, ground -> zone.contains(level, ground));
                    if (marker == null) { noGround = true; break; }
                }
                if (marker != null && place(level, marker, random.nextDouble() < .166)) {
                    placed++;
                    if (firstPlaced == null) firstPlaced = marker;
                }
                chance = chance * .75 + (localSeason == 3 ? .10000000149011612 : 0);
            }
            if (candidates != null) inspected += candidates.inspected();
        }
        data.updated.put(zone.key, date);
        data.setDirty();
        StardewCraft.LOGGER.info("[Artifact spawn] day={} region={} attempts={} placed={} inspected={} no_ground={} blocked_passes={} first={}",
                date, zone.key, attempts, placed, inspected, noGround, blockedPasses,
                firstPlaced == null ? "none" : firstPlaced.toShortString());
    }

    public static void ensureInitialSpawn(ServerLevel level, int season) { onNewDay(level, season); }

    @SubscribeEvent
    public static void onChunkLoad(ChunkEvent.Load event) {
        if (!(event.getLevel() instanceof ServerLevel level) || !(event.getChunk() instanceof LevelChunk chunk)
                || level.dimension()!=ModDimensions.STARDEW_VALLEY && level.dimension()!=IslandInstanceSlots.DIMENSION) return;
        // The callback must not set blocks or ask for heights while the chunk is being loaded.
        int cx = chunk.getPos().x, cz = chunk.getPos().z;
        level.getServer().tell(new net.minecraft.server.TickTask(level.getServer().getTickCount() + 1, () -> {
            var loaded = level.getChunkSource().getChunkNow(cx, cz);
            if (loaded == null) return;
            for (int sectionIndex = 0; sectionIndex < loaded.getSectionsCount(); sectionIndex++) {
                var section = loaded.getSection(sectionIndex);
                if (!section.maybeHas(s -> s.getBlock() instanceof SurfaceArtifactSpotBlock)) continue;
                int bottom = loaded.getSectionYFromSectionIndex(sectionIndex) << 4;
                for (int y = 0; y < 16; y++) for (int x = 0; x < 16; x++) for (int z = 0; z < 16; z++) {
                    var state = section.getBlockState(x, y, z);
                    var pos = new BlockPos((cx << 4) + x, bottom + y, (cz << 4) + z);
                    if (state.getBlock() instanceof SurfaceArtifactSpotBlock) track(level, pos);

                }
            }
        }));
    }

    public static long treasureTotemsUsed(ServerLevel level) { return data(level).totems; }
    public static void recordTreasureTotem(ServerLevel level) { data(level).totems++; data(level).setDirty(); }

    private static SpotData data(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(com.stardew.craft.port.PortSavedData.loader(new com.stardew.craft.port.PortSavedData.Factory<>(SpotData::new,
                (tag, lookup) -> new SpotData(tag))), com.stardew.craft.port.PortSavedData.constructor(new com.stardew.craft.port.PortSavedData.Factory<>(SpotData::new,
                (tag, lookup) -> new SpotData(tag))), "stardewcraft_surface_artifact_spots");
    }

    public static final class SpotData extends SavedData {
        final Set<Long> spots = new LinkedHashSet<>();
        final Map<String, Integer> updated = new HashMap<>();
        long totems;
        public SpotData() {}
        SpotData(CompoundTag tag) {
            for (long pos : tag.getLongArray("Spots")) spots.add(pos);
            var days = tag.getCompound("Days");
            for (String key : days.getAllKeys()) updated.put(key, days.getInt(key));
            totems = tag.getLong("TreasureTotemsUsed");
        }
        @Override
        public CompoundTag save(CompoundTag tag) { net.minecraft.core.HolderLookup.Provider lookup = com.stardew.craft.port.PortRegistries.lookup();
            tag.putLongArray("Spots", spots.stream().mapToLong(Long::longValue).toArray());
            var days = new CompoundTag(); updated.forEach(days::putInt); tag.put("Days", days);
            tag.putLong("TreasureTotemsUsed", totems); return tag;
        }
    }
}
