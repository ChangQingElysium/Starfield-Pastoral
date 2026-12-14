package com.stardew.craft.event;

import com.stardew.craft.block.ModBlocks;
import com.stardew.craft.block.utility.TownMailboxBlock;
import com.stardew.craft.block.decor.MapDecorStaticBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ShulkerBoxBlockEntity;
import net.minecraft.world.level.chunk.LevelChunk;

/** Local corrections to the installed valley template, including already generated chunks. */
final class TownInteriorRepairs {
    private static final BlockPos SAM_WALL = new BlockPos(-21, 41, 26);
    // Town.tmx Buildings 41 / Front 9, in TownMailbox action order.
    private static final BlockPos WILLOW = new BlockPos(-31, 64, 42);
    private static final BlockPos RIVER = new BlockPos(41, 64, 2);
    private static final BlockPos MUSEUM = TownMailboxBlock.MUSEUM;

    private TownInteriorRepairs() {}

    static void loaded(ServerLevel level, LevelChunk chunk) {
        if (inside(chunk, TownKennel.BOWL)) TownKennel.upgrade(level, chunk);
        if (inside(chunk, SAM_WALL) && chunk.getBlockState(SAM_WALL).is(ModBlocks.DARK_GRASS_BLOCK.get())
                && chunk.getBlockState(SAM_WALL.above()).is(Blocks.CALCITE)
                && chunk.getBlockState(SAM_WALL.below()).is(Blocks.CALCITE)) {
            level.setBlock(SAM_WALL, Blocks.CALCITE.defaultBlockState(), Block.UPDATE_CLIENTS);
        }
        mailbox(level, chunk, WILLOW);
        mailbox(level, chunk, RIVER);
        mailbox(level, chunk, MUSEUM);
    }

    private static boolean inside(LevelChunk chunk, BlockPos pos) {
        return chunk.getPos().x == (pos.getX() >> 4) && chunk.getPos().z == (pos.getZ() >> 4);
    }

    private static void mailbox(ServerLevel level, LevelChunk chunk, BlockPos pos) {
        if (!inside(chunk, pos)) return;
        var block = ModBlocks.TOWN_MAILBOX.get();
        var base = chunk.getBlockState(pos);
        var top = chunk.getBlockState(pos.above());
        if (base.is(block) && top.is(block)) return;
        if (!chunk.getBlockState(pos.below()).isFaceSturdy(level, pos.below(), Direction.UP)) return;
        ShulkerBoxBlockEntity source = null;
        if (pos.equals(MUSEUM) && base.is(Blocks.SPRUCE_FENCE) && top.is(Blocks.WHITE_SHULKER_BOX)) {
            if (!(level.getBlockEntity(pos.above()) instanceof ShulkerBoxBlockEntity box)
                    || box.hasCustomName() || box.getLootTable() != null
                    || box.saveWithoutMetadata(level.registryAccess()).contains("Lock")) return;
            source = box;
        } else if ((!base.isAir() && !base.is(block)) || (!top.isAir() && !top.is(block))) return;
        var main = block.defaultBlockState().setValue(MapDecorStaticBlock.FACING, Direction.SOUTH)
                .setValue(MapDecorStaticBlock.PART, MapDecorStaticBlock.Part.MAIN);
        level.setBlock(pos, main, Block.UPDATE_CLIENTS);
        if (source != null) {
            // Keep the original head, honey pattern and any changes made in an existing save.
            // Move the stacks before removing the shulker so its removal cannot drop copies.
            if (!(level.getBlockEntity(pos) instanceof TownMailboxBlock.Display display)) {
                level.setBlock(pos, base, Block.UPDATE_CLIENTS);
                return;
            }
            for (int slot = 0; slot < source.getContainerSize(); slot++)
                display.setItem(slot, source.removeItemNoUpdate(slot));
            display.setChanged();
        }
        level.setBlock(pos.above(), main.setValue(MapDecorStaticBlock.PART, MapDecorStaticBlock.Part.EXTENSION),
                Block.UPDATE_CLIENTS);
    }
}
