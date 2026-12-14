package com.stardew.craft.gingerisland;

import com.stardew.craft.block.decor.MapDecorStaticBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.material.PushReaction;

/** The two-block-wide party board mounted in front of the right-hand timber frame. */
public final class PirateCoveDartboard extends MapDecorStaticBlock {
    static final BlockPos MOUNT = new BlockPos(264, 52, 1890);
    private static final Direction FRONT = Direction.SOUTH;

    public PirateCoveDartboard() {
        super(Properties.of().noOcclusion().sound(SoundType.WOOD).strength(-1, 3600000)
                .noLootTable().pushReaction(PushReaction.BLOCK), "stardewcraft:block/ginger_island/pirate_dartboard");
    }

    void updateBoard(ServerLevel level, boolean show) {
        updateBoard(level, BlockPos.ZERO, show);
    }

    void updateBoard(ServerLevel level, BlockPos offset, boolean show) {
        var mount = MOUNT.offset(offset);
        if (!level.hasChunkAt(mount)) return;
        var main = level.getBlockState(mount);
        if (!show) {
            if (main.is(this)) runWithDropsSuppressed(() -> level.removeBlock(mount, false));
            return;
        }
        if (!main.isAir()) return;
        // The upper mounting point is on the right-hand upright.
        if (!level.getBlockState(mount.north().above()).isFaceSturdy(level, mount.north().above(), FRONT)) return;
        for (var cell : placementPositions(mount, FRONT)) {
            if (!level.getBlockState(cell).isAir()) return;
        }
        var state = defaultBlockState().setValue(FACING, FRONT);
        if (level.setBlock(mount, state, Block.UPDATE_CLIENTS) && !placeExtensions(level, mount, state)) {
            replaceStructureCell(level, mount, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
        }
    }
}
