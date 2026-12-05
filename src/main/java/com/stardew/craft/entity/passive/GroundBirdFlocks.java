package com.stardew.craft.entity.passive;

import com.stardew.craft.StardewCraft;
import com.stardew.craft.api.v1.world.StardewLocation;
import com.stardew.craft.api.v1.world.StardewLocations;
import com.stardew.craft.api.v1.world.StardewRegion;
import com.stardew.craft.block.terrain.TerrainGrassBlock;
import com.stardew.craft.core.ModDimensions;
import com.stardew.craft.cutscene.server.ServerCutsceneTracker;
import com.stardew.craft.entity.ModEntities;
import com.stardew.craft.manager.ArtifactSpotSpawnService;
import com.stardew.craft.time.StardewTimeManager;
import com.stardew.craft.weather.WeatherManager;
import com.stardew.craft.world.WorldRegionRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import com.stardew.craft.port.net.neoforged.fml.common.EventBusSubscriber;
import com.stardew.craft.port.net.neoforged.neoforge.event.tick.LevelTickEvent;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

@EventBusSubscriber(modid = StardewCraft.MODID)
public final class GroundBirdFlocks {
    // TMX layer areas control chance even where the corresponding 3D map is larger.
    private static final Map<String, Integer> SOURCE_AREAS = Map.of(
            "forest", 120 * 120, "mountain", 135 * 41, "town", 130 * 110,
            "bus_stop", 65 * 30, "backwoods", 50 * 40, "secret_woods", 60 * 32);
    private static final Map<ServerLevel, Map<StardewLocation, Long>> LAST_VISIT = new WeakHashMap<>();

    private GroundBirdFlocks() {}

    enum Opportunity { ENTRY, TEN_MINUTES, NONE }

    static <T> Opportunity visit(Map<T, Long> occupied, T place, long slot) {
        Long last = occupied.put(place, slot);
        if (last == null) return Opportunity.ENTRY;
        return last == slot ? Opportunity.NONE : Opportunity.TEN_MINUTES;
    }

    static double chance(String place) {
        int area = SOURCE_AREAS.getOrDefault(place, 0);
        return area == 0 ? 0 : com.stardew.craft.port.PortJava.clamp(area / 15000.0, .15, .5);
    }

    static Map<StardewLocation, List<ServerPlayer>> occupiedHabitats(ServerLevel world, List<ServerPlayer> players) {
        var occupied = new LinkedHashMap<StardewLocation, List<ServerPlayer>>();
        for (var viewer : players) {
            if (viewer.isSpectator() || !viewer.isAlive()) continue;
            var place = StardewLocations.find(world, viewer.blockPosition()).orElse(null);
            if (place != null && !place.indoor() && place.id().getNamespace().equals(StardewCraft.MODID)
                    && SOURCE_AREAS.containsKey(place.id().getPath())) {
                occupied.computeIfAbsent(place, ignored -> new ArrayList<>()).add(viewer);
            }
        }
        return occupied;
    }

    @SubscribeEvent
    public static void tick(LevelTickEvent.Post event) {
        if (!(event.getLevel() instanceof ServerLevel world) || world.dimension() != ModDimensions.STARDEW_VALLEY
                || world.getGameTime() % 5 != 0) return;
        var clock = StardewTimeManager.get();
        long slot = clock.getAbsoluteDay() * 256L + clock.getCurrentTime() / 10;
        var occupied = occupiedHabitats(world, world.players());
        var previous = LAST_VISIT.computeIfAbsent(world, ignored -> new HashMap<>());
        previous.keySet().retainAll(occupied.keySet());
        for (var entry : occupied.entrySet()) {
            var place = entry.getKey();
            var eventType = visit(previous, place, slot);
            if (eventType == Opportunity.NONE || clock.getHour() >= 15 || clock.getCurrentSeason() == 1
                    || !world.getGameRules().getBoolean(GameRules.RULE_DOMOBSPAWNING)) continue;
            var viewers = entry.getValue();
            var viewer = viewers.stream().filter(p -> !ServerCutsceneTracker.isActive(p.getUUID())
                    && !WeatherManager.isRaining(world, p.blockPosition())).findFirst().orElse(null);
            if (viewer == null) continue;
            var boxes = WorldRegionRegistry.forLocation(place.id()).stream()
                    .flatMap(region -> region.includes().stream()).toList();
            if (boxes.isEmpty()) boxes = List.of(new StardewRegion.Box(place.min(), place.max()));
            var bounds = boxes.stream().map(b -> new AABB(b.min(), b.max().offset(1, 1, 1)))
                    .reduce(AABB::minmax).orElseThrow();
            if (OutdoorHabitat.aboveCritterLimit(world, bounds,
                    pos -> place.equals(StardewLocations.find(world, pos).orElse(null)), clock.getCurrentSeason())) continue;
            var probability = chance(place.id().getPath());
            while (world.random.nextDouble() < probability) {
                int count = 1 + world.random.nextInt(3);
                tryFlock(world, viewer, place, boxes, clock.getCurrentSeason(), count, eventType);
            }
        }
    }

