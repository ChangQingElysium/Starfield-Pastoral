package com.stardew.craft.gingerisland;

import java.util.ArrayList;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraft.world.phys.AABB;

/** Explicit builder installation into empty, already-loaded space; never runs on world load. */
public final class GourmandCavePlacement {
    public static final ResourceLocation TEMPLATE = ResourceLocation.fromNamespaceAndPath(
            "stardewcraft", "ginger_island/gourmand_cave");
    public static final ResourceKey<Biome> BIOME = ResourceKey.create(Registries.BIOME,
            ResourceLocation.fromNamespaceAndPath("stardewcraft", "gourmand_cave"));
    public static final BlockPos PIVOT = new BlockPos(7, 0, 8);
    public enum Result { PLACED, BLOCKED, UNLOADED, OUTSIDE_WORLD, MISSING_RESOURCE, FAILED }

    private GourmandCavePlacement() {}

    public static StructurePlaceSettings settings(Rotation rotation) {
        return new StructurePlaceSettings().setRotation(rotation).setRotationPivot(PIVOT);
    }

    public static BlockPos entrance(BlockPos origin, Rotation rotation) {
        return origin.offset(StructureTemplate.calculateRelativePosition(settings(rotation), new BlockPos(6, 4, 16)));
    }

    /** Biomes occupy four-block cubes; include every affected cube in the protection check. */
    public static BoundingBox protectedBounds(BlockPos origin, Rotation rotation) {
        BlockPos a = origin.offset(StructureTemplate.calculateRelativePosition(settings(rotation), BlockPos.ZERO));
        BlockPos b = origin.offset(StructureTemplate.calculateRelativePosition(settings(rotation), new BlockPos(13, 11, 16)));
        return new BoundingBox(Math.floorDiv(Math.min(a.getX(), b.getX()), 4) * 4,
                Math.floorDiv(Math.min(a.getY(), b.getY()), 4) * 4,
                Math.floorDiv(Math.min(a.getZ(), b.getZ()), 4) * 4,
                Math.floorDiv(Math.max(a.getX(), b.getX()), 4) * 4 + 3,
                Math.floorDiv(Math.max(a.getY(), b.getY()), 4) * 4 + 3,
                Math.floorDiv(Math.max(a.getZ(), b.getZ()), 4) * 4 + 3);
    }

    public static Result place(ServerLevel level, BlockPos origin, Rotation rotation) {
        var template = level.getStructureManager().get(TEMPLATE).orElse(null);
        var biome = level.registryAccess().registryOrThrow(Registries.BIOME).getHolder(BIOME).orElse(null);
        if (template == null || biome == null || !template.getSize().equals(new BlockPos(14, 12, 17)))
            return Result.MISSING_RESOURCE;
        BoundingBox box = protectedBounds(origin, rotation);
        if (box.minY() < level.getMinBuildHeight() || box.maxY() >= level.getMaxBuildHeight()
                || !level.getWorldBorder().isWithinBounds(new BlockPos(box.minX(), box.minY(), box.minZ()))
                || !level.getWorldBorder().isWithinBounds(new BlockPos(box.maxX(), box.maxY(), box.maxZ())))
            return Result.OUTSIDE_WORLD;
        // Check all chunks before reading any block, including the biome-cell margin.
        for (int x = box.minX() >> 4; x <= box.maxX() >> 4; x++)
            for (int z = box.minZ() >> 4; z <= box.maxZ() >> 4; z++)
                if (!level.hasChunk(x, z)) return Result.UNLOADED;
        for (BlockPos p : BlockPos.betweenClosed(box.minX(), box.minY(), box.minZ(), box.maxX(), box.maxY(), box.maxZ()))
            if (!level.getBlockState(p).isAir() || level.getBlockEntity(p) != null) return Result.BLOCKED;
        if (!level.getEntities(null, new AABB(box.minX(), box.minY(), box.minZ(),
                box.maxX() + 1, box.maxY() + 1, box.maxZ() + 1)).isEmpty()) return Result.BLOCKED;
        if (!template.placeInWorld(level, origin, origin, settings(rotation), level.random, 3)) return Result.FAILED;
        tintWater(level, box, biome, previous -> true);
        return Result.PLACED;
    }

    static void tintWater(ServerLevel level, BoundingBox box, Holder<Biome> biome,
            java.util.function.Predicate<Holder<Biome>> replace) {
        var changed = new ArrayList<ChunkAccess>();
        for (int cx = box.minX() >> 4; cx <= box.maxX() >> 4; cx++) {
            for (int cz = box.minZ() >> 4; cz <= box.maxZ() >> 4; cz++) {
                LevelChunk chunk = level.getChunk(cx, cz);
                chunk.fillBiomesFromNoise((qx, qy, qz, sampler) -> {
                    var previous = chunk.getNoiseBiome(qx, qy, qz);
                    return box.isInside(qx * 4, qy * 4, qz * 4) && replace.test(previous) ? biome : previous;
                }, level.getChunkSource().randomState().sampler());
                chunk.setUnsaved(true);
                changed.add(chunk);
            }
        }
        level.getChunkSource().chunkMap.resendBiomesForChunks(changed);
    }
}
