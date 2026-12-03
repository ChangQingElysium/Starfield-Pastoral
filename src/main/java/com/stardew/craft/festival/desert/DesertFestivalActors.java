package com.stardew.craft.festival.desert;

import com.stardew.craft.cutscene.runtime.EventActorEntity;
import com.stardew.craft.entity.ModEntities;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;

/** Visual actors belong to the venue and are shared by everyone present. Regular villagers retain their own AI. */
final class DesertFestivalActors {
    private static final Map<ServerLevel, Map<String, UUID>> ACTORS = new WeakHashMap<>();
    private static final String PREFIX = "desert_festival_";
    private DesertFestivalActors() {}

    static void refresh(ServerLevel level) {
        fixed(level, "chef", 8, 22, 0, DesertFestivalCookService.preparing(level) ? "prepare" : "welcome");
        fixed(level, "diner", 3, 21, -90, "drink");
        fixed(level, "egg_merchant", 37, 12, 0, "idle");
        fixed(level, "scholar", 44, 7, 0, "idle");
        fixed(level, "race_host", 44, 39, 0, "idle");
        fixed(level, "farm_warper", 35, 5, 0, "idle");
        fixed(level, "warp_totem", 36, 5, 0, "idle");
        fixed(level, "flamingo", 28, 59, 90, "idle");
        var bench = DesertFestivalMap.tile(1,50);
        place(level, "shady", "desert_shady_guy", bench.getX()+1, bench.getY(), bench.getZ()+.5, 0, "idle");
        var gil = DesertFestivalMap.tile(21,8);
        place(level, "gil", "gil", gil.getX()+.5, gil.getY(), gil.getZ()+.5, 0, "idle");
        var seller = DesertFestivalMap.tile(28, 65);
        place(level, "cactus_seller", "desert_cactus_seller", seller.getX()+.5, seller.getY(), seller.getZ()+.5, 0, "idle");
    }

    private static void fixed(ServerLevel level, String id, int x, int z, float yaw, String animation) {
        BlockPos pos = DesertFestivalMap.tile(x, z);
        place(level, id, PREFIX + id, pos.getX()+.5, pos.getY(), pos.getZ()+.5, yaw, animation);
    }

    static void racer(ServerLevel level, int lane, int racer, float x, float z, float height,
                      int direction, boolean running, boolean tripping) {
        if (racer < 0 || racer >= DesertFestivalMap.RACERS.size()) return;
        var pos = DesertFestivalMap.racerPosition(x, z, height);
        place(level, "lane_" + lane, DesertFestivalMap.RACERS.get(racer), pos.x, pos.y, pos.z, (direction + 2) % 4 * 90, tripping ? "trip" : running ? "run" : "idle");
    }

    private static void place(ServerLevel level, String key, String model, double x, double y, double z,
                              float yaw, String animation) {
        if (!level.isPositionEntityTicking(BlockPos.containing(x,y,z))) return;
        Map<String,UUID> actors = ACTORS.computeIfAbsent(level, l -> new HashMap<>());
        UUID uuid = actors.get(key);
        var actor = uuid != null && level.getEntity(uuid) instanceof EventActorEntity e ? e : null;
        boolean spawn = actor == null;
        if (spawn) {
            actor = ModEntities.EVENT_ACTOR.get().create(level);
            if (actor == null) return;
            actor.addTag("sdv_desert_festival_actor");
        }
        if (!actor.getNpcId().equals(model)) actor.setNpcId(model);
        String current = actor.getCustomAnimationName();
        if (current.isEmpty()) current = actor.isWalking() ? "walk" : "idle";
        if (!current.equals(animation)) actor.setCustomAnimation(animation, true);
        if (spawn || actor.distanceToSqr(x,y,z) > .000001 || actor.getYRot() != yaw) {
            actor.moveTo(x,y,z,yaw,0);
            actor.setYBodyRot(yaw);
            actor.setYHeadRot(yaw);
        }
        if (spawn && level.addFreshEntity(actor)) actors.put(key, actor.getUUID());
    }

    static void clear(ServerLevel level) {
        var actors = ACTORS.remove(level);
        if (actors == null) return;
        for (UUID id : actors.values())
            if (level.getEntity(id) instanceof EventActorEntity actor) actor.discard();
    }
}
