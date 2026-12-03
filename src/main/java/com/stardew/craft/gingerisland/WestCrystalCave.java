package com.stardew.craft.gingerisland;

import com.stardew.craft.core.ModDimensions;
import com.stardew.craft.block.ModBlocks;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.block.Block;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;

/** The five original notes mapped left-to-right onto the builder's wider underground chamber. */
public final class WestCrystalCave {
    public static final BlockPos STATUE = new BlockPos(119, 61, 1833);
    private static final BlockPos[] NOTES = {
            new BlockPos(115, 61, 1835), new BlockPos(117, 61, 1837), new BlockPos(119, 61, 1838),
            new BlockPos(121, 61, 1837), new BlockPos(123, 61, 1835)
    };

    private static final ResourceLocation WALLS = ResourceLocation.fromNamespaceAndPath("stardewcraft", "west_crystal_cave_walls");
    private static final List<BlockPos> VIOLET = List.of(
            new BlockPos(114, 62, 1833), new BlockPos(114, 61, 1833), new BlockPos(113, 61, 1834),
            new BlockPos(115, 62, 1832), new BlockPos(116, 62, 1832), new BlockPos(116, 61, 1832));
    private static final List<BlockPos> OCHRE = List.of(
            new BlockPos(122, 61, 1832), new BlockPos(123, 61, 1832), new BlockPos(123, 62, 1832),
            new BlockPos(124, 62, 1833), new BlockPos(124, 63, 1833), new BlockPos(125, 61, 1834));

    public static void fitWalls(ServerLevel level) {
        var storage = level.getServer().getCommandStorage();
        if (storage.get(WALLS).getBoolean("fitted")) return;
        if (!canFit(level, VIOLET, ModBlocks.MINE_LAVA_WALL.get())
                || !canFit(level, OCHRE, ModBlocks.MINE_EARTH_WALL.get())) return;
        VIOLET.forEach(pos -> level.setBlock(pos, ModBlocks.MINE_LAVA_WALL.get().defaultBlockState(), Block.UPDATE_CLIENTS));
        OCHRE.forEach(pos -> level.setBlock(pos, ModBlocks.MINE_EARTH_WALL.get().defaultBlockState(), Block.UPDATE_CLIENTS));
        var tag = new CompoundTag();
        tag.putBoolean("fitted", true);
        storage.set(WALLS, tag);
    }

    private static boolean canFit(ServerLevel level, List<BlockPos> cells, Block target) {
        for (var pos : cells) {
            if (!level.hasChunkAt(pos) || level.getBlockEntity(pos) != null) return false;
            var state = level.getBlockState(pos);
            if (!state.is(ModBlocks.MINE_EARTH_DARK_WALL.get()) && !state.is(target)) return false;
        }
        return true;
    }

    public static boolean isStatue(Level level, BlockPos pos) {
        return level != null && level.dimension() == ModDimensions.STARDEW_VALLEY && STATUE.equals(pos);
    }

    public static boolean inside(Level level, BlockPos pos) {
        return level.dimension() == ModDimensions.STARDEW_VALLEY && inChamber(pos);
    }

    static boolean inChamber(BlockPos pos) {
        return pos.getY() >= 61 && pos.getY() < 65 && pos.getX() >= 113 && pos.getX() <= 125
                && pos.getZ() >= 1832 && pos.getZ() <= 1842;
    }

    public static boolean open(ServerLevel level) { return IslandParrotWorks.WEST.completed(level); }

    public static BlockPos crystal(int index) { return NOTES[index]; }

    public static BlockPos brazier(int index) { return STATUE.offset(index == 0 ? -2 : 2, 0, 0); }

    private WestCrystalCave() {}
}
