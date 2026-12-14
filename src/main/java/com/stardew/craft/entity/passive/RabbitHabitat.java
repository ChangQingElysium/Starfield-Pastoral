package com.stardew.craft.entity.passive;

import com.stardew.craft.StardewCraft;
import com.stardew.craft.block.nature.BerryBushBlock;
import com.stardew.craft.block.nature.SmallBushBlock;
import com.stardew.craft.blockentity.BushBlockEntity;
import com.stardew.craft.core.ModDimensions;
import com.stardew.craft.cutscene.server.ServerCutsceneTracker;
import com.stardew.craft.entity.ModEntities;
import com.stardew.craft.time.StardewTimeManager;
import com.stardew.craft.weather.WeatherManager;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.List;
import net.minecraft.server.level.ServerPlayer;
import java.util.UUID;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import com.stardew.craft.port.net.neoforged.fml.common.EventBusSubscriber;
import com.stardew.craft.port.net.neoforged.neoforge.event.tick.LevelTickEvent;

@EventBusSubscriber(modid = StardewCraft.MODID)
public final class RabbitHabitat {
    // An empty result also consumes this visit's single roll.
    private static final Map<ServerLevel, Map<OutdoorHabitat, List<UUID>>> VISITS = new WeakHashMap<>();

    @SubscribeEvent
    public static void tick(LevelTickEvent.Post event) {
        if (!(event.getLevel() instanceof ServerLevel world) || world.dimension() != ModDimensions.STARDEW_VALLEY
                || world.getGameTime()%4 != 0) return;
        var present = new HashMap<OutdoorHabitat, ServerPlayer>();
        for (var viewer : world.players()) {
            if (viewer.isSpectator() || !viewer.isAlive()) continue;
            var area = OutdoorHabitat.at(world,viewer.blockPosition());
            if (area == null || area.place() == null || area.place().id().getPath().equals("desert")) continue;
            boolean eligible = !ServerCutsceneTracker.isActive(viewer.getUUID()) && !WeatherManager.isRaining(world,viewer.blockPosition());
            present.putIfAbsent(area, eligible ? viewer : null);
        }
        var visits = VISITS.computeIfAbsent(world, ignored -> new HashMap<>());
        visits.entrySet().removeIf(entry -> {
            if (present.containsKey(entry.getKey())) return false;
            for (UUID id : entry.getValue()) {
                var entity = world.getEntity(id);
                if (entity != null) entity.discard();
            }
            return true;
        });
        present.forEach((area,viewer) -> visits.computeIfAbsent(area, ignored -> {
            String place = area.place().id().getPath();
            double baseChance = place.equals("railroad") ? (70*62/15000.0) : GroundBirdFlocks.chance(place);
            if (viewer == null || !world.getGameRules().getBoolean(GameRules.RULE_DOMOBSPAWNING)) return List.of();
            var clock = StardewTimeManager.get();
            boolean rabbit = world.random.nextDouble() < baseChance / 2;
            boolean opossum = NightOwlFlights.dark(clock.getCurrentSeason(), clock.getCurrentTime())
                    && world.random.nextDouble() < baseChance / 10;
            if (!rabbit && !opossum) return List.of();
            var roots = loadedBushes(world, area);
            var animals = new ArrayList<UUID>(2);
            if (rabbit) {
                UUID id = spawn(world, area, roots, null, world.random);
                if (id != null) animals.add(id);
            }
            if (opossum) {
                UUID id = spawn(world, area, roots, viewer, world.random);
                if (id != null) animals.add(id);
            }
            return animals;
        }));
    }

    static List<BlockPos> loadedBushes(ServerLevel world, OutdoorHabitat area) {
        var boxes = area.boxes();
        var roots = new ArrayList<BlockPos>();
        var seen = new HashSet<ChunkPos>();
        for (var box : boxes) {
            var min = new ChunkPos(box.min());
            var max = new ChunkPos(box.max());
            for (int x=min.x; x<=max.x; x++) for (int z=min.z; z<=max.z; z++) {
                var key = new ChunkPos(x,z);
                if (!seen.add(key) || !world.isPositionEntityTicking(key.getMiddleBlockPosition(0))) continue;
                var chunk = world.getChunkSource().getChunkNow(x,z);
                if (chunk == null) continue;
                for (var be : chunk.getBlockEntities().values()) {
                    if (be instanceof BushBlockEntity && area.contains(world,be.getBlockPos())) roots.add(be.getBlockPos());
                }
            }
        }
        return roots;
    }

