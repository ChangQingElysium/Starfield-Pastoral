package com.stardew.craft.npc.runtime;

import com.stardew.craft.block.ModBlocks;
import com.stardew.craft.block.decor.PatioMotorcycleBlock;
import com.stardew.craft.block.decor.PatioMotorcycleBlock.Part;
import com.stardew.craft.building.runtime.BuildingProtection;
import com.stardew.craft.farm.FarmInstance;
import com.stardew.craft.farm.FarmInstanceRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.phys.AABB;

/** Farm.UpdatePatio installs the married host's scenery regardless of today's NPC schedule. */
public final class SpousePatioMotorcycle {
    private static final Part[] PARTS = Part.values();
    private SpousePatioMotorcycle() {}

    static BlockPos site(FarmInstance farm) {
        var corner = SpousePatio.corner(farm);
        return corner == null ? null : corner.offset(2, 0, 2);
    }

    static boolean readyForActivity(ServerLevel level, FarmInstance farm) {
        var center = site(farm);
        if (center == null) return false;
        // A once-per-morning decision also needs the wheel across the chunk boundary.
        level.getChunkAt(center.west());
        level.getChunkAt(center.east());
        SpousePatioScenery.refresh(level, farm);
        return center.equals(farm.patioMotorcycle());
    }

    private static boolean expected(ServerLevel level, BlockPos center, Part part) {
        var state = level.getBlockState(part.at(center));
        return state.is(ModBlocks.PATIO_MOTORCYCLE.get()) && state.getValue(PatioMotorcycleBlock.PART) == part;
    }

    private static boolean loaded(ServerLevel level, BlockPos body) {
        return level.hasChunkAt(body.west()) && level.hasChunkAt(body.east());
    }

    private static void remember(ServerLevel level, FarmInstance farm, BlockPos center) {
        if (java.util.Objects.equals(farm.patioMotorcycle(), center)) return;
        farm.setPatioMotorcycle(center);
        FarmInstanceRegistry.get(level.getServer()).setDirty();
    }

    private static void clear(ServerLevel level, BlockPos center) {
        for (var part : PARTS) {
            if (expected(level, center, part)) level.removeBlock(part.at(center), false);
        }
    }

    /** A deleted farm releases its slot; clean up even when its few fixture cells are unloaded. */
    static void removeFarm(ServerLevel level, FarmInstance farm) {
        if (level != null && farm.patioMotorcycle() != null) clear(level, farm.patioMotorcycle());
    }

    static void reconcile(ServerLevel level, FarmInstance farm, boolean marriedHost) {
        var center = site(farm);
        var previous = farm.patioMotorcycle();
        if (previous != null && (!marriedHost || !previous.equals(center))) {
            if (!loaded(level, previous)) return;
            clear(level, previous);
            remember(level, farm, null);
        }
        if (center == null || !loaded(level, center)) return;
        if (!marriedHost) {
            // Chunk data and SavedData can come from different save ticks after a crash.
            if (previous == null || !center.equals(previous)) clear(level, center);
            return;
        }

        boolean complete = true;
        for (var part : PARTS) {
            var pos = part.at(center);
            var matches = expected(level, center, part);
            boolean ground = pos.getY() == center.getY();
            if ((!matches && !level.isEmptyBlock(pos)) || BuildingProtection.protects(level, pos)
                    || ground && !level.getBlockState(pos.below()).isFaceSturdy(level, pos.below(), Direction.UP)) {
                clear(level, center);
                remember(level, farm, null);
                return;
            }
            complete &= matches;
        }
        if (!complete) {
            var space = net.minecraft.world.phys.AABB.of(net.minecraft.world.level.levelgen.structure.BoundingBox.fromCorners(center.west(), center.east().above()));
            if (!level.getEntitiesOfClass(LivingEntity.class, space, entity -> !entity.isSpectator()).isEmpty()) {
                clear(level, center);
                remember(level, farm, null);
                return;
            }
            for (var part : PARTS) {
                if (expected(level, center, part)) continue;
                var target = ModBlocks.PATIO_MOTORCYCLE.get().defaultBlockState().setValue(PatioMotorcycleBlock.PART, part);
                if (!level.setBlock(part.at(center), target, Block.UPDATE_ALL)) {
                    clear(level, center);
                    remember(level, farm, null);
                    return;
                }
            }
        }
        remember(level, farm, center);
    }
}
