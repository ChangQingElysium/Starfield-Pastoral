package com.stardew.craft.gingerisland;

import com.stardew.craft.block.decor.MapDecorStaticBlock;
import com.stardew.craft.block.shape.ModelVoxelShapeCache;
import java.lang.ref.WeakReference;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Function;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.BooleanOp;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/** Keep the existing entry/hull volume, but submit it only once across reserved cells. */
final class BoatCellCollision {
    private record Key(String model, Direction facing, BlockPos offset) {}
    private record Entry(VoxelShape source, VoxelShape clipped) {}
    private final Map<Key, Entry> cells = new ConcurrentHashMap<>();
    private record Owner(WeakReference<BlockGetter> view, BlockPos main, Direction facing) {}
    private volatile Owner recentOwner;
    private final Map<Direction, Set<BlockPos>> footprints = new ConcurrentHashMap<>();

    private BlockPos main(MapDecorStaticBlock owner, BlockState state, BlockGetter level, BlockPos pos) {
        Direction facing = state.getValue(MapDecorStaticBlock.FACING);
        if (state.getValue(MapDecorStaticBlock.PART) == MapDecorStaticBlock.Part.MAIN) return pos;
        Owner recent = recentOwner;
        if (recent != null && recent.view().get() == level && recent.facing() == facing
                && (!(level instanceof LevelReader reader) || reader.hasChunkAt(recent.main()))
                && footprints.computeIfAbsent(facing, d -> owner.placementPositions(BlockPos.ZERO, d))
                        .contains(pos.subtract(recent.main()))) {
            BlockState root = level.getBlockState(recent.main());
            if (root.is(owner) && root.getValue(MapDecorStaticBlock.PART) == MapDecorStaticBlock.Part.MAIN
                    && root.getValue(MapDecorStaticBlock.FACING) == facing) return recent.main();
        }
        BlockPos found = owner.findMainPos(level, pos, state);
        if (found != null) recentOwner = new Owner(new WeakReference<>(level), found.immutable(), facing);
        return found;
    }

    VoxelShape shape(MapDecorStaticBlock owner, BlockState state, BlockGetter level, BlockPos pos,
                     Function<BlockState, String> model, Supplier<VoxelShape> localWholeShape) {
        // Adjacent collision queries usually belong to the same large hull.
        // Revalidate one root, rather than searching hundreds of possible MAIN
        // cells for every contact. No strong world reference or chunk ticket.
        BlockPos main = main(owner, state, level, pos);
        if (main == null) return Shapes.empty();
        BlockState actual = main.equals(pos) ? state : level.getBlockState(main);
        String id = model.apply(actual);
        VoxelShape source = ModelVoxelShapeCache.shapeFromModelId(id);
        var key = new Key(id, actual.getValue(MapDecorStaticBlock.FACING), pos.subtract(main));
        return cells.compute(key, (unused, previous) -> previous != null && previous.source() == source
                ? previous : new Entry(source, Shapes.joinUnoptimized(
                        localWholeShape.get(), Shapes.block(), BooleanOp.AND).optimize())).clipped();
    }
}
