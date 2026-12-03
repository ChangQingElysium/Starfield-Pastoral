package com.stardew.craft.gingerisland;

import com.stardew.craft.block.decor.MapDecorStaticBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.BooleanOp;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/** Wall-rooted palm. Only the six coarse trunk regions reserve cells; the crown does not. */
public final class CliffPalmBlock extends MapDecorStaticBlock {
    private record CollisionKey(Direction facing, BlockPos offset) {}
    private final Map<CollisionKey, VoxelShape> cellCollision = new ConcurrentHashMap<>();

    public CliffPalmBlock(Properties properties, String model) {
        super(properties, model);
    }

    // The archived model bends toward +X, not toward the conventional -Z front.
    public static Direction facingForWall(Direction clickedFace) {
        return clickedFace.getCounterClockWise();
    }

    @Override public VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos,
            CollisionContext context) {
        BlockPos main = state.getValue(PART) == Part.MAIN ? pos : findMainPos(level, pos, state);
        if (main == null) return Shapes.empty();
        var key = new CollisionKey(state.getValue(FACING), pos.subtract(main));
        // Each trunk cell supplies only its own solid volume, not repeated whole-tree collision.
        return cellCollision.computeIfAbsent(key, unused -> Shapes.joinUnoptimized(
                super.getCollisionShape(state, level, pos, context), Shapes.block(), BooleanOp.AND));
    }

    @Override public BlockState getStateForPlacement(BlockPlaceContext context) {
        if (!context.getClickedFace().getAxis().isHorizontal()) return null;
        Direction facing = facingForWall(context.getClickedFace());
        BlockState state = defaultBlockState().setValue(FACING, facing).setValue(PART, Part.MAIN);
        return canSurvive(state, context.getLevel(), context.getClickedPos())
                && canPlaceAtFacing(context.getLevel(), context.getClickedPos(), facing, context) ? state : null;
    }

    @Override public boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
        if (state.getValue(PART) == Part.EXTENSION) return super.canSurvive(state, level, pos);
        Direction outward = state.getValue(FACING).getClockWise();
        BlockPos support = pos.relative(outward.getOpposite());
        return level.hasChunkAt(support) && level.getBlockState(support).isFaceSturdy(level, support, outward);
    }

    @Override protected BlockState updateShape(BlockState state, Direction direction, BlockState neighbor,
            LevelAccessor level, BlockPos pos, BlockPos neighborPos) {
        if (state.getValue(PART) == Part.MAIN && !canSurvive(state, level, pos)
                && level instanceof ServerLevel server) Block.dropResources(state, server, pos);
        return super.updateShape(state, direction, neighbor, level, pos, neighborPos);
    }

    /** Conservative saved-root recovery: never load a chunk or replace a player's new blocks. */
    public boolean canRestoreLegacy(LevelReader level, BlockPos pos, BlockState restored) {
        if (!canSurvive(restored, level, pos)) return false;
        for (BlockPos target : placementPositions(pos, restored.getValue(FACING))) {
            if (level.isOutsideBuildHeight(target) || !level.hasChunkAt(target)
                    || !level.getWorldBorder().isWithinBounds(target)) return false;
            if (!target.equals(pos) && (!level.getBlockState(target).isAir() || level.getBlockEntity(target) != null))
                return false;
        }
        return true;
    }

    public boolean restoreLegacy(ServerLevel level, BlockPos pos, BlockState previous) {
        BlockState restored = defaultBlockState().setValue(FACING, previous.getValue(FACING));
        if (!canRestoreLegacy(level, pos, restored)) return false;
        if (!level.setBlock(pos, restored, 2 | 16)) return false;
        if (!placeExtensions(level, pos, restored)) {
            runWithDropsSuppressed(() -> level.setBlock(pos, previous, 2 | 16));
            return false;
        }
        level.updateNeighborsAt(pos, this);
        return true;
    }
}
