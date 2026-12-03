package com.stardew.craft.festival;

import com.stardew.craft.block.ModBlocks;
import com.stardew.craft.blockentity.PortalTriggerBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

public final class FestivalInteractionBlocks {
    private static final int UPDATE_FLAGS = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE | Block.UPDATE_SUPPRESS_DROPS;

    private FestivalInteractionBlocks() {}

    public static void install(ServerLevel level, BlockPos pos, String targetId, String markerTag) {
        BlockState previous = level.getBlockState(pos);
        if (previous.hasBlockEntity()) {
            // Preserve other doors, inventories and their data. The schematic can supply a blank trigger.
            if (level.getBlockEntity(pos) instanceof PortalTriggerBlockEntity blank
                && blank.getTargetId().isEmpty() && blank.getMarkerTag().isEmpty()) {
                blank.configureTemporary(targetId, markerTag, previous);
            }
            return;
        }
        if (level.setBlock(pos, ModBlocks.PORTAL_TRIGGER.get().defaultBlockState(), UPDATE_FLAGS)
            && level.getBlockEntity(pos) instanceof PortalTriggerBlockEntity trigger) {
            trigger.configureTemporary(targetId, markerTag, previous);
        }
    }

    public static void remove(ServerLevel level, BlockPos pos, String targetId) {
        if (level.getBlockEntity(pos) instanceof PortalTriggerBlockEntity trigger && targetId.equals(trigger.getTargetId())) {
            BlockState previous = trigger.replacedState();
            if (previous.is(ModBlocks.PORTAL_TRIGGER.get())) {
                trigger.configure("", "");
            } else {
                level.setBlock(pos, previous, UPDATE_FLAGS);
            }
        }
    }
}
