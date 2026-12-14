package com.stardew.craft.entity.passive;

import com.stardew.craft.StardewCraft;
import com.stardew.craft.api.v1.world.StardewLocation;
import com.stardew.craft.api.v1.world.StardewLocations;
import com.stardew.craft.api.v1.world.StardewRegion;
import com.stardew.craft.core.FarmAreaResolver;
import com.stardew.craft.farm.FarmInstance;
import com.stardew.craft.farm.FarmChoreTiles;
import com.stardew.craft.world.WorldRegionRegistry;
import java.util.List;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.AABB;

record OutdoorHabitat(StardewLocation place, FarmInstance farm) {
    boolean contains(ServerLevel world, BlockPos pos) {
        return farm != null ? farm.containsColumn(pos) : StardewLocations.find(world,pos).filter(place::equals).isPresent();
    }

    List<StardewRegion.Box> boxes() {
        if (farm != null) return List.of(new StardewRegion.Box(farm.getFarmBoundsMin(), farm.getFarmBoundsMax()));
        var boxes = WorldRegionRegistry.forLocation(place.id()).stream().flatMap(region -> region.includes().stream()).toList();
        return boxes.isEmpty() ? List.of(new StardewRegion.Box(place.min(), place.max())) : boxes;
    }

    static OutdoorHabitat at(ServerLevel world, BlockPos pos) {
        var place = StardewLocations.find(world,pos).orElse(null);
        if (place != null && place.indoor()) return null;
        if (place != null && place.id().getNamespace().equals(StardewCraft.MODID)) {
            switch (place.id().getPath()) {
                case "forest", "mountain", "backwoods", "bus_stop", "secret_woods", "railroad", "town", "desert" -> {
                    return new OutdoorHabitat(place,null);
                }
            }
        }
        var farm = FarmAreaResolver.getFarmAt(pos);
        return farm != null && FarmChoreTiles.outdoors(world, farm, pos) ? new OutdoorHabitat(null, farm) : null;
    }

    static boolean aboveCritterLimit(ServerLevel world, AABB bounds, Predicate<BlockPos> area, int season) {
        int count = world.getEntitiesOfClass(GroundBirdEntity.class, bounds, b -> area.test(b.blockPosition())).size();
        count += world.getEntitiesOfClass(WoodpeckerEntity.class, bounds, b -> area.test(b.blockPosition())).size();
        count += world.getEntitiesOfClass(BushRunner.class, bounds, r -> area.test(r.blockPosition())).size();
        count += world.getEntitiesOfClass(WoodlandSquirrel.class, bounds, squirrel -> area.test(squirrel.blockPosition())).size();
        count += world.getEntitiesOfClass(WildFrog.class, bounds, frog -> area.test(frog.blockPosition())).size();
        count += world.getEntitiesOfClass(FieldButterfly.class, bounds, butterfly -> area.test(butterfly.blockPosition())).size();
        count += world.getEntitiesOfClass(AmbientFirefly.class, bounds, light -> area.test(light.blockPosition())).size();
        var sky = new AABB(bounds.minX, world.getMinBuildHeight(), bounds.minZ, bounds.maxX, world.getMaxBuildHeight(), bounds.maxZ);
        count += world.getEntitiesOfClass(NightOwl.class, sky, owl -> owl.mapAnchor() != null && area.test(owl.mapAnchor())).size();
        return count > (season == 1 ? 20 : 10);
    }
}
