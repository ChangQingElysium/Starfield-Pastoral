package com.stardew.craft.npc.runtime;

import com.stardew.craft.port.PortLevels;
import com.stardew.craft.server.ServerScopedState;
import com.stardew.craft.entity.npc.StardewNpcEntity;
import com.stardew.craft.mixin.PathNavigationSpeedAccessor;
import net.minecraft.core.BlockPos;
import com.stardew.craft.interior.InteriorRegionRegistry;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;

import java.util.ArrayList;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Set;

/**
 * Off-screen level of detail for daily-schedule walking.
 *
 * <p>An NPC no player can see does not need collision physics to keep its schedule. While a schedule NPC is out of
 * sight, its entity skips {@code LivingEntity.aiStep} (navigation steering, travel, entity pushing) and this class
 * moves it along the path its navigation already found, at the average ground speed that steering would reach. The
 * schedule executor, doors, chunk leases and every other system still run as before and see a real entity at a
 * real position. When a player comes into range the entity is settled on its floor and normal physics resumes on
 * the same path.
 *
 * <p>"Out of sight" is conservative: an NPC is watched when any player is within {@link #NEAR_BLOCKS} blocks, or
 * when a player shares its fixed-interior region (outdoors counts as one region) and is within the server view
 * distance plus one chunk. Spectators see across regions. Off by default until its route safety checks are verified;
 * enable with {@code -Dstardewcraft.npcOffscreenLod=true} or {@code STARDEWCRAFT_NPC_OFFSCREEN_LOD=true}.
 */
public final class NpcOffscreenLod {
    public static final boolean ENABLED = "true".equalsIgnoreCase(System.getProperty("stardewcraft.npcOffscreenLod",
            System.getenv().getOrDefault("STARDEWCRAFT_NPC_OFFSCREEN_LOD", "false")));
    private static final double NEAR_BLOCKS = 24.0D;
    /** Extra distance before a watched NPC is released again, so it does not flap at the edge. */
    private static final double RELEASE_MARGIN = 16.0D;
    /** Ground steering on friction-0.6 floors: displacement per tick = 2.2026 * (attribute * modifier)^2. */
    private static final double SPEED_FACTOR = 0.216D / (0.6D * 0.6D * 0.6D) / (1.0D - 0.91D * 0.6D);

    private static final Set<StardewNpcEntity> DORMANT = ServerScopedState.track("NpcOffscreenLod.DORMANT", Collections.newSetFromMap(new IdentityHashMap<>()));
    private static final Set<StardewNpcEntity> WATCHED = ServerScopedState.track("NpcOffscreenLod.WATCHED", Collections.newSetFromMap(new IdentityHashMap<>()));
    /** Schedule NPCs whose plan ran this tick; any other dormant NPC is now owned by another controller. */
    private static final Set<StardewNpcEntity> PLANNED = ServerScopedState.track("NpcOffscreenLod.PLANNED", Collections.newSetFromMap(new IdentityHashMap<>()));
    /**
     * Last place a dormant NPC stood that was checked to fit its body on a floor: the position it went dormant at, or
     * the last path node it reached. Waking puts it back there, never between two nodes (inside a stair or mid-drop).
     */
    private static final java.util.Map<StardewNpcEntity, Anchor> ANCHORS = new IdentityHashMap<>();
    /** NPCs that met an obstacle on their path; full physics and navigation own them until the given tick. */
    private static final java.util.Map<StardewNpcEntity, Long> HELD_AWAKE = new IdentityHashMap<>();
    private static final int HOLD_AWAKE_TICKS = 200;
    /** Counters for the bench probe and tests. */
    public static long blockedNodes, wakesAtAnchor;

    private static final class Anchor {
        Vec3 standing;
        /** Path and node index already checked, so each node is checked once when the NPC heads into it. */
        Path checkedPath;
        int checkedIndex = -1;

        Anchor(Vec3 standing) {
            this.standing = standing;
        }
    }

    private static ServerLevel viewersLevel;
    private static long viewersTick = Long.MIN_VALUE;
    private static final List<Viewer> VIEWERS = ServerScopedState.track("NpcOffscreenLod.VIEWERS", new ArrayList<>());

    private record Viewer(double x, double y, double z, String interior, boolean spectator) {}

    private NpcOffscreenLod() {}

    /** Whether the entity should skip its physics step this tick. Read by the entity mixin. */
    public static boolean dormant(StardewNpcEntity npc) {
        return !DORMANT.isEmpty() && DORMANT.contains(npc);
    }

