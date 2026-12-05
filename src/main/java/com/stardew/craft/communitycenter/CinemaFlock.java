package com.stardew.craft.communitycenter;

import com.stardew.craft.StardewCraft;
import com.stardew.craft.communitycenter.state.CommunityCenterOwnership;
import com.stardew.craft.core.ModDimensions;
import com.stardew.craft.entity.ModEntities;
import com.stardew.craft.entity.passive.PerchFlightPath;
import com.stardew.craft.time.StardewTimeManager;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import com.stardew.craft.port.net.neoforged.fml.common.EventBusSubscriber;
import com.stardew.craft.port.net.neoforged.neoforge.event.tick.LevelTickEvent;

@EventBusSubscriber(modid = StardewCraft.MODID)
public final class CinemaFlock {
    static final BlockPos ORIGIN = CinemaAdmission.STORE.origin();
    static final AABB ROOM = new AABB(ORIGIN).minmax(new AABB(ORIGIN.offset(17,6,15)));
    record Audience(UUID farm, boolean roost) {}
    private static final Map<ServerPlayer, Audience> visitors = new WeakHashMap<>();
    private record Perch(double x, int supportY, double z) {}

    // First six are the quiet seats used after a screening. Coordinates are local to the community foyer.
    private static final List<Perch> PERCHES = List.of(
            new Perch(12.5,3,3.5), new Perch(1.6,3,5.6), new Perch(7.5,3,1.5),
            new Perch(14.85,1,10.55), new Perch(14.55,1,12.85), new Perch(4.5,3,1.5),
            new Perch(3.5,0,11.5), new Perch(4.5,0,7.5), new Perch(6.5,0,13.5),
            new Perch(10.5,0,9.5), new Perch(12.5,0,6.5), new Perch(15.5,0,13.5),
            new Perch(6.5,0,5.5), new Perch(10.5,0,13.5));
    private static final List<Vec3> AISLES = List.of(point(3.5,3.1,7.7), point(8.6,3.0,5.8),
            point(11,3.1,7.7), point(12.6,3.2,11.7), point(5.4,3.2,12.5));

    private CinemaFlock() {}

    private static Vec3 point(double x, double y, double z) {
        return Vec3.atLowerCornerOf(ORIGIN).add(x,y,z);
    }

    static Vec3 feet(ServerLevel level, int perch) {
        var site = PERCHES.get(perch);
        Vec3 p = point(site.x, site.supportY, site.z);
        var pos = BlockPos.containing(p);
        if (!level.isPositionEntityTicking(pos)) return null;
        double x = p.x - pos.getX(), z = p.z - pos.getZ();
        var shape = level.getBlockState(pos).getCollisionShape(level,pos);
        double top = Double.NEGATIVE_INFINITY;
        for (var box : shape.toAabbs()) {
            if (box.minX <= x && box.maxX >= x && box.minZ <= z && box.maxZ >= z) top = Math.max(top,box.maxY);
        }
        if (!Double.isFinite(top)) return null;
        var stand = p.add(0,top,0);
        return clear(level,stand) ? stand : null;
    }

    static boolean clear(ServerLevel level, Vec3 p) {
        var bounds = new AABB(p.x-.24,p.y+.012,p.z-.24,p.x+.24,p.y+.57,p.z+.24);
        return ROOM.contains(p) && level.hasChunkAt(BlockPos.containing(p))
                && !level.getBlockCollisions(null,bounds).iterator().hasNext();
    }

    static List<PerchFlightPath.Leg> route(ServerLevel level, Vec3 from, Vec3 to) {
        var bends = new ArrayList<>(AISLES);
        // A bird leaving a broad cabinet must lift off before it can descend past its edge.
        for (var feet : List.of(from,to)) {
            Vec3 above = new Vec3(feet.x, ORIGIN.getY()+4.35, feet.z);
            if (clear(level,above)) bends.add(above);
        }
        return PerchFlightPath.route(from,to,bends,p -> clear(level,p));
    }

    static Audience audienceFor(ServerPlayer player) {
        if (!player.isAlive() || !CinemaAdmission.STORE.inside(player) || !CinemaAdmission.STORE.hasVisit(player)) return null;
        return new Audience(CommunityCenterOwnership.progressKey(player.getUUID()), CinemaAuditorium.afterShow(player));
    }

    static boolean sees(ServerPlayer player, Audience audience) {
        return audience != null && audience.equals(visitors.get(player));
    }

    static boolean approached(ServerLevel level, Audience audience, Vec3 p) {
        for (var player : level.players()) {
            if (sees(player,audience) && player.position().subtract(p).horizontalDistanceSqr() < 200.*200/(64*64)) return true;
        }
        return false;
    }

    static List<Integer> free(ServerLevel level, Audience audience, List<CinemaBird> birds, boolean avoidPlayers) {
        List<Integer> result = new ArrayList<>();
        for (int i = 0; i < (audience.roost ? 6 : PERCHES.size()); i++) {
            int index = i;
            if (birds.stream().anyMatch(b -> audience.equals(b.audience) && b.perch == index)) continue;
            var feet = feet(level, index);
            if (feet != null && !(avoidPlayers && approached(level, audience, feet))) result.add(index);
        }
        return result;
    }

    @SubscribeEvent
    public static void tick(LevelTickEvent.Post event) {
        if (event.getLevel() instanceof ServerLevel level && level.dimension() == ModDimensions.STARDEW_VALLEY
                && level.getGameTime()%5 == 0) update(level);
    }

    static boolean hasLateOwl(int minutes, net.minecraft.util.RandomSource random) {
        return minutes > 21 * 60 && random.nextBoolean();
    }

    private static void add(ServerLevel level, Audience group, List<Integer> free, CinemaBird.Plumage plumage) {
        var bird = ModEntities.CINEMA_BIRD.get().create(level);
        if (bird == null) return;
        bird.arrive(group, free.remove(level.random.nextInt(free.size())), plumage);
        level.addFreshEntity(bird);
    }

    static void update(ServerLevel level) {
        Set<Audience> present = new HashSet<>();
        List<ServerPlayer> changed = new ArrayList<>();
        for (var player : level.players()) {
            Audience next = audienceFor(player);
            if (next != null) present.add(next);
            Audience last = next == null ? visitors.remove(player) : visitors.put(player,next);
            if (!Objects.equals(last,next)) changed.add(player);
        }
        visitors.keySet().removeIf(p -> p.serverLevel()!=level || p.isRemoved());
        var birds = level.getEntitiesOfClass(CinemaBird.class, ROOM);
        for (var bird : birds) if (!present.contains(bird.audience)) bird.discard();
        for (var group : present) {
            if (birds.stream().anyMatch(b -> group.equals(b.audience))) continue;
            var free = free(level,group,birds,false);
            var clock = StardewTimeManager.get();
            for (int i = 0; i < 2 + level.random.nextInt(3) && !free.isEmpty(); i++) {
                var type = clock.getCurrentSeason() == 2 ? CinemaBird.Plumage.CROW : CinemaBird.songbird(level.random.nextInt(4));
                add(level, group, free, type);
            }
            if (!free.isEmpty() && hasLateOwl(clock.getCurrentTime(), level.random)) {
                add(level, group, free, CinemaBird.Plumage.OWL);
            }
        }
        for (var player : changed) level.getChunkSource().move(player);
    }
}
