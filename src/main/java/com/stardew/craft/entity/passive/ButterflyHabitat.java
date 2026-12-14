package com.stardew.craft.entity.passive;

import com.stardew.craft.StardewCraft;
import com.stardew.craft.api.v1.world.StardewRegion;
import com.stardew.craft.core.ModDimensions;
import com.stardew.craft.cutscene.server.ServerCutsceneTracker;
import com.stardew.craft.entity.ModEntities;
import com.stardew.craft.gingerisland.IslandClimate;
import com.stardew.craft.gingerisland.IslandInstanceSlots;
import com.stardew.craft.time.StardewTimeManager;
import com.stardew.craft.weather.WeatherManager;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.HashSet;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import com.stardew.craft.port.net.neoforged.fml.common.EventBusSubscriber;
import com.stardew.craft.port.net.neoforged.neoforge.event.tick.LevelTickEvent;

@EventBusSubscriber(modid=StardewCraft.MODID)
public final class ButterflyHabitat {
    private static final Map<ServerLevel,Map<Area,Long>> VISITS=new WeakHashMap<>();

    private static final Map<ServerLevel, Map<Area, List<UUID>>> JUNGLE_VISITS = new WeakHashMap<>();

    static boolean inEastJungle(ServerLevel world, BlockPos pos) {
        return "IslandEast".equals(IslandClimate.authoredCoast(world,pos));
    }

    static boolean fireflyTime(int season, int minutes) {
        return season == 1 && NightOwlFlights.dark(season, minutes);
    }

    record Area(OutdoorHabitat land,BlockPos islandOffset) {
        static Area at(ServerLevel world,BlockPos pos) {
            if (IslandClimate.contains(world.dimension(),pos)) {
                var offset=IslandInstanceSlots.translation(world,pos);
                var local=pos.subtract(offset);
                return local.getY()>=55 && local.getY()<=100 && IslandClimate.contains(ModDimensions.STARDEW_VALLEY,local)
                        && !IslandClimate.indoorRoom(world,pos) ? new Area(null,offset) : null;
            }
            var home=OutdoorHabitat.at(world,pos);
            return home==null || home.place()!=null && home.place().id().getPath().equals("desert") ? null : new Area(home,null);
        }
        boolean contains(ServerLevel w,BlockPos pos) {
            return land!=null ? land.contains(w,pos) : equals(at(w,pos));
        }
        List<StardewRegion.Box> boxes() {
            return land!=null ? land.boxes() : List.of(new StardewRegion.Box(islandOffset.offset(64,55,1760),islandOffset.offset(319,100,1951)));
        }
    }

    static boolean seasonAllows(int season,int day,int minutes) {
        return (season==0 || season==1) && minutes<15*60 || season==3 && day%7==0 && NightOwlFlights.dark(season,minutes);
    }
    static int colour(int season,boolean island,RandomSource r) {
        if (island) return 364+4*r.nextInt(4);
        if (season==3) return 397;
        if (season==0) return (r.nextBoolean()?160:180)+3*r.nextInt(3);
        int base=(r.nextBoolean()?128:148)+4*r.nextInt(3);
        if (r.nextDouble()<.05) base=169+4*r.nextInt(2);
        if (r.nextDouble()<.01) base=480+4*r.nextInt(2);
        return base;
    }

