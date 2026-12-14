package com.stardew.craft.gingerisland;

import com.stardew.craft.block.ModBlocks;
import com.stardew.craft.block.decor.MapDecorStaticBlock;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.material.PushReaction;

/** Portable lamps at the west landing, tavern counter and quay. Keep the narrow fork clear. */
public final class PirateStandLamp extends MapDecorStaticBlock {
    private static final List<BlockPos> FEET = List.of(
            new BlockPos(248, 51, 1895), new BlockPos(266, 51, 1896),
            new BlockPos(256, 50, 1902), new BlockPos(252, 50, 1913));
    private static final List<BlockPos> RETIRED = List.of(
            new BlockPos(251, 50, 1897), new BlockPos(255, 50, 1897), new BlockPos(254, 50, 1908));
    public PirateStandLamp() {
        super(Properties.of().sound(SoundType.LANTERN).noOcclusion().strength(-1, 3600000)
                        .noLootTable().pushReaction(PushReaction.BLOCK)
                        .lightLevel(state -> state.getValue(PART) == Part.EXTENSION ? 15 : 0),
                "stardewcraft:decor/common/floor_lamp_5");
    }

    @Override public String getDescriptionId() { return ModBlocks.FLOOR_LAMP.get().getDescriptionId(); }

    void updateRoom(ServerLevel level, boolean party) {
        updateRoom(level, BlockPos.ZERO, party);
    }

    void updateRoom(ServerLevel level, BlockPos offset, boolean party) {
        for (var authored : RETIRED) {
            var foot = authored.offset(offset);
            if (!level.hasChunkAt(foot) || !level.isPositionEntityTicking(foot)) continue;
            if (level.getBlockState(foot).is(this)) level.removeBlock(foot, false);
            if (level.getBlockState(foot.above()).is(this)) level.removeBlock(foot.above(), false);
        }
        for (var authored : FEET) {
            var foot = authored.offset(offset);
            if (!level.hasChunkAt(foot) || !level.isPositionEntityTicking(foot)) continue;
            var head = foot.above();
            var ground = foot.below();
            if (!party || !level.getBlockState(ground).isFaceSturdy(level, ground, Direction.UP)) {
                if (level.getBlockState(foot).is(this)) level.removeBlock(foot, false);
                if (level.getBlockState(head).is(this)) level.removeBlock(head, false);
                continue;
            }
            if (!level.isEmptyBlock(head)) continue;
            var state = level.getBlockState(foot);
            if (state.is(this) && state.getValue(PART) == Part.MAIN) {
                placeExtensions(level, foot, state);
            } else if (state.isAir() && level.setBlockAndUpdate(foot, defaultBlockState())) {
                if (!placeExtensions(level, foot, defaultBlockState())) level.removeBlock(foot, false);
            }
        }
    }
}