    /**
     * Called once per schedule-driven NPC per tick, after its plan step ran. Moves an unwatched NPC along its path
     * and settles a newly watched one.
     */
    public static void afterPlanTick(ServerLevel level, StardewNpcEntity npc) {
        if (!ENABLED) return;
        PLANNED.add(npc);
        if (watched(level, npc) || heldAwake(level, npc)) {
            wake(level, npc);
            return;
        }
        becomeDormant(level, npc);
        advance(level, npc);
    }

    /**
     * An NPC the schedule executor holds in place this tick (no schedule leg, pathing disabled, activity at a
     * workpoint). Out of sight it does not need gravity or collision either.
     */
    public static void afterStationaryTick(ServerLevel level, StardewNpcEntity npc) {
        if (!ENABLED) return;
        PLANNED.add(npc);
        if (watched(level, npc) || heldAwake(level, npc)) {
            wake(level, npc);
            return;
        }
        becomeDormant(level, npc);
        npc.setDeltaMovement(Vec3.ZERO);
    }

    private static void becomeDormant(ServerLevel level, StardewNpcEntity npc) {
        if (DORMANT.add(npc)) ANCHORS.put(npc, new Anchor(npc.position()));
    }

    private static boolean heldAwake(ServerLevel level, StardewNpcEntity npc) {
        Long until = HELD_AWAKE.isEmpty() ? null : HELD_AWAKE.get(npc);
        if (until == null) return false;
        if (level.getGameTime() < until) return true;
        HELD_AWAKE.remove(npc);
        return false;
    }

    /** A resting NPC skipped its plan pass this tick but stays out of sight and dormant. */
    static void keepDormant(StardewNpcEntity npc) {
        PLANNED.add(npc);
    }

    public static void beginTick() {
        PLANNED.clear();
    }

    /**
     * Any NPC whose schedule plan did not run this tick (festival, dialogue, cutscene, no plan) gets full simulation
     * again. Entities that left the level are dropped so the identity sets do not retain them.
     */
    public static void endTick(ServerLevel level) {
        if (DORMANT.isEmpty() && WATCHED.isEmpty()) return;
        WATCHED.removeIf(npc -> npc.isRemoved() || npc.level() != level);
        HELD_AWAKE.keySet().removeIf(npc -> npc.isRemoved() || npc.level() != level);
        for (StardewNpcEntity npc : List.copyOf(DORMANT)) {
            if (npc.isRemoved() || npc.level() != level) { DORMANT.remove(npc); ANCHORS.remove(npc); }
            else if (!PLANNED.contains(npc)) wake(level, npc);
        }
    }

    public static void reset() {
        DORMANT.clear();
        WATCHED.clear();
        PLANNED.clear();
        ANCHORS.clear();
        HELD_AWAKE.clear();
        VIEWERS.clear();
        viewersLevel = null;
        viewersTick = Long.MIN_VALUE;
    }

    private static void wake(ServerLevel level, StardewNpcEntity npc) {
        if (!DORMANT.remove(npc)) return;
        Anchor anchor = ANCHORS.remove(npc);
        // Between two nodes the body may be inside a stair or above a drop. Return to the last checked standing
        // place; the path's next node is still the one it was heading to.
        if (anchor != null && anchor.standing.distanceToSqr(npc.position()) > 1.0E-6D
                && standable(level, npc, anchor.standing.x, anchor.standing.y, anchor.standing.z)) {
            npc.setPos(anchor.standing);
            wakesAtAnchor++;
        }
        NpcCentralMovementService.snapToSurface(level, npc);
        npc.setDeltaMovement(Vec3.ZERO);
        npc.setOnGround(true);
    }

    static boolean watched(ServerLevel level, StardewNpcEntity npc) {
        refreshViewers(level);
        boolean wasWatched = WATCHED.contains(npc);
        double view = (level.getServer().getPlayerList().getViewDistance() + 1) * 16.0D
                + (wasWatched ? RELEASE_MARGIN : 0.0D);
        double near = NEAR_BLOCKS + (wasWatched ? RELEASE_MARGIN : 0.0D);
        String interior = null;
        boolean seen = false;
        for (Viewer viewer : VIEWERS) {
            double dx = viewer.x - npc.getX(), dz = viewer.z - npc.getZ(), dy = viewer.y - npc.getY();
            double horizontal = dx * dx + dz * dz;
            if (horizontal + dy * dy <= near * near) { seen = true; break; }
            if (horizontal > view * view) continue;
            if (viewer.spectator) { seen = true; break; }
            if (interior == null) interior = InteriorRegionRegistry.fixedInteriorIdAt(npc.blockPosition());
            if (interior.equals(viewer.interior)) { seen = true; break; }
        }
        if (seen) WATCHED.add(npc);
        else WATCHED.remove(npc);
        return seen;
    }

