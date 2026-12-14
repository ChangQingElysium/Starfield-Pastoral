package com.stardew.craft.gingerisland;

import com.stardew.craft.block.ModBlocks;
import com.stardew.craft.block.terrain.TerrainSoils;
import com.stardew.craft.core.ModDimensions;
import com.stardew.craft.farm.FarmInstanceRegistry;
import com.stardew.craft.mining.GoldenWalnutData;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.function.BiConsumer;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;

/** The open plot south of the builder's farmhouse, bounded on the west by the riverbank. */
public final class IslandFarmField {
    // West edge of the planting rows at z=1884..1906, sampled from both builder saves.
    private static final int[] WEST = {125,125,125,125,124,123,122,122,121,122,121,121,120,119,118,117,116,115,115,116,115,115,114};

    private static boolean island(Level level) {
        return level.dimension() == ModDimensions.STARDEW_VALLEY || level.dimension() == IslandInstanceSlots.DIMENSION;
    }

    public static boolean soil(Level level, BlockPos pos) {
        if (!island(level)) return false;
        var local = pos.subtract(IslandInstanceSlots.translation(level, pos));
        int row = local.getZ() - 1884;
        return local.getY() == 59
                && row >= 0 && row < WEST.length && local.getX() >= WEST[row] && local.getX() <= 152;
    }

    /** One cultivated cell in each surveyed chunk for on-demand overnight loading. */
    private static final Map<Long, BlockPos> CHUNK_ROOTS = chunkRoots();

    private static Map<Long, BlockPos> chunkRoots() {
        var roots = new HashMap<Long, BlockPos>();
        forEachRow((first, last) -> {
            for (int x = first.getX(); x <= last.getX(); x = ((x >> 4) + 1) << 4) {
                BlockPos root = new BlockPos(x, first.getY() + 1, first.getZ());
                roots.putIfAbsent(new ChunkPos(root).toLong(), root);
            }
        });
        return Map.copyOf(roots);
    }

    public static BlockPos rootInChunk(Level level, long key) {
        if (!island(level)) return null;
        // Site offsets are whole chunks, so an instance chunk maps onto one authored chunk.
        var origin = new ChunkPos(key).getWorldPosition();
        var offset = IslandInstanceSlots.translation(level, origin);
        var root = CHUNK_ROOTS.get(new ChunkPos(origin.subtract(offset)).toLong());
        return root == null ? null : root.offset(offset);
    }

    /** Walk the surveyed rows, excluding paths and the adjacent river. */
    public static void forEachRow(BiConsumer<BlockPos, BlockPos> action) {
        for (int row = 0; row < WEST.length; row++) {
            int z = 1884 + row;
            action.accept(new BlockPos(WEST[row], 59, z), new BlockPos(152, 59, z));
        }
    }

    /** Soil and the two usable blocks above it also accommodate equipment on untilled dirt. */
    public static boolean cultivation(Level level, BlockPos pos) {
        BlockPos ground = pos.atY(59);
        if (pos.getY() < 59 || pos.getY() > 61 || !soil(level, ground)) return false;
        var state = level.getBlockState(ground);
        return TerrainSoils.farmland(state) || state.is(ModBlocks.DIRT.get());
    }

    /** Only the installed upper cell of a freestanding tank inherits its owner's field permission. */
    public static boolean upperTankCell(Level level, BlockPos pos) {
        if (pos.getY() != 62 || !cultivation(level, pos.atY(60))) return false;
        var state = level.getBlockState(pos);
        if (!(state.getBlock() instanceof com.stardew.craft.block.decor.LargeFishTankBlock tank)
                || state.getValue(com.stardew.craft.block.decor.MapDecorStaticBlock.PART)
                    != com.stardew.craft.block.decor.MapDecorStaticBlock.Part.EXTENSION) return false;
        var root = tank.findMainPos(level, pos, state);
        return root != null && root.getY() == 60 && cultivation(level, root);
    }

    public static boolean canCultivate(ServerPlayer player, BlockPos pos) {
        var host = IslandWeather.host(player.serverLevel(), pos);
        return host.isPresent() && canCultivate(player, host.get());
    }

    private static boolean canCultivate(ServerPlayer player, UUID farmId) {
        var farm = FarmInstanceRegistry.get(player.server).getFarmByInstanceId(farmId);
        return farm != null && IslandContext.canModify(player, farmId) && IslandParrotWorks.WEST.completed(farm);
    }

    /** HoeDirt rolls once when a player's harvest consumes the crop root. */
    public static void rollHarvestWalnut(ServerPlayer player, BlockPos root) {
        var level = player.serverLevel();
        if (player.isCreative() || player.isSpectator() || !soil(level, root.below())
                || !TerrainSoils.farmland(level.getBlockState(root.below()))) return;
        var host = IslandWeather.host(level, root);
        if (host.isEmpty() || !canCultivate(player, host.get())) return;
        var ledger = GoldenWalnutData.get(player.server, host.get());
        if (ledger.limitedDrops("IslandFarming") < 5 && level.random.nextDouble() < .05
                && WalnutDebris.tryReward(level, root, 1, host)) {
            ledger.reserveLimitedDrop("IslandFarming", 5);
        }
    }

    private IslandFarmField() {}
}
