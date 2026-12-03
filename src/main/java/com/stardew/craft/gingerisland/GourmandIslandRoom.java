package com.stardew.craft.gingerisland;

import com.stardew.craft.block.ModBlocks;
import com.stardew.craft.block.decor.MapDecorStaticBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** The west hill contains the complete room, reached on foot down the original garden entrance. */
public final class GourmandIslandRoom {
    static final BlockPos OLD_SEAT = new BlockPos(146, 59, 1866);
    private static final BlockPos ORIGIN = new BlockPos(139, 50, 1853);
    static final Vec3 SEAT = new Vec3(146, 54.125, 1860.5);
    private static final ResourceLocation DATA = id("gourmand_west_room");

    private static ResourceLocation id(String name) {
        return ResourceLocation.fromNamespaceAndPath("stardewcraft", name);
    }

    static boolean indoors(BlockPos at) {
        return at.getX() >= ORIGIN.getX() && at.getX() < ORIGIN.getX()+14
                && at.getZ() >= ORIGIN.getZ() && at.getZ() < ORIGIN.getZ()+21
                && at.getY() >= ORIGIN.getY() && at.getY() < 60;
    }

    public static boolean fishingPond(ServerLevel level, BlockPos floatPos) {
        if (floatPos == null) return false;
        if (level.dimension() == IslandInstanceSlots.DIMENSION)
            return indoors(IslandInstanceSlots.local(floatPos))
                    && IslandContext.farm(level,floatPos).filter(IslandParrotWorks.HOUSE::completed).isPresent();
        return level.dimension() == com.stardew.craft.core.ModDimensions.STARDEW_VALLEY && indoors(floatPos) && installed(level);
    }

    // The authored hill has an open two-wide stair even before Island_House_Cave is unlocked.
    static void updateMouth(ServerLevel level, BlockPos offset, boolean open) {
        BlockPos sill = offset.offset(145, 60, 1874);
        if (!level.hasChunkAt(sill)) return;
        var storage = level.getServer().getCommandStorage();
        var key = id("gourmand_mouth/" + level.dimension().location().getPath() + "/" + sill.asLong());
        var record = storage.get(key);
        boolean sealed = record.getBoolean("sealed");
        if (open && !sealed) return;
        var earth = ModBlocks.DIRT.get();
        var cells = BlockPos.betweenClosed(sill, sill.east().above());
        if (open) {
            for (var pos : cells) {
                if (level.getBlockState(pos).is(earth) && level.getBlockEntity(pos) == null)
                    level.setBlockAndUpdate(pos, Blocks.AIR.defaultBlockState());
            }
            storage.set(key, new CompoundTag());
            return;
        }
        // Only recognize the original hillside aperture, never fill an unrelated excavation.
        for (var foot : new BlockPos[]{sill, sill.east()}) {
            var step = level.getBlockState(foot.below());
            if (!step.is(Blocks.MUD_BRICK_STAIRS) && !step.is(ModBlocks.DIRT_STAIRS.get())) return;
        }
        if (!level.getBlockState(sill.west()).is(earth) || !level.getBlockState(sill.east(2)).is(earth)) return;
        boolean missing = false;
        for (var pos : cells) {
            if (level.isEmptyBlock(pos)) missing = true;
            else if (!sealed || !level.getBlockState(pos).is(earth)) return;
        }
        if (!missing || !level.getEntities((Entity)null, new AABB(sill).minmax(new AABB(sill.east().above())),
                entity -> !entity.isSpectator()).isEmpty()) return;
        for (var pos : cells) if (level.isEmptyBlock(pos))
            level.setBlockAndUpdate(pos, earth.defaultBlockState());
        if (!sealed) {
            var marker = new CompoundTag();
            marker.putBoolean("sealed", true);
            storage.set(key, marker);
        }
    }

    static boolean installed(ServerLevel level) {
        return level.getServer().getCommandStorage().get(DATA).getBoolean("fitted");
    }

