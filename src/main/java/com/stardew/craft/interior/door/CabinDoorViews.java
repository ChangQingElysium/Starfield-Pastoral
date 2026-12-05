package com.stardew.craft.interior.door;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;
import java.util.HashSet;
import net.minecraft.server.level.ChunkMap;
import com.stardew.craft.mixin.CabinChunkWatchAccessor;
import com.stardew.craft.shop.RenovationVisit;
import com.stardew.craft.cutscene.data.KrobusCove;
import com.stardew.craft.cutscene.server.ServerCutsceneTracker;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.TicketType;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.phys.Vec3;

/** A short-lived extra view on the same connection as the player's ordinary terrain. */
public final class CabinDoorViews {
    public static final int RADIUS = 2;
    private static final int MAX_VIEWS = 2;
    private static final int OPEN_RANGE = 24;
    private static final int APPROACH_RANGE = 6;
    private static final TicketType<ChunkPos> VIEW = TicketType.create("stardewcraft_cabin_view",
            java.util.Comparator.comparingLong(ChunkPos::toLong), 20);
    private static final Map<ServerPlayer,List<ChunkPos>> WATCHING = new WeakHashMap<>();
    private static final Map<ServerPlayer,Set<ChunkPos>> EXTRA = new WeakHashMap<>();
    private static final Set<ServerPlayer> REFRESH_ENTITIES = java.util.Collections.newSetFromMap(new WeakHashMap<>());

    private CabinDoorViews() {}

    static void update(ServerPlayer player, List<TownDoorNetwork.DoorState> doors) {
        var position = player.position();
        var centers = doors.stream()
                .filter(door -> TownDoorDefinitions.usesRemoteView(door.id()))
                .sorted(java.util.Comparator.comparingDouble(door -> Math.min(position.distanceToSqr(door.connection().outside()),
                        position.distanceToSqr(door.connection().inside()))))
                .map(door -> destination(position,door))
                .filter(java.util.Objects::nonNull)
                .distinct().limit(MAX_VIEWS).toList();
        if (!centers.equals(centers(player))) REFRESH_ENTITIES.add(player);
        if (centers.isEmpty()) WATCHING.remove(player);
        else WATCHING.put(player,centers);
        // The outer ring supplies neighbours for light and mesh compilation. Tickets expire on close or logout.
        for (var center : centers) player.serverLevel().getChunkSource().addRegionTicket(VIEW,center,RADIUS+1,center);

        Set<ChunkPos> previous = EXTRA.getOrDefault(player, Set.of());
        var renovation = RenovationVisit.watchCenter(player);
        var next = new HashSet<ChunkPos>();
        if (ServerCutsceneTracker.isKrobusCoveViewer(player)) {
            addSquare(next, KrobusCove.VIEW, RADIUS);
        } else if (renovation != null) {
            addSquare(next, new ChunkPos(net.minecraft.core.BlockPos.containing(renovation)),
                    RenovationVisit.watchDistance(player, 0));
        } else {
            for (var center : centers) addSquare(next, center, RADIUS);
        }
        if (!next.equals(previous)) {
            if (next.isEmpty()) EXTRA.remove(player);
            else EXTRA.put(player, next);
            var bridge = (CabinChunkWatchAccessor) player.serverLevel().getChunkSource().chunkMap;
            for (var pos : previous) {
                if (!next.contains(pos) && !local(player, pos))
                    bridge.stardewcraft$updateWatch(player, pos, new org.apache.commons.lang3.mutable.MutableObject<>(), true, false);
            }
            for (var pos : next) {
                if (!previous.contains(pos) && !local(player, pos))
                    bridge.stardewcraft$updateWatch(player, pos, new org.apache.commons.lang3.mutable.MutableObject<>(), false, true);
            }
            REFRESH_ENTITIES.add(player);
        }
        if (REFRESH_ENTITIES.remove(player)) player.serverLevel().getChunkSource().move(player);
    }

    private static void addSquare(Set<ChunkPos> chunks, ChunkPos center, int radius) {
        for (int x = center.x - radius; x <= center.x + radius; x++)
            for (int z = center.z - radius; z <= center.z + radius; z++) chunks.add(new ChunkPos(x, z));
    }

    public static boolean extra(ServerPlayer player, ChunkPos pos) {
        return EXTRA.getOrDefault(player, Set.of()).contains(pos);
    }

    public static boolean contains(ServerPlayer player, ChunkPos pos) {
        return local(player, pos) || extra(player, pos);
    }

    private static boolean local(ServerPlayer player, ChunkPos pos) {
        var center = player.chunkPosition();
        int distance = ((CabinChunkWatchAccessor) player.serverLevel().getChunkSource().chunkMap).stardewcraft$viewDistance();
        return ChunkMap.isChunkInRange(pos.x, pos.z, center.x, center.z, distance);
    }

    public static Vec3 trackingEye(ServerPlayer player, Vec3 body, ChunkPos chunk) {
        if (!extra(player, chunk) || local(player, chunk)) return body;
        var eye = RenovationVisit.watchCenter(player);
        if (eye != null) return eye;
        var views = ServerCutsceneTracker.isKrobusCoveViewer(player) ? List.of(KrobusCove.VIEW) : centers(player);
        return views.stream().filter(c -> Math.abs(c.x - chunk.x) <= RADIUS && Math.abs(c.z - chunk.z) <= RADIUS)
                .min(java.util.Comparator.comparingInt(c -> Math.max(Math.abs(c.x - chunk.x), Math.abs(c.z - chunk.z))))
                .map(c -> new Vec3(c.getMiddleBlockX() + .5, body.y, c.getMiddleBlockZ() + .5)).orElse(body);
    }

    static ChunkPos destination(Vec3 position, TownDoorNetwork.DoorState door) {
        var link = door.connection();
        double outside = position.distanceToSqr(link.outside()), inside = position.distanceToSqr(link.inside());
        boolean entering = outside <= inside;
        int range = door.open() ? OPEN_RANGE : APPROACH_RANGE;
        if (Math.min(outside,inside)>range*range || !(entering ? door.enter() : door.exit())) return null;
        return new ChunkPos(net.minecraft.core.BlockPos.containing(link.destination(entering)));
    }

    public static List<ChunkPos> centers(ServerPlayer player) {
        return WATCHING.getOrDefault(player,List.of());
    }

    static void chunkSent(net.minecraftforge.event.level.ChunkWatchEvent.Watch event) {
        if (extra(event.getPlayer(), event.getPos())) REFRESH_ENTITIES.add(event.getPlayer());
    }

    static void clear(ServerPlayer player) {
        WATCHING.remove(player);
        EXTRA.remove(player);
        REFRESH_ENTITIES.remove(player);
    }
}
