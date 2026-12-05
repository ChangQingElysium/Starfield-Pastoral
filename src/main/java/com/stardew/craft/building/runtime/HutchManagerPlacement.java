package com.stardew.craft.building.runtime;

import com.stardew.craft.block.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.phys.AABB;

/** The original manager replaced a wall brick. The new cabinet stands one cell in front. */
final class HutchManagerPlacement {
    private HutchManagerPlacement() {}

    static boolean legacy(BuildingRecord home) {
        return UtilityBuildings.SLIME_HUTCH.equals(home.family())
                && home.manager().equals(PrefabDefinitions.world(new BlockPos(10, 2, 9), BlockPos.ZERO,
                        home.anchor(), PrefabDefinitions.rotation(home.facing())));
    }

    static boolean removableObstruction(ServerLevel level, BuildingRecord home, BlockPos pos) {
        if (!legacy(home)) return false;
        var target = home.manager().relative(home.facing());
        if (!pos.equals(target) && !pos.equals(target.below())) return false;
        var state = level.getBlockState(pos);
        return !state.isAir() && !state.is(pos.equals(target) ? ModBlocks.SLIME_HUTCH_MANAGER.get() : ModBlocks.VIOLET_ASHLAR.get());
    }

    // Retry after chunk load, interrupted writes or removal of a player obstruction.
    static boolean migrate(ServerLevel level, BuildingWorldData data, BuildingRecord home) {
        if (!legacy(home) || !home.equals(data.find(home.id()))) return false;
        var wall = home.manager();
        var target = wall.relative(home.facing());
        if (!level.hasChunkAt(wall) || !level.hasChunkAt(target) || data.moveLift(home.id()) != null
                || data.transfer(home.id()) != null || BuildingRemovalJournal.get(level.getServer()).contains(home.id())
                || removableObstruction(level, home, target) || removableObstruction(level, home, target.below())) return false;
        var stone = ModBlocks.VIOLET_ASHLAR.get().defaultBlockState();
        var cabinet = PrefabDefinitions.managerState(home.family(), home.facing());
        var old = level.getBlockState(wall);
        if (!old.isAir() && !old.is(stone.getBlock()) && !old.is(cabinet.getBlock())) return false;
        if (!level.getEntitiesOfClass(LivingEntity.class, new AABB(target.below()).expandTowards(0, 1, 0)).isEmpty()) return false;
        BuildingProtection.transfer(() -> {
            level.setBlock(target.below(), stone, Block.UPDATE_ALL);
            level.setBlock(target, cabinet, Block.UPDATE_ALL);
            if (level.getBlockState(target).equals(cabinet) && level.getBlockState(target.below()).equals(stone))
                level.setBlock(wall, stone, Block.UPDATE_ALL);
        });
        return level.getBlockState(target).equals(cabinet) && level.getBlockState(target.below()).equals(stone)
                && level.getBlockState(wall).equals(stone) && data.advanceHutchManager(home, target);
    }
}
