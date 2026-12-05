package com.stardew.craft.building.runtime;

import com.stardew.craft.block.utility.HayHopperBlock;
import com.stardew.craft.block.utility.IncubatorBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;

/** Only the built-in two-block machines use this layout. Never replace the inventory-bearing base. */
public final class ResidenceEquipment {
    private ResidenceEquipment() {}

    public enum Problem { MISSING, TURNED, BLOCKED, OUTSIDE }

    public record Fault(BlockPos base, BlockState main, Problem problem) {
        public boolean repairable() {
            return problem == Problem.MISSING || problem == Problem.TURNED;
        }
    }

    private static BlockState upper(BlockState main) {
        if (main.getBlock() instanceof HayHopperBlock && main.getValue(HayHopperBlock.PART) == HayHopperBlock.Part.MAIN)
            return main.setValue(HayHopperBlock.PART, HayHopperBlock.Part.EXTENSION);
        if (main.getBlock() instanceof IncubatorBlock && main.getValue(IncubatorBlock.PART) == IncubatorBlock.Part.MAIN)
            return main.setValue(IncubatorBlock.PART, IncubatorBlock.Part.EXTENSION);
        return null;
    }

    static boolean crossesBoundary(ServerLevel level, BuildingBounds bounds, BlockPos pos, BlockState state) {
        if (!(state.getBlock() instanceof HayHopperBlock || state.getBlock() instanceof IncubatorBlock)) return false;
        boolean base = upper(state) != null;
        var other = base ? pos.above() : pos.below();
        if (bounds.contains(other)) return false;
        var adjacent = level.getBlockState(other);
        return adjacent.is(state.getBlock()) && (upper(adjacent) != null) != base;
    }

    public static boolean complete(ServerLevel level, BuildingBounds bounds, BlockPos pos) {
        return bounds.contains(pos) && upper(level.getBlockState(pos)) != null && inspect(level, bounds, pos) == null;
    }

    static Fault inspect(ServerLevel level, BuildingBounds bounds, BlockPos pos) {
        var main = level.getBlockState(pos);
        var expected = upper(main);
        if (expected == null) return null;
        var above = pos.above();
        if (!bounds.contains(above)) return new Fault(pos.immutable(), main, Problem.OUTSIDE);
        var actual = level.getBlockState(above);
        if (actual.isAir()) return new Fault(pos.immutable(), main, Problem.MISSING);
        if (!actual.is(main.getBlock()) || upper(actual) != null)
            return new Fault(pos.immutable(), main, Problem.BLOCKED);
        // FULL and WORKING are display state, not structural requirements.
        return actual.getValue(BlockStateProperties.HORIZONTAL_FACING) == main.getValue(BlockStateProperties.HORIZONTAL_FACING)
                ? null : new Fault(pos.immutable(), main, Problem.TURNED);
    }

    public static boolean repair(ServerLevel level, BuildingBounds bounds, Fault expected) {
        if (expected == null || !expected.repairable() || !bounds.contains(expected.base())
                || !level.hasChunkAt(expected.base()) || !expected.equals(inspect(level, bounds, expected.base()))) return false;
        var pos = expected.base().above();
        var state = upper(expected.main());
        return !level.isOutsideBuildHeight(pos) && level.getWorldBorder().isWithinBounds(pos)
                && level.isUnobstructed(state, pos, net.minecraft.world.phys.shapes.CollisionContext.empty())
                && level.setBlockAndUpdate(pos, state) && inspect(level, bounds, expected.base()) == null;
    }
}
