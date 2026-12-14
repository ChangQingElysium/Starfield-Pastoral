package com.stardew.craft.entity.passive;

import com.stardew.craft.StardewCraft;
import com.stardew.craft.core.ModDimensions;
import com.stardew.craft.cutscene.server.ServerCutsceneTracker;
import com.stardew.craft.entity.ModEntities;
import com.stardew.craft.time.StardewTimeManager;
import com.stardew.craft.tree.WildTrees;
import com.stardew.craft.tree.prefab.PrefabTreeInstance;
import com.stardew.craft.tree.prefab.PrefabTreeRegistry;
import com.stardew.craft.weather.WeatherManager;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import com.stardew.craft.port.net.neoforged.fml.common.EventBusSubscriber;
import com.stardew.craft.port.net.neoforged.neoforge.event.tick.LevelTickEvent;

@EventBusSubscriber(modid = StardewCraft.MODID)
public final class SquirrelHabitat {
    private static final Map<ServerLevel,Map<OutdoorHabitat,Optional<UUID>>> VISITS = new WeakHashMap<>();
    record Route(BlockPos tree, BlockPos start, int side, double faceX) {}

    @SubscribeEvent
    public static void tick(LevelTickEvent.Post event) {
        if (!(event.getLevel() instanceof ServerLevel world) || world.dimension()!=ModDimensions.STARDEW_VALLEY || world.getGameTime()%5!=0) return;
        var present = new HashMap<OutdoorHabitat,Boolean>();
        for (var viewer : world.players()) {
            if (!viewer.isAlive() || viewer.isSpectator()) continue;
            var habitat = WoodpeckerHabitat.at(world,viewer.blockPosition());
            if (habitat == null || habitat.place() == null) continue;
            present.merge(habitat,!ServerCutsceneTracker.isActive(viewer.getUUID()) && !WeatherManager.isRaining(world,viewer.blockPosition()),Boolean::logicalOr);
        }
        var visits = VISITS.computeIfAbsent(world,unused -> new HashMap<>());
        visits.entrySet().removeIf(entry -> {
            if (present.containsKey(entry.getKey())) return false;
            entry.getValue().map(world::getEntity).ifPresent(entity -> entity.discard());
            return true;
        });
        var clock = StardewTimeManager.get();
        present.forEach((habitat,allowed) -> visits.computeIfAbsent(habitat,unused -> {
            if (!allowed || !world.getGameRules().getBoolean(GameRules.RULE_DOMOBSPAWNING)
                    || !WoodpeckerHabitat.daylight(clock.getCurrentSeason(),clock.getCurrentTime())) return Optional.empty();
            String place = habitat.place().id().getPath();
            double chance = (place.equals("railroad") ? 70*62/15000.0 : GroundBirdFlocks.chance(place))/2;
            if (world.random.nextDouble() >= chance) return Optional.empty();
            return Optional.ofNullable(spawn(world,habitat,world.random));
        }));
    }

    static UUID spawn(ServerLevel world, OutdoorHabitat habitat, RandomSource random) {
        var trees = PrefabTreeRegistry.get(world).treesWithin(pos -> world.isPositionEntityTicking(pos) && habitat.contains(world,pos));
        if (trees.isEmpty()) return null;
        var boxes = habitat.boxes();
        var bounds = boxes.stream().map(box -> AABB.of(net.minecraft.world.level.levelgen.structure.BoundingBox.fromCorners(box.min(),box.max()))).reduce(AABB::minmax).orElseThrow();
        if (OutdoorHabitat.aboveCritterLimit(world,bounds,pos -> habitat.contains(world,pos),StardewTimeManager.get().getCurrentSeason())) return null;
        int pool = trees.size() + WoodpeckerHabitat.otherFeatures(world,habitat,boxes);
        for (int attempt=0; attempt<3; attempt++) {
            int index=random.nextInt(pool);
            if (index>=trees.size()) continue;
            var tree=trees.get(index);
            if (tree.felled() || WeatherManager.isRaining(world,tree.root())) continue;
            int distance=random.nextIntBetweenInclusive(4,6);
            var path=route(world,tree,random.nextBoolean()?1:-1,distance);
            if (path==null || !habitat.contains(world,path.start())) continue;
            var squirrel=ModEntities.WOODLAND_SQUIRREL.get().create(world);
            if (squirrel==null) return null;
            squirrel.arrive(path);
            if (world.addFreshEntity(squirrel)) return squirrel.getUUID();
        }
        return null;
    }

    static Route route(ServerLevel world, PrefabTreeInstance tree, int side, int distance) {
        if (tree.felled()) return null;
        var root=tree.root();
        var feet=root.offset(side*distance,0,0);
        for (int i=1;i<=distance;i++) {
            var pos=root.offset(side*i,0,0);
            if (!world.isPositionEntityTicking(pos) || !RabbitHabitat.passable(world,pos)) return null;
        }
        // Check the bark at grip height, so both paws can stay outside the log.
        double face=Double.NaN;
        // The climb ends inside root.above(2); normal crowns branch at root.above(3).
        for (int i=1;i<=2;i++) {
            var log=root.above(i);
            var state=world.getBlockState(log);
            if (!tree.members().contains(log) || WildTrees.findByModernLog(state)==null) return null;
            Vec3 center=log.getCenter();
            var hit=state.getCollisionShape(world,log).clip(center.add(side*1.6,0,0),center,log);
            if (hit==null) return null;
            double x=hit.getLocation().x;
            if (i==1) face=x;
            else if (Math.abs(face-x)>.22) return null;
        }
        return new Route(root,feet,side,face+side*.035);
    }
}
