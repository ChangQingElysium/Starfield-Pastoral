package com.stardew.craft.gingerisland;

import com.stardew.craft.block.ModBlocks;
import com.stardew.craft.block.decor.MapDecorStaticBlock;
import com.stardew.craft.world.PlayerAreaEvictionService;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

final class NorthDigSiteBridge {
    static final BlockPos ROOT = new BlockPos(164, 62, 1834);
    static final BlockPos PERCH = ROOT.offset(4, 0, -1);
    private static final Vec3 EAST_BANK = new Vec3(169.5, 62, 1835.5);
    private static final BlockState ABUTMENT = Blocks.STRIPPED_SPRUCE_WOOD.defaultBlockState()
            .setValue(RotatedPillarBlock.AXIS, Direction.Axis.X);
    private NorthDigSiteBridge() {}

    private static BlockState deck(int offset, boolean repaired) {
        return GingerIslandBlocks.get("ginger_dig_site_bridge").defaultBlockState()
                .setValue(MapDecorStaticBlock.FACING, Direction.NORTH)
                .setValue(MapDecorStaticBlock.PART, offset == 0 ? MapDecorStaticBlock.Part.MAIN : MapDecorStaticBlock.Part.EXTENSION)
                .setValue(GingerIslandStateDecorBlock.REPAIRED, repaired);
    }

    static boolean prepare(ServerLevel level, boolean repaired) {
        return prepare(level, BlockPos.ZERO, repaired);
    }

    /** {@code offset} is the island instance site translation (zero for the authored copy). */
    static boolean prepare(ServerLevel level, BlockPos offset, boolean repaired) {
        var ROOT = NorthDigSiteBridge.ROOT.offset(offset);
        if (!level.hasChunkAt(ROOT.west()) || !level.hasChunkAt(ROOT.east(4))) return false;
        if (installed(level, offset, repaired)) return true;
        if (repaired && repair(level, offset)) return true;
        // Both builder variants mark the crossing with two horizontal timbers at water level.
        // Keep those foundations and the three source-water blocks between them.
        for (int i = -1; i <= 4; i++) {
            var pos = ROOT.east(i);
            var foundation = i == -1 || i == 3 ? ABUTMENT : i == 4
                    ? ModBlocks.SAND.get().defaultBlockState() : Blocks.WATER.defaultBlockState();
            if (!level.isEmptyBlock(pos) || !level.getBlockState(pos.below()).equals(foundation)) return false;
        }
        level.setBlockAndUpdate(ROOT.west(), ModBlocks.PALM_PLANKS_SLAB.get().defaultBlockState());
        level.setBlockAndUpdate(ROOT.east(4), ModBlocks.SAND_SLAB.get().defaultBlockState());
        for (int i = 0; i < 4; i++) level.setBlock(ROOT.east(i), deck(i, repaired), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
        return true;
    }

    static boolean installed(ServerLevel level, boolean repaired) {
        return installed(level, BlockPos.ZERO, repaired);
    }

    static boolean installed(ServerLevel level, BlockPos offset, boolean repaired) {
        var ROOT = NorthDigSiteBridge.ROOT.offset(offset);
        for (int i = 0; i < 4; i++)
            if (!level.getBlockState(ROOT.east(i)).equals(deck(i, repaired))) return false;
        return true;
    }

    static boolean repair(ServerLevel level) {
        return repair(level, BlockPos.ZERO);
    }

    static boolean repair(ServerLevel level, BlockPos offset) {
        var ROOT = NorthDigSiteBridge.ROOT.offset(offset);
        // A paid order can outlive the save that wrote some of its deck cells.
        // Validate the entire footprint before changing any of the remaining timbers.
        for (int i = 0; i < 4; i++) {
            var current = level.getBlockState(ROOT.east(i));
            if (!current.equals(deck(i, false)) && !current.equals(deck(i, true))) return false;
        }
        for (int i = 0; i < 4; i++) {
            var pos = ROOT.east(i);
            var repaired = deck(i, true);
            if (!level.getBlockState(pos).equals(repaired) && !level.setBlockAndUpdate(pos, repaired)) return false;
        }
        return true;
    }

    // Surveyed sand shelf below the cliffs. The upper suspension bridge and plateau remain public.
    static boolean locked(Vec3 p) {
        if (p.z < 1824 || p.z >= 1850) return false;
        // Match the playable excavation and stream banks, leaving the neighboring hilltops accessible.
        if (p.z < 1834) {
            boolean approach = p.z >= 1832 && p.x >= (p.z < 1833 ? 162 : 161) && p.x < 164;
            return approach || p.x >= 134 && p.x < 158;
        }
        if (p.z < 1837) return p.x >= 134 && p.x < 164;
        if (p.z < 1845) {
            int east = switch ((int)p.z) {
                case 1837 -> 160;
                case 1838 -> 159;
                case 1839 -> 158;
                case 1840, 1841 -> 157;
                case 1842, 1843 -> 156;
                default -> 155;
            };
            return p.x >= (p.z < 1844 ? 134 : 133) && p.x < east;
        }
        return p.x >= (p.z < 1846 ? 122 : 121) && p.x < 148;
    }

    static void guard(ServerLevel level) {
        if (!NorthTurtlePassage.unlocked(level)) return;
        var work = IslandParrotWorks.DIG_SITE;
        for (var player : level.players()) {
            var p = player.position();
            if (p.x < 116 || p.x > 174 || p.z < 1818 || p.z > 1856) continue;
            var host = work.farm(level).orElse(null);
            if (host == null || work.completed(host)) return;
            boolean inside = locked(p) && !IslandClimate.indoorRoom(level, player.blockPosition());
            if (inside && player.isPassenger()) player.stopRiding();
            if (inside && player.isFallFlying()) player.stopFallFlying();
            PlayerAreaEvictionService.enforce(player, "IslandNorth.digSite", inside, EAST_BANK, null);
        }
    }
}
