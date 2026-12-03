package com.stardew.craft.farm;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;

final class LegacyFarmhouse {
    private LegacyFarmhouse() {}

    /** Only the three historical layout snapshots for which a farmhouse was located. */
    static BlockPos door(FarmInstance farm) {
        if (!farm.getFarmLayoutId().getNamespace().equals("stardewcraft")
                || !farm.getFarmLayoutId().getPath().equals(farm.getFarmType().getId())) return null;
        var spawn = farm.getFarmLayout().spawnOffset();
        var offset = switch (farm.getFarmType()) {
            case STANDARD -> spawn.equals(new BlockPos(229,5,257)) ? new BlockPos(238,6,256) : null;
            case FOREST -> spawn.equals(new BlockPos(228,3,260)) ? new BlockPos(239,3,261) : null;
            case RIVERLAND -> spawn.equals(new BlockPos(162,10,202)) ? new BlockPos(172,11,202) : null;
            default -> null;
        };
        return offset == null ? null : farm.getOrigin().offset(offset);
    }

    static boolean intact(ServerLevel level, BlockPos door) {
        return level.hasChunkAt(door) && level.hasChunkAt(door.south())
                && leaf(level,door,Blocks.JUNGLE_DOOR) && leaf(level,door.south(),Blocks.MANGROVE_DOOR)
                && level.getBlockState(door.above(3)).is(Blocks.STRIPPED_JUNGLE_WOOD);
    }

    private static boolean leaf(ServerLevel level, BlockPos pos, Block material) {
        var lower=level.getBlockState(pos);
        var upper=level.getBlockState(pos.above());
        return lower.is(material) && upper.is(material)
                && lower.getValue(DoorBlock.FACING)==Direction.WEST && upper.getValue(DoorBlock.FACING)==Direction.WEST
                && lower.getValue(DoorBlock.HALF)==DoubleBlockHalf.LOWER && upper.getValue(DoorBlock.HALF)==DoubleBlockHalf.UPPER;
    }
}
