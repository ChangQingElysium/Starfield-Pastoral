package com.stardew.craft.gingerisland;

import com.stardew.craft.block.ModBlocks;
import com.stardew.craft.core.ModDimensions;
import com.stardew.craft.time.StardewTimeManager;
import com.stardew.craft.util.StardewDeterministicRandom;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import com.stardew.craft.port.net.neoforged.fml.common.EventBusSubscriber;
import com.stardew.craft.port.net.neoforged.neoforge.event.tick.LevelTickEvent;

import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.UUID;

/** Natural ginger on the authored dirt patches between the west pond and the river. */
@EventBusSubscriber(modid = "stardewcraft")
public final class IslandWildGinger {
    // Four dirt patches and five isolated tiles, in source order. Y is the top of the dirt.
    private static final List<Patch> PATCHES = List.of(
            new Patch(91, 60, 1885, 7, 6), new Patch(97, 60, 1905, 6, 5),
            new Patch(105, 60, 1885, 5, 4), new Patch(150, 66, 1813, 5, 4),
            new Patch(107, 60, 1903, 1, 1), new Patch(105, 60, 1907, 1, 1),
            new Patch(97, 60, 1902, 1, 1), new Patch(113, 60, 1891, 1, 1),
            new Patch(89, 60, 1887, 1, 1));
    // First sixteen cells in a cardinal search, with north/east/south/west tie ordering.
    private static final int[][] NEIGHBORS = {
            {0, 0}, {0, -1}, {1, 0}, {0, 1}, {-1, 0},
            {0, -2}, {1, -1}, {-1, -1}, {2, 0}, {1, 1}, {0, 2}, {-1, 1}, {-2, 0},
            {1, -2}, {-1, -2}, {2, -1}
    };
    private static final List<ChunkPos> HABITAT = PATCHES.stream().flatMap(patch -> ChunkPos.rangeClosed(
            new ChunkPos(new BlockPos(patch.x - 2, patch.y, patch.z - 2)),
            new ChunkPos(new BlockPos(patch.x + patch.width + 1, patch.y, patch.z + patch.depth + 1))))
            .distinct().toList();

    private IslandWildGinger() {}

    public static boolean canDig(ServerPlayer player, BlockPos pos) {
        var level = player.serverLevel();
        return island(level)
                && IslandParrotWorks.WEST.farmAt(level, pos).filter(IslandParrotWorks.WEST::completed)
                .map(farm -> belongsTo(level, pos, farm.getInstanceId()) && IslandContext.canModify(player, farm.getInstanceId()))
                .orElse(false);
    }

    private static boolean island(ServerLevel level) {
        return level.dimension() == ModDimensions.STARDEW_VALLEY || level.dimension() == IslandInstanceSlots.DIMENSION;
    }

    @SubscribeEvent
    public static void tick(LevelTickEvent.Post event) {
        if (!(event.getLevel() instanceof ServerLevel level) || !island(level) || level.getGameTime() % 20 != 0) return;
        int day = StardewTimeManager.get().getAbsoluteDay();
        var seen = new java.util.HashSet<BlockPos>();
        for (var player : level.players()) {
            var offset = IslandInstanceSlots.translation(level, player.blockPosition());
            if (PATCHES.stream().anyMatch(patch -> patch.center().offset(offset).closerToCenterThan(player.position(), 48))
                    && seen.add(offset)) refresh(level, day, offset);
        }
    }

    static void refresh(ServerLevel level, int day) {
        refresh(level, day, BlockPos.ZERO);
    }

    private static void refresh(ServerLevel level, int day, BlockPos shift) {
        var owner = IslandParrotWorks.WEST.farmAt(level, IslandParrotWorks.WEST.perch.offset(shift))
                .filter(IslandParrotWorks.WEST::completed);
        if (owner.isEmpty()) return;
        UUID farm = owner.get().getInstanceId();
        var storage = level.getServer().getCommandStorage();
        var key = new ResourceLocation("stardewcraft", "wild_ginger/" + farm);
        var previous = storage.get(key);
        var waiting = new LinkedHashMap<ChunkPos, LinkedHashSet<BlockPos>>();
        for (ChunkPos authored : HABITAT) {
            var chunk = new ChunkPos(authored.getWorldPosition().offset(shift));
            var state = previous.getCompound(chunkKey(chunk));
            if (level.hasChunk(chunk.x, chunk.z) && (!state.contains("Day", Tag.TAG_INT) || state.getInt("Day") < day)) {
                waiting.put(chunk, new LinkedHashSet<>());
                for (long point : state.getLongArray("Plants")) {
                    var pos = BlockPos.of(point);
                    if (new ChunkPos(pos).equals(chunk) && WildGingerBlock.isPlant(level.getBlockState(pos))
                            && belongsTo(level, pos, farm)) level.removeBlock(pos, false);
                }
            }
        }
        if (waiting.isEmpty()) return;

        var random = StardewDeterministicRandom.create(level.getSeed(), day,
                farm.getMostSignificantBits(), farm.getLeastSignificantBits(), 0x47494e47);
        for (int roll = 0; roll < 5; roll++) {
            var patch = PATCHES.get(random.nextInt(PATCHES.size()));
            var origin = new BlockPos(patch.x + random.nextInt(patch.width), patch.y,
                    patch.z + random.nextInt(patch.depth)).offset(shift);
            for (var offset : NEIGHBORS) {
                double chance = 1 - Math.hypot(offset[0], offset[1]) * .35;
                // Draw before checking the loaded chunks so the same day has one island-wide layout.
                if (random.nextDouble() >= chance) continue;
                var pos = origin.offset(offset[0], 0, offset[1]);
                var plants = waiting.get(new ChunkPos(pos));
                if (plants != null && canGrow(level, pos, farm)
                        && level.setBlock(pos, ModBlocks.WILD_GINGER.get().defaultBlockState(), Block.UPDATE_ALL)) plants.add(pos);
            }
        }
        var next = previous.copy();
        waiting.forEach((chunk, plants) -> {
            var state = new CompoundTag();
            state.putInt("Day", day);
            state.putLongArray("Plants", plants.stream().mapToLong(BlockPos::asLong).toArray());
            next.put(chunkKey(chunk), state);
        });
        storage.set(key, next);
    }

    private static boolean canGrow(ServerLevel level, BlockPos pos, UUID farm) {
        return level.getBlockState(pos).isAir() && level.getBlockState(pos.above()).isAir()
                && level.getBlockState(pos.below()).is(ModBlocks.DIRT.get())
                && !IslandFarmField.cultivation(level, pos) && belongsTo(level, pos, farm);
    }

    private static boolean belongsTo(ServerLevel level, BlockPos pos, UUID farm) {
        return IslandWeather.host(level, pos).filter(farm::equals).isPresent();
    }

    private static String chunkKey(ChunkPos chunk) {
        return Long.toString(chunk.toLong());
    }

    private record Patch(int x, int y, int z, int width, int depth) {
        BlockPos center() {
            return new BlockPos(x + width / 2, y, z + depth / 2);
        }
    }
}
