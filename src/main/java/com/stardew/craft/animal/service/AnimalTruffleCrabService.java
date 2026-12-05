package com.stardew.craft.animal.service;

import com.stardew.craft.port.PortLevels;
import com.stardew.craft.entity.ModEntities;
import com.stardew.craft.event.MineMonsterSpawnHandler;
import java.util.ArrayDeque;
import java.util.HashSet;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

public final class AnimalTruffleCrabService {
    private static final Direction[] NEIGHBORS = {Direction.NORTH, Direction.EAST, Direction.SOUTH, Direction.WEST};

    private AnimalTruffleCrabService() {}

    public static boolean spawnNear(ServerLevel level, BlockPos anchor) {
        return spawnNear(level, anchor, pos -> true);
    }

    /** Utility.recursiveFindOpenTileForCharacter limits the number of examined tiles, not the radius. */
    public static boolean spawnNear(ServerLevel level, BlockPos anchor, Predicate<BlockPos> allowed) {
        var queue = new ArrayDeque<BlockPos>();
        var seen = new HashSet<BlockPos>();
        queue.add(anchor);
        seen.add(anchor);
        for (int checked = 0; checked < 50 && !queue.isEmpty(); checked++) {
            var pos = queue.remove();
            if (!level.hasChunkAt(pos) || !allowed.test(pos)
                    || !level.getFluidState(pos).isEmpty()
                    || !level.getBlockState(pos.below()).isFaceSturdy(level, pos.below(), Direction.UP)) continue;
            var feet = Vec3.atBottomCenterOf(pos);
            var body = ModEntities.TRUFFLE_CRAB.get().getDimensions().makeBoundingBox(feet);
            if (!PortLevels.noBlockCollision(level, null, body)) continue;
            // An offscreen pig still occupies the starting tile even without a live projection.
            if (!pos.equals(anchor) && level.getEntitiesOfClass(Entity.class, body, Entity::isAlive).isEmpty()) {
                return MineMonsterSpawnHandler.spawnConfiguredMonster(level, "truffle_crab", feet, 0, 1,
                        mob -> mob.setPersistenceRequired()) != null;
            }
            for (var direction : NEIGHBORS) {
                var next = pos.relative(direction);
                if (seen.add(next)) queue.add(next);
            }
        }
        return false;
    }
}
