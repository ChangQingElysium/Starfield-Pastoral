package com.stardew.craft.entity.passive;

import com.stardew.craft.StardewCraft;
import com.stardew.craft.api.v1.world.StardewRegion;
import com.stardew.craft.farm.FarmChoreTiles;
import com.stardew.craft.floor.SurfaceFloorData;
import java.util.List;
import java.util.function.Predicate;
import net.minecraft.world.level.ChunkPos;
import com.stardew.craft.core.ModDimensions;
import com.stardew.craft.cutscene.server.ServerCutsceneTracker;
import com.stardew.craft.entity.ModEntities;
import com.stardew.craft.time.StardewTimeManager;
import com.stardew.craft.tree.WildTrees;
import com.stardew.craft.tree.prefab.PrefabTreeInstance;
import com.stardew.craft.tree.prefab.PrefabTreeRegistry;
import com.stardew.craft.weather.WeatherManager;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import com.stardew.craft.port.net.neoforged.fml.common.EventBusSubscriber;
import com.stardew.craft.port.net.neoforged.neoforge.event.tick.LevelTickEvent;

@EventBusSubscriber(modid = StardewCraft.MODID)
public final class WoodpeckerHabitat {
    private static final Map<ServerLevel, Set<OutdoorHabitat>> OCCUPIED = new WeakHashMap<>();
    private static final Direction[] SIDES = {Direction.NORTH, Direction.EAST, Direction.SOUTH, Direction.WEST};
    private static final double TREE_OFFSET = 4.69 / 16;
    private static final Set<String> SPECIES = Set.of("oak", "mahogany", "mystic_tree", "mushroom_tree",
            "green_rain_tree_10", "green_rain_tree_11", "green_rain_tree_12");

    record Bark(BlockPos log, Vec3 feet, Direction outward) {}
    static double chance(OutdoorHabitat habitat) {
        var farm = habitat.farm();
        var place = habitat.place();
        if (farm == null) {
            return place.id().getPath().equals("railroad") ? (70 * 62 / 15000.0) / 8
                    : GroundBirdFlocks.chance(place.id().getPath()) / 8;
        }
        int area = switch (farm.getFarmType()) {
            case MEADOWLANDS -> 100 * 75;
            case BEACH -> 110 * 110;
            case FOUR_CORNERS -> 80 * 80;
            default -> 80 * 65;
        };
        return Math.min(.5, area / 15000.0) / 8;
    }

    static OutdoorHabitat at(ServerLevel world, BlockPos pos) {
        var habitat = OutdoorHabitat.at(world, pos);
        if (habitat == null || habitat.place() == null) return habitat;
        return switch (habitat.place().id().getPath()) {
            case "town", "desert" -> null;
            default -> habitat;
        };
    }

    static boolean daylight(int season, int minutes) {
        return minutes < 60 * (season == 2 ? 17 : season == 3 ? 15 : 18);
    }

    @SubscribeEvent
    public static void tick(LevelTickEvent.Post event) {
        if (!(event.getLevel() instanceof ServerLevel world) || world.dimension()!=ModDimensions.STARDEW_VALLEY
                || world.getGameTime()%5 != 0) return;
        var previous = OCCUPIED.computeIfAbsent(world, ignored -> new HashSet<>());
        var present = new HashSet<OutdoorHabitat>();
        var eligible = new HashSet<OutdoorHabitat>();
        for (ServerPlayer viewer : world.players()) {
            if (!viewer.isAlive() || viewer.isSpectator()) continue;
            var place = at(world,viewer.blockPosition());
            if (place == null) continue;
            present.add(place);
            if (!ServerCutsceneTracker.isActive(viewer.getUUID()) && !WeatherManager.isRaining(world,viewer.blockPosition())) eligible.add(place);
        }
        previous.retainAll(present);
        var clock = StardewTimeManager.get();
        for (var place : present) {
            if (!previous.add(place) || !eligible.contains(place) || !daylight(clock.getCurrentSeason(),clock.getCurrentTime())
                    || !world.getGameRules().getBoolean(GameRules.RULE_DOMOBSPAWNING)) continue;
            if (world.random.nextDouble() < chance(place)) tryTree(world,place,world.random);
        }
    }

