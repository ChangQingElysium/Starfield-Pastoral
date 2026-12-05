package com.stardew.craft.manager;

import com.stardew.craft.block.ModBlocks;
import com.stardew.craft.core.ModDimensions;
import com.stardew.craft.time.StardewTimeManager;
import java.util.ArrayDeque;
import java.util.HashSet;
import java.util.Random;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.chunk.LevelChunk;

/** Forest.DayUpdate grows temporary forage crops after GameLocation removes yesterday's crop. */
public final class SpringOnionBeds {
    private static final Direction[] ORDER = {Direction.NORTH, Direction.EAST, Direction.SOUTH, Direction.WEST};
    private static final Set<BlockPos> BEDS = beds();

    private SpringOnionBeds() {}

    // The four Back/Diggable patches south of the river are reshaped in the valley build.
    // Each pair is the inclusive east-west span of one successive row of that actual bed.
    private static Set<BlockPos> beds() {
        Set<BlockPos> result = new HashSet<>();
        rows(result, 108, -110,-109, -110,-109, -111,-109, -112,-109, -113,-109, -115,-109,
                -116,-109, -116,-110, -117,-110, -117,-111, -116,-111, -116,-114);
        result.remove(new BlockPos(-115, 64, 118));
        rows(result, 112, -105,-102, -105,-99, -105,-99, -104,-98, -103,-98, -103,-98, -101,-98);
        rows(result, 122, -109,-103, -111,-104, -112,-105, -113,-105, -113,-105, -110,-109);
        rows(result, 124, -99,-97, -100,-96, -100,-96, -98,-95, -97,-95, -97,-95);
        return Set.copyOf(result);
    }

    private static void rows(Set<BlockPos> cells, int z, int... spans) {
        for (int i = 0; i < spans.length; i += 2, z++)
            for (int x = spans[i]; x <= spans[i + 1]; x++) cells.add(new BlockPos(x, 64, z));
    }

    // One shared roll, independent of which bank loads first. Forest.tmx is 120 square.
    // Translate its [70,110) x [68,105) search window to the four built patches.
    static Set<BlockPos> roll(long seed, int day) {
        Random random = new Random(seed ^ (0x9e3779b97f4a7c15L * day));
        Set<BlockPos> crop = new HashSet<>();
        for (int i = 0; i < 7; i++) {
            BlockPos origin = new BlockPos(-120 + random.nextInt(40), 64, 105 + random.nextInt(37));
            ArrayDeque<BlockPos> queue = new ArrayDeque<>();
            Set<BlockPos> visited = new HashSet<>();
            queue.add(origin);
            // Utility.recursiveFindOpenTiles marks a tile on dequeue. Non-diggable open
            // tiles also consume the 16 slots. Never retry a miss on another patch.
            var open = new java.util.ArrayList<BlockPos>(16);
            for (int n = 0; n < 50 && !queue.isEmpty() && open.size() < 16; n++) {
                BlockPos pos = queue.remove();
                visited.add(pos);
                if (!crop.contains(pos)) open.add(pos);
                for (Direction dir : ORDER) {
                    BlockPos next = pos.relative(dir);
                    if (!visited.contains(next)) queue.add(next);
                }
            }
            for (BlockPos pos : open) {
                if (BEDS.contains(pos) && !crop.contains(pos)
                        && random.nextDouble() < 1 - .15 * Math.sqrt(origin.distSqr(pos))) crop.add(pos);
            }
        }
        return crop;
    }

    // Include the former whole-forest spawn area to clean up onions in existing worlds.
    private static final int WEST = -194, EAST = -47, NORTH = -12, SOUTH = 138;

    static void refresh(ServerLevel level, int season) {
        if (level.dimension() != ModDimensions.STARDEW_VALLEY) return;
        for (int x = WEST >> 4; x <= (EAST >> 4); x++) {
            for (int z = NORTH >> 4; z <= (SOUTH >> 4); z++) {
                LevelChunk chunk = level.getChunkSource().getChunkNow(x, z);
                if (chunk != null) refreshChunk(level, chunk, season);
            }
        }
    }

    // The same deferred ecology pass handles chunks first visited after dawn.
    public static void refreshChunk(ServerLevel level, LevelChunk chunk, int season) {
        int x = chunk.getPos().x, z = chunk.getPos().z;
        if (x < (WEST >> 4) || x > (EAST >> 4) || z < (NORTH >> 4) || z > (SOUTH >> 4)
                || level.dimension() != ModDimensions.STARDEW_VALLEY) return;
        int day = StardewTimeManager.get().getAbsoluteDay();
        var data = ForageSpawnService.forageInitData(level);
        String key = "spring_onions/" + x + "/" + z;
        if (data.wasSpawned(key, day)) return;
        clear(level, chunk);
        if (season == 0 && BEDS.stream().anyMatch(p -> (p.getX() >> 4) == x && (p.getZ() >> 4) == z)) {
            for (BlockPos pos : roll(level.getSeed(), day)) {
                if ((pos.getX() >> 4) != x || (pos.getZ() >> 4) != z || !chunk.getBlockState(pos).isAir()) continue;
                var soil = chunk.getBlockState(pos.below());
                if (!soil.is(ModBlocks.DIRT.get()) && !soil.is(Blocks.DIRT) && !soil.is(ModBlocks.YELLOW_DIRT.get())) continue;
                level.setBlock(pos, ModBlocks.FORAGE_SPRING_ONION.get().defaultBlockState(), Block.UPDATE_CLIENTS);
            }
        }
        data.markSpawned(key, day);
    }

    private static void clear(ServerLevel level, LevelChunk chunk) {
        var onion = ModBlocks.FORAGE_SPRING_ONION.get();
        var origin = chunk.getPos().getWorldPosition();
        for (int sy = 3; sy <= 4; sy++) {
            var section = chunk.getSection(chunk.getSectionIndexFromSectionY(sy));
            if (!section.maybeHas(state -> state.is(onion))) continue;
            for (int x = 0; x < 16; x++) for (int z = 0; z < 16; z++) {
                int wx = origin.getX() + x, wz = origin.getZ() + z;
                if (wx < WEST || wx > EAST || wz < NORTH || wz > SOUTH) continue;
                for (int y = 0; y < 16; y++) {
                    int wy = sy * 16 + y;
                    if (wy >= 51 && wy <= 75 && section.getBlockState(x, y, z).is(onion))
                        level.setBlock(new BlockPos(wx, wy, wz), Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
                }
            }
        }
    }
}