    // Each included 3D region contributes in proportion to its ground area.
    static BlockPos randomColumn(List<StardewRegion.Box> boxes, RandomSource random) {
        long total = 0;
        for (var box : boxes) total += area(box);
        long index = (long) (random.nextDouble() * total);
        for (var box : boxes) {
            long area = area(box);
            if (index < area) {
                int width = box.max().getX() - box.min().getX() + 1;
                return box.min().offset((int) (index % width), 0, (int) (index / width));
            }
            index -= area;
        }
        throw new AssertionError("Column outside habitat");
    }

    private static long area(StardewRegion.Box box) {
        return (box.max().getX() - box.min().getX() + 1L) * (box.max().getZ() - box.min().getZ() + 1);
    }

    static boolean inView(ServerPlayer player, BlockPos center) {
        Vec3 offset = center.getCenter().subtract(player.getEyePosition());
        // The server has no client frustum. Include the clearing's margin and the bird's tracking range.
        int range = ModEntities.GROUND_BIRD.get().clientTrackingRange() * 16;
        return offset.horizontalDistanceSqr() <= (double) range * range
                && offset.dot(player.getLookAngle()) >= -3;
    }

    private static void tryFlock(ServerLevel world, ServerPlayer viewer, StardewLocation place,
                                 List<StardewRegion.Box> boxes, int season, int count, Opportunity eventType) {
        for (int attempt = 0; attempt < 5; attempt++) {
            var column = randomColumn(boxes, world.random);
            int x = column.getX(), z = column.getZ();
            if (!world.hasChunksAt(x - 2, z - 2, x + 2, z + 2) || !world.isPositionEntityTicking(column)) continue;
            var center = ArtifactSpotSpawnService.surfaceMarker(world, x, z);
            if (WeatherManager.isRaining(world, center)
                    || world.getNearestPlayer(center.getX()+.5, center.getY(), center.getZ()+.5, 6, false) != null
                    || eventType == Opportunity.TEN_MINUTES && world.players().stream().anyMatch(p -> inView(p, center))) continue;
            if (!world.getEntitiesOfClass(GroundBirdEntity.class, new AABB(center).inflate(2, 1, 2)).isEmpty()) continue;
            var cells = new ArrayList<BlockPos>(25);
            for (int dx = -2; dx <= 2; dx++) {
                for (int dz = -2; dz <= 2; dz++) {
                    var feet = center.offset(dx, 0, dz);
                    var ground = world.getBlockState(feet.below());
                    if (!(ground.is(BlockTags.DIRT) || ground.getBlock() instanceof TerrainGrassBlock)
                            || !world.isEmptyBlock(feet) || !world.isEmptyBlock(feet.above())
                            || !place.equals(StardewLocations.find(world, feet).orElse(null))) continue;
                    cells.add(feet);
                }
            }
            if (cells.size() != 25) continue;
            var variant = GroundBirdEntity.Variant.forFarm(world, viewer, season);
            for (int i = 0; i < count; i++) {
                var bird = ModEntities.GROUND_BIRD.get().create(world);
                if (bird == null) return;
                bird.setVariant(variant);
                var cell = cells.remove(world.random.nextInt(cells.size()));
                bird.moveTo(cell.getX()+.5, cell.getY(), cell.getZ()+.5, world.random.nextFloat()*360, 0);
                world.addFreshEntity(bird);
            }
            return;
        }
    }
}
