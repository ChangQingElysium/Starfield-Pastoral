package com.stardew.craft.gingerisland;

import com.stardew.craft.block.decor.MapDecorStaticBlock;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.BooleanOp;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/** Static station structure; leafy eaves never own cells beyond the 3x2 deck. */
public final class ParrotPlatformBlock extends MapDecorStaticBlock {
    private record Cell(Direction facing, BlockPos offset) {}
    private final Map<Cell, VoxelShape> collisions = new ConcurrentHashMap<>();

    public ParrotPlatformBlock(Properties properties, String model) { super(properties, model); }

    @Override public BlockState getStateForPlacement(BlockPlaceContext context) {
        BlockState state = super.getStateForPlacement(context);
        if (state == null) return null;
        for (BlockPos cell : placementPositions(context.getClickedPos(), state.getValue(FACING))) {
            if (!context.getLevel().getFluidState(cell).isEmpty()) return null;
        }
        return state;
    }

    @Override public VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        BlockPos main = findMainPos(level, pos, state);
        if (main == null) return Shapes.empty();
        return collisions.computeIfAbsent(new Cell(state.getValue(FACING), pos.subtract(main)),
                ignored -> Shapes.joinUnoptimized(getShape(state, level, pos, context), Shapes.block(), BooleanOp.AND).optimize());
    }

    public boolean canDiscardOrphan(LevelReader level, BlockPos pos, BlockState state) {
        if (!state.is(this) || state.getValue(PART) != Part.EXTENSION) return false;
        // A missing, unloaded owner is not evidence that a saved part is obsolete.
        for (CellOffset offset : occupiedOffsets(state.getValue(FACING))) {
            if (!level.hasChunkAt(pos.offset(-offset.dx(), -offset.dy(), -offset.dz()))) return false;
        }
        return findMainPos(level, pos, state) == null && level.getBlockEntity(pos) == null;
    }
}