    // A viewer selects the opossum's escape direction on entry. Rabbits choose either side.
    static UUID spawn(ServerLevel world, OutdoorHabitat area, List<BlockPos> roots, ServerPlayer viewer, RandomSource random) {
        var bounds = area.boxes().stream().map(box -> AABB.of(net.minecraft.world.level.levelgen.structure.BoundingBox.fromCorners(box.min(),box.max()))).reduce(AABB::minmax).orElseThrow();
        int season = StardewTimeManager.get().getCurrentSeason();
        if (OutdoorHabitat.aboveCritterLimit(world,bounds,pos -> area.contains(world,pos),season)) return null;
        boolean bus = viewer != null && area.place().id().getPath().equals("bus_stop");
        // Pam's duty position maps source x=21 to world x=-64. The two road-verge
        // lanes are inside the outdoor habitat, just north of the adapted east-west road.
        int originX = bus ? -85 : (int)bounds.minX;
        boolean east = viewer != null && viewer.getX() > originX + (bus ? 11 : 1);
        if (bus && random.nextBoolean()) {
            int x = originX + (viewer.getBlockX() < originX + 26 ? 36 : 16);
            int z = -48 + random.nextInt(2);
            if (world.isPositionEntityTicking(new BlockPos(x,64,z))) {
                for (int y = (int)bounds.minY; y < bounds.maxY; y++) {
                    var feet = new BlockPos(x,y,z);
                    if (area.contains(world,feet) && passable(world,feet) && !WeatherManager.isRaining(world,feet))
                        return addOpossum(world,area,feet,east ? -1 : 1);
                }
            }
        }
        for (int i=0; i<3 && !roots.isEmpty(); i++) {
            var root = roots.get(random.nextInt(roots.size()));
            int length = random.nextIntBetweenInclusive(5,11);
            int side = (viewer != null ? east : random.nextBoolean()) ? 1 : -1;
            var feet = route(world,root,side,length);
            if (feet == null || !area.contains(world,feet) || WeatherManager.isRaining(world,feet)) continue;
            if (viewer != null) return addOpossum(world,area,feet,-side);
            var rabbit = ModEntities.WILD_RABBIT.get().create(world);
            if (rabbit == null) return null;
            rabbit.arrive(area,feet,-side,season==3);
            if (world.addFreshEntity(rabbit)) return rabbit.getUUID();
        }
        return null;
    }

    private static UUID addOpossum(ServerLevel world, OutdoorHabitat area, BlockPos feet, int direction) {
        var animal = ModEntities.OPOSSUM.get().create(world);
        if (animal == null) return null;
        animal.arrive(area,feet,direction);
        return world.addFreshEntity(animal) ? animal.getUUID() : null;
    }

    static BlockPos route(ServerLevel world, BlockPos root, int side, int length) {
        var pos = root;
        for (int i=0; i<length; i++) {
            pos = pos.offset(side,0,0);
            if (!world.isPositionEntityTicking(pos)) return null;
            if (root.equals(bushAt(world,pos))) continue;
            if (!passable(world,pos)) return null;
        }
        return bushAt(world,pos)==null ? pos : null;
    }

    static BlockPos bushAt(ServerLevel world, BlockPos pos) {
        var state = world.getBlockState(pos);
        if (state.getBlock() instanceof SmallBushBlock) return pos;
        return state.getBlock() instanceof BerryBushBlock berry ? berry.findMainPos(world,pos,state) : null;
    }

    static boolean passable(ServerLevel world, BlockPos pos) {
        return world.getFluidState(pos).isEmpty() && world.getBlockState(pos).getCollisionShape(world,pos).isEmpty()
                && world.getBlockState(pos.below()).isFaceSturdy(world,pos.below(),Direction.UP);
    }
}
