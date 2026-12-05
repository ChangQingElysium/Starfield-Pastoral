package com.stardew.craft.animal.runtime;

import com.stardew.craft.building.runtime.BuildingBounds;
import com.stardew.craft.building.runtime.BuildingWorldData;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.navigation.GroundPathNavigation;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.PathNavigationRegion;
import net.minecraft.world.level.pathfinder.PathFinder;
import net.minecraft.world.level.pathfinder.BlockPathTypes;
import net.minecraft.world.level.BlockGetter;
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
                // The 1.20.1 evaluator already clears its path type cache after each search.
                fixedRoom = null;
                if (!(animal.level() instanceof ServerLevel server)) return;
                var buildings = BuildingWorldData.peek(server.getServer());
                var resident = LivestockWorldData.get(server.getServer()).find(animal.getUUID());
                var home = buildings == null || resident == null ? null : buildings.find(resident.home());
                if (!LivestockHomes.suspended(buildings, home) && LivestockHomes.hasFixedFloor(home))
                    fixedRoom = LivestockHomes.bounds(home);
            }

            @Override public BlockPathTypes getBlockPathType(BlockGetter region, int x, int y, int z) {
                var type = super.getBlockPathType(region, x, y, z);
                // Ducks cross the bank only through their checked hop. A ground path
                // through the pond would bypass petting and strand them below the surface.
                if (type == BlockPathTypes.WATER && mob instanceof LivestockEntity bird && bird.isDuck())
                    return BlockPathTypes.FENCE;
                if (mob.level() instanceof ServerLevel server) {
                    var pos = new BlockPos(x, y, z);
                    // Exclude raised footholds during search so a valid aisle can still win.
                    // Leave open air alone: the evaluator also probes headroom.
                    if (fixedRoom != null && y > fixedRoom.min().getY() && fixedRoom.contains(pos)
                            && type == BlockPathTypes.WALKABLE) return BlockPathTypes.FENCE;
                    if (server.hasChunkAt(pos) && (LivestockHomes.onEquipment(server, pos)
                            || LivestockOutdoors.uprightPanel(server, pos)
                            || LivestockOutdoors.uprightPanel(server, pos.below()))) return BlockPathTypes.FENCE;
                }
                return type;
            }
        };
        nodeEvaluator.setCanPassDoors(true);
        return new PathFinder(nodeEvaluator, maxVisitedNodes);
    }
}
