package com.stardew.craft.building.runtime;

import com.stardew.craft.core.ModDimensions;
import com.stardew.craft.farm.FarmInstanceRegistry;
import com.stardew.craft.floor.SurfaceFloorData;
import com.stardew.craft.greenhouse.GreenhouseBuildings;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.phys.AABB;

/** Old completed moves have no source coordinates. Only repair an explicitly selected, intact floor imprint. */
public final class BuildingGroundRepair {
    private BuildingGroundRepair() {}

    public static int repair(ServerPlayer player, BlockPos target) {
        var level = player.serverLevel();
        if (level.dimension() != ModDimensions.STARDEW_VALLEY || player.isSpectator()) return 0;
        var farms = FarmInstanceRegistry.get(player.server);
        var owner = farms.getOwnerAt(target);
        var farm = owner == null ? null : farms.getFarm(owner);
        if (farm == null || !farm.isInitialized() || !farm.containsColumn(target)
                || !BuildingService.canManage(player.getUUID(), farm)) return 0;

        var cells = match(level, target);
        if (cells.isEmpty()) return 0;
        var buildings = BuildingWorldData.get(player.server);
        var floors = SurfaceFloorData.get(level);
        for (var pos : cells) {
            if (!farm.containsColumn(pos) || !level.mayInteract(player, pos)
                    || buildings.occupying(level.dimension().location(), pos) != null
                    || BuildingProtection.protects(level, pos) || !BuildingTransfer.isGround(level, pos.below())
                    || floors.at(pos.below()) != null || floors.at(pos) != null
                    || !level.getEntitiesOfClass(LivingEntity.class, new AABB(pos), e -> !e.isSpectator()).isEmpty()) return 0;
        }
        var soil = BuildingGround.originalSoil(level, farm, cells);
        if (soil.size() != cells.size()) return 0;
        for (var pos : cells) level.setBlock(pos, soil.get(pos), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
        return cells.size();
    }

    private static Set<BlockPos> match(ServerLevel level, BlockPos target) {
        if (!level.hasChunkAt(target) || !level.isEmptyBlock(target)) return Set.of();
        // Find a north-west corner instead of trying every possible origin in the farm.
        BlockPos corner = target;
        for (int i = 0; i < 64; i++) {
            if (!level.hasChunkAt(corner.north()) || !level.hasChunkAt(corner.west())) return Set.of();
            if (level.isEmptyBlock(corner.north())) corner = corner.north();
            else if (level.isEmptyBlock(corner.west())) corner = corner.west();
            else break;
        }
        for (var family : List.of(PrefabDefinitions.BARN, PrefabDefinitions.COOP,
                UtilityBuildings.STABLE, UtilityBuildings.CABIN, GreenhouseBuildings.FAMILY)) {
            if (!PrefabDefinitions.available(family)) continue;
            for (var tier : PrefabDefinitions.get(family).tiers()) {
                var bottom = PrefabDefinitions.template(level, tier).cells().stream()
                        .filter(c -> c.pos().getY() == tier.anchor().getY() && !c.state().isAir())
                        .map(PrefabDefinitions.Cell::pos).toList();
                for (var rotation : Rotation.values()) {
                    var shape = bottom.stream().map(p -> p.rotate(rotation)).collect(Collectors.toSet());
                    for (var pivot : shape) {
                        if (shape.contains(pivot.north()) || shape.contains(pivot.west())) continue;
                        var origin = corner.subtract(pivot);
                        if (!shape.contains(target.subtract(origin))) continue;
                        var cells = new HashSet<BlockPos>();
                        for (var local : shape) cells.add(origin.offset(local));
                        if (exactImprint(level, cells)) return cells;
                    }
                }
            }
        }
        return Set.of();
    }

    // Check the entire outline, including detached hay patches in the small coops.
    private static boolean exactImprint(ServerLevel level, Set<BlockPos> cells) {
        for (var pos : cells) {
            if (!level.hasChunkAt(pos) || !level.isEmptyBlock(pos)) return false;
            for (var side : Direction.Plane.HORIZONTAL) {
                var edge = pos.relative(side);
                if (!cells.contains(edge) && (!level.hasChunkAt(edge) || level.isEmptyBlock(edge))) return false;
            }
        }
        return true;
    }
}
