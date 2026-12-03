package com.stardew.craft.festival;

import com.stardew.craft.block.ModBlocks;
import com.stardew.craft.core.ModDimensions;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;

/** Buildings 283 occurs on the ordinary beach and on the three market nights. */
final class BeachPierRopes {
    private record Site(BlockPos position, BlockState deck) {}
    private static final List<Site> SITES = List.of(
            new Site(new BlockPos(45,60,134), Blocks.STRIPPED_SPRUCE_LOG.defaultBlockState()
                    .setValue(BlockStateProperties.AXIS, Direction.Axis.X)),
            new Site(new BlockPos(59,60,144), Blocks.SPRUCE_PLANKS.defaultBlockState()),
            new Site(new BlockPos(59,60,149), Blocks.SPRUCE_PLANKS.defaultBlockState()));

    static void install(ServerLevel level, FestivalWorldData data) {
        if (level.dimension() != ModDimensions.STARDEW_VALLEY || !level.hasChunksAt(45,134,59,149)) return;
        // An older festival can own a temporarily empty cell and have a player's block in its backup.
        // Wait for restoration before deciding what belongs on that pier.
        for (var overlay : data.overlayStates()) {
            if (overlay.phase() == FestivalMapOverlayPhase.NONE || overlay.phase() == FestivalMapOverlayPhase.RESTORED) continue;
            if (overlay.hasUnreadablePatch()) return;
            var patch = overlay.runtimePatch();
            if (patch == null) continue;
            for (Site site : SITES) {
                var relative = site.position.subtract(patch.origin());
                if (patch.entries().stream().anyMatch(e -> e.relativePos().equals(relative)
                        || e.relativePos().equals(relative.below()))) return;
            }
        }
        for (Site site : SITES) {
            if (level.getBlockState(site.position).isAir() && level.getBlockState(site.position.below()).equals(site.deck))
                level.setBlockAndUpdate(site.position, ModBlocks.BEACH_PIER_ROPE.get().defaultBlockState());
        }
        data.finishPierRopes();
    }
}