    static void tryTree(ServerLevel world, OutdoorHabitat place, RandomSource random) {
        // Roots are registered once per physical tree, including stumps, not once per log.
        var trees = PrefabTreeRegistry.get(world).treesWithin(pos -> world.isPositionEntityTicking(pos)
                && (place.farm() == null ? place.contains(world, pos) : FarmChoreTiles.outdoors(world, place.farm(), pos)));
        if (trees.isEmpty()) return;
        var boxes = place.boxes();
        var bounds = boxes.stream().map(box -> new AABB(box.min(), box.max().offset(1, 1, 1)))
                .reduce(AABB::minmax).orElseThrow();
        if (OutdoorHabitat.aboveCritterLimit(world, bounds, pos -> place.contains(world, pos), StardewTimeManager.get().getCurrentSeason())) return;
        int pool = trees.size() + otherFeatures(world, place, boxes);
        for (int attempt=0; attempt<3; attempt++) {
            int index = random.nextInt(pool);
            if (index >= trees.size()) continue;
            var tree = trees.get(index);
            if (tree.felled() || !SPECIES.contains(tree.species()) || WeatherManager.isRaining(world,tree.root())) continue;
            if (!world.getEntitiesOfClass(WoodpeckerEntity.class,new AABB(tree.root()).inflate(5),
                    bird -> tree.root().equals(bird.treeRoot())).isEmpty()) continue;
            var bark = bark(world,tree,random.nextInt(4));
            if (bark == null) continue;
            var bird = ModEntities.WOODPECKER.get().create(world);
            if (bird != null) {
                bird.attach(tree.root(),bark);
                world.addFreshEntity(bird);
            }
            return;
        }
    }

    static int otherFeatures(ServerLevel world, OutdoorHabitat place, List<StardewRegion.Box> boxes) {
        Predicate<BlockPos> area = pos -> place.farm() == null ? place.contains(world, pos)
                : FarmChoreTiles.outdoors(world, place.farm(), pos);
        var visited = new HashSet<ChunkPos>();
        var floors = SurfaceFloorData.get(world);
        int count = 0;
        for (var box : boxes) {
            var min = new ChunkPos(box.min());
            var max = new ChunkPos(box.max());
            for (int x = min.x; x <= max.x; x++) {
                for (int z = min.z; z <= max.z; z++) {
                    var key = new ChunkPos(x, z);
                    if (!visited.add(key) || !world.isPositionEntityTicking(key.getMiddleBlockPosition(0))) continue;
                    var chunk = world.getChunkSource().getChunkNow(x, z);
                    if (chunk != null) count += FarmChoreTiles.countLoadedTerrain(chunk, area) + floors.countPaths(key, area);
                }
            }
        }
        return count;
    }

    static Bark bark(ServerLevel world, PrefabTreeInstance tree, int firstSide) {
        // Find a stretch of trunk with one surface under all three supports.
        for (int height : new int[]{2,1,3}) {
            var log = tree.root().above(height);
            if (!world.isPositionEntityTicking(log) || !tree.members().contains(log)) continue;
            var state = world.getBlockState(log);
            var def = WildTrees.findByModernLog(state);
            if (def == null || !def.id().equals(tree.species())) continue;
            var shape = state.getCollisionShape(world,log);
            for (int i=0; i<4; i++) {
                var side = SIDES[(firstSide+i)%4];
                Vec3 out = Vec3.atLowerCornerOf(side.getNormal());
                var base = net.minecraft.world.phys.Vec3.atBottomCenterOf(log).add(0,.10,0);
                var grip = base.add(0,.24,0);
                var hit = shape.clip(grip.add(out.scale(1.5)),grip,log);
                if (hit == null) continue;
                var feet = hit.getLocation().subtract(0,.24,0).add(out.scale(TREE_OFFSET));
                boolean supported = true;
                for (double y : new double[]{.01,.60}) {
                    var point = base.add(0,y,0);
                    var contact = shape.clip(point.add(out.scale(1.5)),point,log);
                    if (contact == null || contact.getLocation().subtract(hit.getLocation()).horizontalDistanceSqr() > .003) {
                        supported = false;
                        break;
                    }
                }
                if (supported && world.noCollision(new AABB(feet.x-.14,feet.y-.04,feet.z-.14,
                        feet.x+.14,feet.y+.76,feet.z+.14))) return new Bark(log,feet,side);
            }
        }
        return null;
    }
}
