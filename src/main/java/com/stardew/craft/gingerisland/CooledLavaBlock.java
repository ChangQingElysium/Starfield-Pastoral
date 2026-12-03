package com.stardew.craft.gingerisland;

import com.stardew.craft.block.shape.ModelVoxelShapeCache;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/** Thin stones on the lava surface, not an obsidian cube. Neighbour bits are N/E/S/W. */
public final class CooledLavaBlock extends Block {
    public static final IntegerProperty NEIGHBORS = IntegerProperty.create("neighbors", 0, 15);

    // Missing property in older saves decodes to the original, in-cell model.
    public static final BooleanProperty SURFACE = BooleanProperty.create("surface");
    private static final VoxelShape TOP = Block.box(0, 0, 0, 16, 1, 16);
    private static final Direction[] SIDES = {Direction.NORTH, Direction.EAST, Direction.SOUTH, Direction.WEST};

    public CooledLavaBlock(Properties properties) {
        super(properties.dynamicShape());
        registerDefaultState(defaultBlockState().setValue(NEIGHBORS, 0).setValue(SURFACE, false));
    }
    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) { builder.add(NEIGHBORS, SURFACE); }
    public BlockState connected(LevelAccessor level, BlockPos pos, boolean surface) {
        int mask = 0;
        for (int i = 0; i < SIDES.length; i++) {
            BlockPos edge = pos.relative(SIDES[i]);
            var same = level.getBlockState(edge);
            var other = level.getBlockState(surface ? edge.below() : edge.above());
            if ((same.is(this) && same.getValue(SURFACE) == surface)
                    || (other.is(this) && other.getValue(SURFACE) != surface)) mask |= 1 << i;
        }
        return defaultBlockState().setValue(NEIGHBORS, mask).setValue(SURFACE, surface);
    }
    @Override protected BlockState updateShape(BlockState state, Direction side, BlockState neighbor,
            LevelAccessor level, BlockPos pos, BlockPos neighborPos) {
        boolean surface = state.getValue(SURFACE);
        if (surface && side == Direction.DOWN
                && !(neighbor.is(Blocks.LAVA) && neighbor.getFluidState().isSource())) return Blocks.AIR.defaultBlockState();
        return connected(level, pos, surface);
    }
    // Edge masks in old saves sit one block lower than the new overlay.
    private void refreshOtherHeight(Level level, BlockPos pos, boolean surface) {
        var center = surface ? pos.below() : pos.above();
        for (Direction side : SIDES) {
            var edge = center.relative(side);
            var state = level.getBlockState(edge);
            if (state.is(this) && state.getValue(SURFACE) != surface) {
                var updated = connected(level, edge, !surface);
                if (updated != state) level.setBlock(edge, updated, Block.UPDATE_CLIENTS);
            }
        }
    }
    @Override protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState old, boolean moving) {
        super.onPlace(state, level, pos, old, moving);
        if (!old.is(this)) {
            boolean surface = state.getValue(SURFACE);
            var updated = connected(level, pos, surface);
            if (updated != state) level.setBlock(pos, updated, Block.UPDATE_CLIENTS);
            refreshOtherHeight(level, pos, surface);
        }
    }
    @Override protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState next, boolean moving) {
        super.onRemove(state, level, pos, next, moving);
        if (!next.is(this)) refreshOtherHeight(level, pos, state.getValue(SURFACE));
    }
    @Override protected void tick(BlockState state, net.minecraft.server.level.ServerLevel level, BlockPos pos,
                                  net.minecraft.util.RandomSource random) {
        VolcanoCooling.playSteam(level, pos);
    }
    @Override protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        if (state.getValue(SURFACE)) return TOP;
        return ModelVoxelShapeCache.requiredShape("stardewcraft:block/ginger_island/cooled_lava/" + state.getValue(NEIGHBORS));
    }
}
