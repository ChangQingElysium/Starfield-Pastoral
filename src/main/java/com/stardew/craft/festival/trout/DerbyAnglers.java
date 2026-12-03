package com.stardew.craft.festival.trout;

import com.stardew.craft.cutscene.runtime.EventActorEntity;
import com.stardew.craft.entity.ModEntities;
import com.stardew.craft.network.payload.NpcSpeechBubblePayload;
import com.stardew.craft.time.StardewTimeManager;
import com.stardew.craft.util.StardewDeterministicRandom;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.FluidTags;
import com.stardew.craft.port.net.neoforged.neoforge.network.PacketDistributor;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;
import java.util.function.Function;
import java.util.stream.Collectors;

/** Forest.adjustDerbyFisherman. The two bow-wearing anglers share the original contestant 4. */
public final class DerbyAnglers {
    public record Station(int group, String model, BlockPos feet, Direction facing, BlockPos water, int floatColor, UUID uuid) {}
    public static final List<Station> STATIONS = List.of(
            station(0,"bank_jacket",-151,64,94,Direction.SOUTH,63,0),
            station(1,"yellow_slicker",-145,64,92,Direction.SOUTH,63,2),
            station(2,"amber_slicker",-137,64,88,Direction.SOUTH,63,0),
            station(3,"felt",-164,64,105,Direction.SOUTH,63,1),
            station(4,"red_bow",-110,64,69,Direction.SOUTH,63,0),
            station(4,"blue_bow",-109,64,69,Direction.SOUTH,63,1),
            station(5,"violet",-112,64,75,Direction.EAST,63,0),
            station(6,"blue",-100,64,89,Direction.WEST,63,1),
            station(7,"green_cap",-192,61,130,Direction.EAST,59,2),
            station(8,"sage",-130,64,85,Direction.EAST,63,0),
            station(9,"wide_brim",-110,64,93,Direction.WEST,63,3));
    // Beach.MakeMapModifications. Feet are bound to the installed beach's sand and pier edges.
    public static final List<Station> WINTER_STATIONS = List.of(
            winter(0, "headlamp", 30, 121, Direction.SOUTH, 0),
            winter(1, "bucket", 48, 124, Direction.SOUTH, 2),
            winter(2, "amber_slicker", 35, 160, Direction.SOUTH, 0),
            winter(3, "fur", 60, 154, Direction.SOUTH, 1),
            winter(4, "red_hood", 76, 155, Direction.SOUTH, 0),
            winter(4, "blue_hood", 77, 155, Direction.SOUTH, 1),
            winter(5, "violet_hood", 90, 124, Direction.EAST, 0),
            winter(6, "blue_cap", 34, 143, Direction.WEST, 1),
            winter(7, "green_cap", 39, 159, Direction.EAST, 2),
            winter(8, "scarf", 127, 158, Direction.EAST, 0),
            winter(9, "brim", 28, 112, Direction.WEST, 3),
            winter(10, "cup", 74, 127, Direction.EAST, -1),
            winter(11, "chef", 40, 103, Direction.SOUTH, -1));

    private static Station winter(int group, String costume, int x, int z, Direction facing, int color) {
        var feet = new BlockPos(x, 60, z);
        String id = "squid_angler_" + costume;
        return new Station(group, id, feet, facing, feet.relative(facing, 3).below(), color,
                UUID.nameUUIDFromBytes(("stardewcraft:" + id).getBytes(StandardCharsets.UTF_8)));
    }

    public static String appearance(String id) {
        return switch (id) {
            case "squid_angler_amber_slicker" -> "derby_angler_amber_slicker";
            case "squid_angler_green_cap" -> "derby_angler_green_cap";
            default -> id;
        };
    }

    private static final Map<String,Station> BY_MODEL = java.util.stream.Stream.concat(STATIONS.stream(), WINTER_STATIONS.stream()).collect(Collectors.toUnmodifiableMap(Station::model,Function.identity()));
    private static final Map<ServerLevel,Long> LAST_INTERVAL = new WeakHashMap<>();
    private DerbyAnglers() {}

