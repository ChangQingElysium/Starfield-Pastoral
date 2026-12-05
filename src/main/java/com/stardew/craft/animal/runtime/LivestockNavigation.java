package com.stardew.craft.animal.runtime;

import com.stardew.craft.building.runtime.BuildingBounds;
import com.stardew.craft.building.runtime.BuildingWorldData;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.navigation.GroundPathNavigation;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.PathNavigationRegion;
import net.minecraft.world.level.pathfinder.PathFinder;
import net.minecraft.world.level.pathfinder.PathType;
import net.minecraft.world.level.pathfinder.PathfindingContext;
import net.minecraft.world.level.pathfinder.WalkNodeEvaluator;

/** Price the route while searching so a shorter path over a trough cannot hide a usable aisle. */
final class LivestockNavigation extends GroundPathNavigation {
    LivestockNavigation(Mob animal, Level level) {
        super(animal, level);
    }

    @Override protected PathFinder createPathFinder(int maxVisitedNodes) {
        nodeEvaluator = new WalkNodeEvaluator() {
            private BuildingBounds fixedRoom;

            @Override public void prepare(PathNavigationRegion region, Mob animal) {
                super.prepare(region, animal);
                // Transfers and edits before a chunk starts ticking can leave the world's
                // path cache describing yesterday's wall, pond or floor. Share classifications
                // within this search only. The next route reads the current blocks again.
                currentContext = new PathfindingContext(region, animal) {
                    private final Long2ObjectOpenHashMap<PathType> types = new Long2ObjectOpenHashMap<>();
                    @Override public PathType getPathTypeFromState(int x, int y, int z) {
                        long key = BlockPos.asLong(x, y, z);
                        var cached = types.get(key);
                        if (cached != null) return cached;
                        var type = WalkNodeEvaluator.getPathTypeFromState(region, new BlockPos(x, y, z));
                        types.put(key, type);
                        return type;
                    }
                };
                fixedRoom = null;
                if (!(animal.level() instanceof ServerLevel server)) return;
                var buildings = BuildingWorldData.peek(server.getServer());
                var resident = LivestockWorldData.get(server.getServer()).find(animal.getUUID());
                var home = buildings == null || resident == null ? null : buildings.find(resident.home());
                if (!LivestockHomes.suspended(buildings, home) && LivestockHomes.hasFixedFloor(home))
                    fixedRoom = LivestockHomes.bounds(home);
            }

            @Override public PathType getPathType(PathfindingContext context, int x, int y, int z) {
                var type = super.getPathType(context, x, y, z);
                // Ducks cross the bank only through their checked hop. A ground path
                // through the pond would bypass petting and strand them below the surface.
                if (type == PathType.WATER && mob instanceof LivestockEntity bird && bird.isDuck())
                    return PathType.FENCE;
                if (mob.level() instanceof ServerLevel server) {
                    var pos = new BlockPos(x, y, z);
                    // Exclude raised footholds during search so a valid aisle can still win.
                    // Leave open air alone: the evaluator also probes headroom.
                    if (fixedRoom != null && y > fixedRoom.min().getY() && fixedRoom.contains(pos)
                            && type == PathType.WALKABLE) return PathType.FENCE;
                    if (server.hasChunkAt(pos) && (LivestockHomes.onEquipment(server, pos)
                            || LivestockOutdoors.uprightPanel(server, pos)
                            || LivestockOutdoors.uprightPanel(server, pos.below()))) return PathType.FENCE;
                }
                return type;
            }
        };
        nodeEvaluator.setCanPassDoors(true);
        return new PathFinder(nodeEvaluator, maxVisitedNodes);
    }
}