    private static void refreshViewers(ServerLevel level) {
        long tick = level.getGameTime();
        if (level == viewersLevel && tick == viewersTick) return;
        viewersLevel = level;
        viewersTick = tick;
        VIEWERS.clear();
        for (ServerPlayer player : level.players()) {
            VIEWERS.add(new Viewer(player.getX(), player.getY(), player.getZ(),
                    InteriorRegionRegistry.fixedInteriorIdAt(player.blockPosition()), player.isSpectator()));
        }
    }

    /** Move along the current path at steering speed, node centre to node centre, standing on each node's floor. */
    private static void advance(ServerLevel level, StardewNpcEntity npc) {
        var navigation = npc.getNavigation();
        Path path = navigation.getPath();
        if (path == null || path.isDone()) {
            npc.setDeltaMovement(Vec3.ZERO);
            return;
        }
        double speed = ((PathNavigationSpeedAccessor) navigation).stardewcraft$speedModifier()
                * npc.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.MOVEMENT_SPEED);
        double budget = SPEED_FACTOR * speed * speed;
        double x = npc.getX(), y = npc.getY(), z = npc.getZ();
        float yaw = npc.getYRot();
        Anchor anchor = ANCHORS.computeIfAbsent(npc, ignored -> new Anchor(npc.position()));
        int index = path.getNextNodeIndex();
        while (budget > 0 && index < path.getNodeCount()) {
            var node = path.getNode(index);
            double nx = node.x + 0.5D, nz = node.z + 0.5D;
            double ny = floor(level, node.asBlockPos());
            if (anchor.checkedPath != path || anchor.checkedIndex != index) {
                // Terrain may have changed since the search, and a closed door or gate is not walkable without
                // physics. Never move into a node the body does not fit on; hand the NPC to full navigation.
                if (!standable(level, npc, nx, ny, nz)) {
                    blockedNodes++;
                    HELD_AWAKE.put(npc, level.getGameTime() + HOLD_AWAKE_TICKS);
                    path.setNextNodeIndex(index);
                    npc.setPos(x, y, z);
                    wake(level, npc);
                    return;
                }
                anchor.checkedPath = path;
                anchor.checkedIndex = index;
            }
            double dx = nx - x, dz = nz - z;
            double distance = Math.sqrt(dx * dx + dz * dz);
            if (distance > 1.0E-4D) yaw = (float) (Mth.atan2(dz, dx) * (180.0D / Math.PI)) - 90.0F;
            if (distance <= budget) {
                budget -= distance;
                x = nx; y = ny; z = nz;
                anchor.standing = new Vec3(nx, ny, nz);
                index++;
            } else {
                double t = budget / distance;
                x += dx * t;
                z += dz * t;
                y += (ny - y) * t;
                budget = 0;
            }
        }
        path.setNextNodeIndex(index);
        npc.setPos(x, y, z);
        npc.setYRot(yaw);
        npc.setYHeadRot(yaw);
        npc.setYBodyRot(yaw);
        npc.setDeltaMovement(Vec3.ZERO);
        npc.setOnGround(true);
    }

    /** The body fits at this position without touching any block, and stands on a collision surface. */
    static boolean standable(ServerLevel level, StardewNpcEntity npc, double x, double y, double z) {
        var box = npc.getDimensions(npc.getPose()).makeBoundingBox(x, y, z);
        if (!PortLevels.noBlockCollision(level, npc, box.deflate(1.0E-5D))) return false;
        var feet = new net.minecraft.world.phys.AABB(box.minX + 1.0E-3D, y - 0.0625D, box.minZ + 1.0E-3D,
                box.maxX - 1.0E-3D, y + 1.0E-4D, box.maxZ - 1.0E-3D);
        return !PortLevels.noBlockCollision(level, npc, feet);
    }

    /** Standing height in a path cell: a low shape in the cell itself (slab, carpet), else the top of the cell below. */
    private static double floor(ServerLevel level, BlockPos cell) {
        VoxelShape own = level.getBlockState(cell).getCollisionShape(level, cell);
        if (!own.isEmpty()) {
            double top = own.max(net.minecraft.core.Direction.Axis.Y);
            if (top <= 0.5625D) return cell.getY() + top;
        }
        BlockPos below = cell.below();
        VoxelShape support = level.getBlockState(below).getCollisionShape(level, below);
        if (support.isEmpty()) return cell.getY();
        double top = support.max(net.minecraft.core.Direction.Axis.Y);
        return top > 1.0D ? cell.getY() : below.getY() + top;
    }
}
