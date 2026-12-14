package com.stardew.craft.gingerisland;

import com.stardew.craft.core.ModDimensions;
import com.stardew.craft.entity.ModEntities;
import com.stardew.craft.world.PlayerAreaEvictionService;
import java.nio.charset.StandardCharsets;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import com.stardew.craft.port.net.neoforged.fml.common.EventBusSubscriber;
import com.stardew.craft.port.net.neoforged.neoforge.event.tick.LevelTickEvent;

/** IslandSouth sprite 789, in the westbound opening next to the builder's south-facing perch. */
@EventBusSubscriber(modid="stardewcraft")
final class WestTurtlePassage {
    static final String KEY = "IslandSouth.west_turtle";
    static final BlockPos FEET = new BlockPos(156,60,1881);
    static final int WALK_TICKS = 160;
    private static final UUID ACTOR = UUID.nameUUIDFromBytes(KEY.getBytes(StandardCharsets.UTF_8));
    private static final Vec3 EAST = new Vec3(160.5,60,1881.5);

    @SubscribeEvent public static void tick(LevelTickEvent.Post event) {
        if (event.getLevel() instanceof ServerLevel sites && sites.dimension() == IslandInstanceSlots.DIMENSION) {
            instanceActors(sites);
            return;
        }
        if (!(event.getLevel() instanceof ServerLevel level) || level.dimension() != ModDimensions.STARDEW_VALLEY) return;
        if (level.isPositionEntityTicking(FEET) && level.areEntitiesLoaded(ChunkPos.asLong(FEET))) IslandParrotWorks.WEST.visit(level);
        if (level.players().stream().noneMatch(player -> nearBoundary(player.position()))
                || IslandParrotWorks.WEST.completed(level)) return;
        for (var player:level.players()) {
            var pos = player.position();
            // The dungeon is stacked under the island and has its own entrance and floor gates.
            if (pos.y < 0 && (VolcanoPassages.inside(player.blockPosition(), VolcanoPassages.ZERO)
                    || VolcanoFloorRooms.at(player.blockPosition()) != null)) continue;
            boolean inside = lockedFootprint(pos);
            if (!inside && !nearBoundary(pos)) continue;
            if (inside && player.isPassenger()) player.stopRiding();
            if (inside && player.isFallFlying()) player.stopFallFlying();
            PlayerAreaEvictionService.enforce(player,KEY,inside,EAST,null);
        }
    }

    // Remember the approach on the lower beach and in the water as well as at the turtle.
    static boolean nearBoundary(Vec3 pos) {
        return pos.x >= 56 && pos.x < 166 && pos.z >= 1752 && pos.z < 1960;
    }

    static boolean lockedFootprint(Vec3 pos) {
        if (pos.x < 64 || pos.z < 1760 || pos.z >= 1952) return false;
        if (NorthDigSiteBridge.locked(pos)) return false;
        if (pos.z < 1832) return pos.x < 124;
        return pos.z >= 1877 && pos.z < 1886 ? pos.x < 155.5 : pos.x < 158;
    }

    static boolean actorReady(ServerLevel level) {
        return level.getEntity(ACTOR) instanceof GiantTurtleEntity turtle && KEY.equals(turtle.gateKey()) && !turtle.isWalking();
    }

    /**
     * Instance sites show their own gate turtle. IslandInstanceSlots.guardVisitor already holds the
     * western footprint there. Once the site's farm has paid, a waiting turtle walks off.
     */
    private static void instanceActors(ServerLevel level) {
        if (level.getGameTime() % 10 != 0) return;
        var slots = IslandInstanceSlots.get(level.getServer());
        var registry = com.stardew.craft.farm.FarmInstanceRegistry.get(level.getServer());
        var seen = new java.util.HashSet<BlockPos>();
        for (var player : level.players()) {
            var at = player.blockPosition();
            var owner = slots.owner(at);
            var offset = IslandInstanceSlots.translation(level, at);
            if (owner.isEmpty() || !seen.add(offset)) continue;
            var feet = FEET.offset(offset);
            if (!level.isPositionEntityTicking(feet) || !level.areEntitiesLoaded(ChunkPos.asLong(feet))) continue;
            var host = registry.getFarmByInstanceId(owner.get());
            if (host == null) continue;
            var id = UUID.nameUUIDFromBytes((KEY + "/" + owner.get()).getBytes(StandardCharsets.UTF_8));
            boolean paid = IslandParrotWorks.WEST.completed(host);
            if (paid && level.getEntity(id) instanceof GiantTurtleEntity turtle && KEY.equals(turtle.gateKey())) {
                turtle.setWalking(true);
                continue;
            }
            reconcile(level, feet, id, paid);
        }
    }

    static void reconcile(ServerLevel level,boolean paid) {
        // Instance sites are reconciled per offset in instanceActors; slot 0 sits at the authored coordinates.
        if (level.dimension() != IslandInstanceSlots.DIMENSION) reconcile(level, FEET, ACTOR, paid);
    }

    private static void reconcile(ServerLevel level, BlockPos feet, UUID actor, boolean paid) {
        var existing=level.getEntity(actor);
        if (existing!=null) {
            if (paid && existing instanceof GiantTurtleEntity turtle && KEY.equals(turtle.gateKey()) && !turtle.isWalking())
                turtle.discard();
            return;
        }
        if (paid || !level.getBlockState(feet.below()).isFaceSturdy(level,feet.below(),Direction.UP)) return;
        var bounds=GiantTurtleBounds.at(feet.getX()+.5,feet.getY(),feet.getZ()+.5,90);
        if (level.getBlockCollisions(null,bounds).iterator().hasNext()) return;
        var turtle=ModEntities.GINGER_GIANT_TURTLE.get().create(level);
        if (turtle==null) return;
        turtle.setUUID(actor);
        turtle.setGateKey(KEY);
        turtle.moveTo(feet.getX()+.5,feet.getY(),feet.getZ()+.5,90,0);
        level.addFreshEntity(turtle);
    }

    static void wake(ServerLevel level) {
        if (level.getEntity(ACTOR) instanceof GiantTurtleEntity turtle && KEY.equals(turtle.gateKey())) turtle.setWalking(true);
    }
    private WestTurtlePassage() {}
}
