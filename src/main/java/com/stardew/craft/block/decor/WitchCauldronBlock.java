package com.stardew.craft.block.decor;

import java.util.ArrayList;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.BarrelBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;

/** The empty iron vessel beside the ink table in WitchHut. */
public final class WitchCauldronBlock extends CauldronShellBlock {
    private static final BlockPos HUT_POS = new BlockPos(45, 40, -246);

    public WitchCauldronBlock(Properties properties) {
        super(properties, "stardewcraft:block/witch_hut/cauldron/part_0");
    }

    public void installAtHut(ServerLevel level) {
        if (!level.hasChunkAt(HUT_POS) || !level.getBlockState(HUT_POS).is(Blocks.BARREL)) return;
        var main = defaultBlockState().setValue(FACING, Direction.NORTH);
        var cells = placementPositions(HUT_POS, Direction.NORTH);
        for (BlockPos cell : cells) {
            if (!level.hasChunkAt(cell) || !isOriginalEmptyBarrel(level, cell)) return;
            if (cell.getY() == HUT_POS.getY() && !level.getBlockState(cell.below()).is(Blocks.SPRUCE_PLANKS)) return;
        }

        var replaced = new ArrayList<BlockPos>();
        for (BlockPos cell : cells) {
            var state = cell.equals(HUT_POS) ? main : extensionState(main, cell.subtract(HUT_POS));
            if (!level.setBlock(cell, state, Block.UPDATE_CLIENTS)) {
                for (BlockPos previous : replaced) {
                    replaceStructureCell(level, previous, Blocks.BARREL.defaultBlockState()
                            .setValue(BarrelBlock.FACING, Direction.UP), Block.UPDATE_CLIENTS);
                }
                return;
            }
            replaced.add(cell);
        }
        for (BlockPos cell : cells) level.updateNeighborsAt(cell, this);
    }

    private static boolean isOriginalEmptyBarrel(ServerLevel level, BlockPos pos) {
        var state = level.getBlockState(pos);
        if (!state.is(Blocks.BARREL) || state.getValue(BarrelBlock.FACING) != Direction.UP
                || state.getValue(BarrelBlock.OPEN)
                || !(level.getBlockEntity(pos) instanceof BarrelBlockEntity barrel)) return false;
        // Read saved contents without opening a loot table or discarding custom components.
        var tag = barrel.saveWithoutMetadata(level.registryAccess());
        return Set.of("Items").containsAll(tag.getAllKeys()) && tag.getList("Items", 10).isEmpty();
    }
}