    @SubscribeEvent public static void tick(LevelTickEvent.Post event) {
        if (!(event.getLevel() instanceof ServerLevel w) || (w.dimension()!=ModDimensions.STARDEW_VALLEY && w.dimension()!=IslandInstanceSlots.DIMENSION) || w.getGameTime()%5!=0) return;
        var present=new HashMap<Area,List<ServerPlayer>>();
        for (var p:w.players()) {
            if (!p.isAlive() || p.isSpectator()) continue;
            var a=Area.at(w,p.blockPosition());
            if (a!=null) present.computeIfAbsent(a,k->new ArrayList<>()).add(p);
        }
        var jungle = JUNGLE_VISITS.computeIfAbsent(w, unused -> new HashMap<>());
        var occupied = new HashSet<Area>();
        present.forEach((area,viewers) -> {
            if (area.islandOffset == null || viewers.stream().noneMatch(p -> inEastJungle(w,p.blockPosition()))) return;
            occupied.add(area);
            if (!w.getGameRules().getBoolean(GameRules.RULE_DOMOBSPAWNING)) return;
            var lights = jungle.computeIfAbsent(area, unused -> new ArrayList<>(5));
            if (lights.size() < 5) jungleLights(w, area, lights);
        });
        jungle.entrySet().removeIf(visit -> {
            if (occupied.contains(visit.getKey())) return false;
            for (UUID id : visit.getValue()) {
                var light = w.getEntity(id);
                if (light != null) light.discard();
            }
            return true;
        });
        var visits=VISITS.computeIfAbsent(w,k->new HashMap<>());
        visits.keySet().retainAll(present.keySet());
        var clock=StardewTimeManager.get();
        long slot=clock.getAbsoluteDay()*256L+clock.getCurrentTime()/10;
        present.forEach((area,viewers)->{
            var visit=GroundBirdFlocks.visit(visits,area,slot);
            if (visit==GroundBirdFlocks.Opportunity.NONE || !w.getGameRules().getBoolean(GameRules.RULE_DOMOBSPAWNING)) return;
            if (viewers.stream().noneMatch(p->!ServerCutsceneTracker.isActive(p.getUUID()) && !WeatherManager.isRaining(w,p.blockPosition()))) return;
            boolean island=area.islandOffset!=null;
            int season=island?1:clock.getCurrentSeason();
            boolean fireflies = fireflyTime(season,clock.getCurrentTime());
            if (!fireflies && !seasonAllows(season,clock.getCurrentDay(),clock.getCurrentTime())) return;
            var boxes=area.boxes();
            var bounds=boxes.stream().map(b->AABB.of(net.minecraft.world.level.levelgen.structure.BoundingBox.fromCorners(b.min(),b.max()))).reduce(AABB::minmax).orElseThrow();
            if (OutdoorHabitat.aboveCritterLimit(w,bounds,pos->area.contains(w,pos),season)) return;
            double chance = Math.min(.8, baseChance(area) * 1.5);
            while (w.random.nextDouble() < chance) {
                var tile=GroundBirdFlocks.randomColumn(boxes,w.random);
                if (!w.isPositionEntityTicking(tile)) continue;
                var site=w.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,tile);
                if (visit==GroundBirdFlocks.Opportunity.TEN_MINUTES && viewers.stream().anyMatch(p->{
                    var delta=site.getCenter().subtract(p.getEyePosition());
                    return delta.lengthSqr()<48*48 && delta.normalize().dot(p.getLookAngle())>.22;
                })) continue;
                spawnGroup(w,area,site,season,island,fireflies);
            }
        });
    }

    private static double baseChance(Area area) {
        if (area.islandOffset != null) return .25;
        if (area.land.place() == null) return .5;
        String location = area.land.place().id().getPath();
        if (location.equals("railroad")) return 70 * 62 / 15000.0;
        return GroundBirdFlocks.chance(location);
    }

    private static void spawnGroup(ServerLevel w,Area area,BlockPos site,int season,boolean island,boolean fireflies) {
        var pos=site;
        do {
            if (w.isPositionEntityTicking(pos)) {
                var floor=w.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,pos);
                if (area.contains(w,floor) && !WeatherManager.isRaining(w,floor) && w.getFluidState(floor.below()).isEmpty()) {
                    var at = Vec3.atBottomCenterOf(floor).add(0,.65+w.random.nextDouble()*.7,0);
                    if (fireflies) spawnLight(w,area,at,false);
                    else {
                        var f=ModEntities.FIELD_BUTTERFLY.get().create(w);
                        if (f!=null) {
                            f.arrive(area,at,colour(season,island,w.random));
                            if (w.noCollision(f)) w.addFreshEntity(f);
                        }
                    }
                }
            }
            pos=site.offset(w.random.nextIntBetweenInclusive(-2,2),0,w.random.nextIntBetweenInclusive(-2,2));
        } while (w.random.nextDouble()<.4);
    }

    private static AmbientFirefly spawnLight(ServerLevel world, Area area, Vec3 at, boolean jungle) {
        var light = ModEntities.AMBIENT_FIREFLY.get().create(world);
        if (light == null) return null;
        light.arrive(area,at,jungle);
        return world.noCollision(light) && world.addFreshEntity(light) ? light : null;
    }

    private static void jungleLights(ServerLevel world, Area area, List<UUID> lights) {
        // The source rectangle is 16 by 12 tiles around the treehouse. The doorway
        // at (22,9) is the surveyed treehouse at (226,75,1825).
        for (int attempts = 0; lights.size() < 5 && attempts < 20; attempts++) {
            var column = area.islandOffset.offset(218+world.random.nextInt(16),65,1819+world.random.nextInt(12));
            if (!world.isPositionEntityTicking(column)) continue;
            int floor = world.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,column).getY();
            var at = new Vec3(column.getX()+.5, floor+.7+world.random.nextDouble(),column.getZ()+.5);
            if (!inEastJungle(world,BlockPos.containing(at))) continue;
            var light = spawnLight(world,area,at,true);
            if (light != null) lights.add(light.getUUID());
        }
    }

    private ButterflyHabitat() {}
}
