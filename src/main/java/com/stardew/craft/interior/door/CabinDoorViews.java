package com.stardew.craft.interior.door;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;
import java.util.function.Consumer;
import net.minecraft.server.level.ChunkTrackingView;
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

        // Chunk watches are committed by ChunkMap. Recheck stationary players once the new
        // watch or a freshly sent chunk makes the corresponding entities visible.
        var tracking = player.getChunkTrackingView();
        var applied = tracking instanceof View view ? view.portals() : List.<ChunkPos>of();
        if (applied.equals(centers) && REFRESH_ENTITIES.remove(player))
            player.serverLevel().getChunkSource().move(player);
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

    static void chunkSent(net.neoforged.neoforge.event.level.ChunkWatchEvent.Sent event) {
        if (event.getPlayer().getChunkTrackingView() instanceof View view && view.contains(event.getPos())
                && !view.local().contains(event.getPos())) REFRESH_ENTITIES.add(event.getPlayer());
    }

    static void clear(ServerPlayer player) {
        WATCHING.remove(player);
        REFRESH_ENTITIES.remove(player);
    }

    public record View(ChunkTrackingView.Positioned local, List<ChunkPos> portals) implements ChunkTrackingView {
        public View {
            portals = List.copyOf(portals);
        }

        @Override public boolean contains(int x, int z, boolean border) {
            if (local.contains(x,z,border)) return true;
            int radius = border ? RADIUS : RADIUS - 1;
            for (var center : portals)
                if (Math.abs(x-center.x)<=radius && Math.abs(z-center.z)<=radius) return true;
            return false;
        }

        @Override public void forEach(Consumer<ChunkPos> action) {
            local.forEach(action);
            var seen = new java.util.HashSet<ChunkPos>();
            for (var center : portals)
                for (int x=center.x-RADIUS;x<=center.x+RADIUS;x++)
                    for (int z=center.z-RADIUS;z<=center.z+RADIUS;z++) {
                        var pos = new ChunkPos(x,z);
                        if (!local.contains(pos) && seen.add(pos)) action.accept(pos);
                    }
        }

        public Vec3 trackingEye(Vec3 body, ChunkPos chunk) {
            if (local.contains(chunk)) return body;
            return portals.stream().filter(c -> Math.abs(c.x-chunk.x)<=RADIUS && Math.abs(c.z-chunk.z)<=RADIUS)
                    .map(c -> new Vec3(c.getMiddleBlockX()+.5,body.y,c.getMiddleBlockZ()+.5))
                    .min(java.util.Comparator.comparingDouble(p -> p.distanceToSqr(
                            new Vec3(chunk.getMiddleBlockX()+.5,body.y,chunk.getMiddleBlockZ()+.5)))).orElse(body);
        }
    }
}