    private static Station station(int group,String costume,int x,int y,int z,Direction facing,int waterY,int color) {
        var feet = new BlockPos(x,y,z);
        String id = "derby_angler_" + costume;
        return new Station(group,id,feet,facing,feet.relative(facing,3).atY(waterY),color,
                UUID.nameUUIDFromBytes(("stardewcraft:" + id).getBytes(StandardCharsets.UTF_8)));
    }

    public static Station forModel(String model) { return BY_MODEL.get(model); }

    private static boolean available(ServerLevel level, Station s) {
        var p = s.feet();
        return level.isPositionEntityTicking(p) && level.hasChunkAt(s.water())
                && level.getBlockState(p.below()).isFaceSturdy(level,p.below(),Direction.UP)
                && level.getBlockState(p).getCollisionShape(level,p).isEmpty()
                && level.getBlockState(p.above()).getCollisionShape(level,p.above()).isEmpty()
                && (s.floatColor() < 0 || level.getFluidState(s.water()).is(FluidTags.WATER));
    }

    static void refresh(ServerLevel level) { refresh(level, STATIONS); }

    public static void refresh(ServerLevel level, List<Station> stations) {
        boolean pairAvailable = stations.stream().filter(s -> s.group()==4).allMatch(s -> available(level,s));
        for (var s : stations) {
            var existing = level.getEntity(s.uuid());
            if (!(s.group()==4 ? pairAvailable : available(level,s))) {
                if (existing instanceof EventActorEntity actor) actor.discard();
                continue;
            }
            if (existing != null) continue;
            var actor = ModEntities.EVENT_ACTOR.get().create(level);
            if (actor == null) continue;
            var p = s.feet();
            float yaw = s.facing().toYRot();
            actor.setUUID(s.uuid());
            actor.setNpcId(s.model());
            actor.setInvulnerable(true);
            actor.moveTo(p.getX()+.5,p.getY(),p.getZ()+.5,yaw,0);
            actor.setYBodyRot(yaw);
            actor.setYHeadRot(yaw);
            level.addFreshEntity(actor);
        }
    }

    static void tick(ServerLevel level) { tick(level, STATIONS); }

    public static void tick(ServerLevel level, List<Station> stations) {
        if (level.getGameTime()%20==0) refresh(level, stations);
        for (var s : stations) {
            if (level.getEntity(s.uuid()) instanceof EventActorEntity actor && actor.hasCustomAnimation()
                    && level.getGameTime()-actor.getCustomAnimationStartTick()>=56) actor.clearCustomAnimation();
        }
        var time = StardewTimeManager.get();
        int minute = time.getCurrentTime()/10*10;
        long interval = (long)time.getAbsoluteDay()*2000+minute;
        if (Long.valueOf(interval).equals(LAST_INTERVAL.get(level))) return;
        LAST_INTERVAL.put(level,interval);
        int hhmm = minute/60*100+minute%60;
        var rng = StardewDeterministicRandom.create(time.getAbsoluteDay(),level.getSeed()/2,hhmm*20L);
        int group = rng.nextInt(10);
        int saying = rng.nextDouble()<.25 ? rng.nextInt(7) : -1;
        boolean spoken = false;
        for (var s : stations) {
            if (s.group()!=group || !(level.getEntity(s.uuid()) instanceof EventActorEntity actor)) continue;
            actor.startDerbyReel(saying);
            if (!spoken && saying>=0) {
                PacketDistributor.sendToPlayersTrackingEntity(actor,new NpcSpeechBubblePayload(actor.getId(),
                        Component.translatable("stardewcraft.trout_derby.exclamation."+saying),50));
                spoken = true;
            }
        }
    }

    static void clear(ServerLevel level) { clear(level, STATIONS); }

    public static void clear(ServerLevel level, List<Station> stations) {
        LAST_INTERVAL.remove(level);
        for (var s : stations)
            if (level.getEntity(s.uuid()) instanceof EventActorEntity actor) actor.discard();
    }
}