    static boolean fit(ServerLevel level) {
        var storage = level.getServer().getCommandStorage();
        var status = storage.get(DATA);
        if (status.getBoolean("fitted")) {
            if (!status.getBoolean("earthMouth")) restoreEarthMouth(level, status);
            return true;
        }
        var before = level.getStructureManager().get(id("ginger_island/gourmand_before"));
        var after = level.getStructureManager().get(id("ginger_island/gourmand_fitted"));
        var biome = level.registryAccess().registryOrThrow(Registries.BIOME).getHolder(GourmandCavePlacement.BIOME);
        if (before.isEmpty() || after.isEmpty() || biome.isEmpty()
                || !level.hasChunksAt(ORIGIN, ORIGIN.offset(13, 12, 21))) return false;
        var baseline = ResortRestoration.states(level, before.get());
        var target = ResortRestoration.states(level, after.get());
        if (baseline.isEmpty() || !baseline.keySet().equals(target.keySet())) return false;

        var oldFrogs = level.getEntitiesOfClass(GourmandEntity.class, new AABB(OLD_SEAT).inflate(1),
                frog -> frog.position().distanceToSqr(Vec3.atLowerCornerOf(OLD_SEAT)) < 1);
        if (oldFrogs.size() > 1) return false;
        var occupants = level.getEntities((Entity)null, new AABB(ORIGIN).expandTowards(13, 11, 21),
                e -> !e.isSpectator() && !oldFrogs.contains(e));
        for (var cell : target.entrySet()) {
            var pos = ORIGIN.offset(cell.getKey());
            var actual = level.getBlockState(pos);
            if (actual == cell.getValue()) continue;
            var original = baseline.get(cell.getKey());
            // Valley loading selects a cosmetic variant for ordinary authored dirt.
            boolean sameDirt = original.is(ModBlocks.DIRT.get()) && actual.is(ModBlocks.DIRT.get());
            if ((!sameDirt && actual != original) || level.getBlockEntity(pos) != null) return false;
            if (!cell.getValue().getCollisionShape(level, pos).isEmpty()
                    && occupants.stream().anyMatch(e -> e.getBoundingBox().intersects(new AABB(pos)))) return false;
        }
        MapDecorStaticBlock.runWithDropsSuppressed(() -> target.forEach((offset, state) -> {
            var pos = ORIGIN.offset(offset);
            if (level.getBlockState(pos) != state) MapDecorStaticBlock.replaceStructureCell(level, pos, state,
                    Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
        }));
        GourmandCavePlacement.tintWater(level, new BoundingBox(140, 48, 1860, 151, 59, 1867),
                biome.get(), previous -> true);
        for (var frog : oldFrogs) frog.moveTo(SEAT.x, SEAT.y, SEAT.z, 0, 0);
        var marker = new CompoundTag();
        marker.putBoolean("fitted", true);
        marker.putBoolean("earthMouth", true);
        storage.set(DATA, marker);
        return true;
    }

    /** Only replace the old lining and original stair states. Keep edits made since installation. */
    private static void restoreEarthMouth(ServerLevel level, CompoundTag status) {
        var template = level.getStructureManager().get(id("ginger_island/gourmand_mouth"));
        if (template.isEmpty()) return;
        var cells = ResortRestoration.states(level, template.get());
        if (cells.isEmpty() || cells.keySet().stream().anyMatch(offset -> !level.hasChunkAt(ORIGIN.offset(offset)))) return;
        cells.forEach((offset, next) -> {
            var pos = ORIGIN.offset(offset);
            var previous = next.is(ModBlocks.DIRT_STAIRS.get())
                    ? Blocks.MUD_BRICK_STAIRS.withPropertiesOf(next)
                    : ModBlocks.MINE_EARTH_DARK_WALL.get().defaultBlockState();
            if (level.getBlockState(pos) == previous && level.getBlockEntity(pos) == null)
                level.setBlock(pos, next, Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
        });
        var updated = status.copy();
        updated.putBoolean("earthMouth", true);
        level.getServer().getCommandStorage().set(DATA, updated);
    }

    private GourmandIslandRoom() {}
}
