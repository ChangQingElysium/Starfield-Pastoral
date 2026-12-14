package com.stardew.craft.block.utility;

import com.stardew.craft.block.ModBlocks;
import com.stardew.craft.block.decor.MapDecorStaticBlock;
import com.stardew.craft.block.shape.ModelVoxelShapeCache;
import com.stardew.craft.block.shape.StateShapeCache;
import com.stardew.craft.core.ModDimensions;
import com.stardew.craft.sound.JukeboxData;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

public final class MiniJukeboxBlock extends MapDecorStaticBlock {
    public static final BooleanProperty SALOON = BooleanProperty.create("saloon");
    public static final BooleanProperty PLAYING = BooleanProperty.create("playing");
    public static final BlockPos SALOON_POS = new BlockPos(15, 36, 9);
    private final StateShapeCache<Direction, VoxelShape> saloonShapes = new StateShapeCache<>();

    public MiniJukeboxBlock(Properties properties) {
        super(properties, "stardewcraft:decor/common/jukebox");
        registerDefaultState(defaultBlockState().setValue(SALOON, false).setValue(PLAYING, false));
    }

    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(SALOON, PLAYING);
    }

    @Override public VoxelShape getShape(BlockState state, BlockGetter world, BlockPos pos, CollisionContext context) {
        if (!state.getValue(SALOON)) return super.getShape(state, world, pos, context);
        var shape = saloonShapes.get(state.getValue(FACING), f -> rotateShapeForFacing(
                ModelVoxelShapeCache.shapeFromModelId("stardewcraft:decor/common/saloon_jukebox"), f));
        return state.getValue(PART) == Part.MAIN ? shape : shape.move(0, -1, 0);
    }

    @Override public VoxelShape getCollisionShape(BlockState state, BlockGetter world, BlockPos pos, CollisionContext context) {
        return state.getValue(SALOON) ? getShape(state, world, pos, context) : super.getCollisionShape(state, world, pos, context);
    }

    public static boolean isSaloonSite(Level level, BlockPos root) {
        return level.dimension() == ModDimensions.STARDEW_VALLEY && SALOON_POS.equals(root)
                && level.getBlockState(root).getOptionalValue(SALOON).orElse(false);
    }

    /** The installed cabinet and portable machine previously shared this exact two-cell state. */
    public static void restoreSaloon(ServerLevel level) {
        if (level.dimension() != ModDimensions.STARDEW_VALLEY) return;
        var lower = level.getBlockState(SALOON_POS);
        var upper = level.getBlockState(SALOON_POS.above());
        if (!lower.is(ModBlocks.JUKEBOX.get()) || lower.getValue(PART) != Part.MAIN
                || lower.getValue(FACING) != Direction.SOUTH || !upper.is(lower.getBlock())
                || upper.getValue(PART) != Part.EXTENSION || upper.getValue(FACING) != Direction.SOUTH) return;
        if (!lower.getValue(SALOON)) level.setBlock(SALOON_POS, lower.setValue(SALOON, true), Block.UPDATE_CLIENTS);
        if (!upper.getValue(SALOON)) level.setBlock(SALOON_POS.above(), upper.setValue(SALOON, true), Block.UPDATE_CLIENTS);
    }

    public static void showPlaying(ServerLevel level, BlockPos pos, boolean playing) {
        var main = level.getBlockState(pos);
        if (!main.is(ModBlocks.JUKEBOX.get()) || main.getValue(PART) != Part.MAIN || main.getValue(SALOON)
                || main.getValue(PLAYING) == playing) return;
        level.setBlock(pos, main.setValue(PLAYING, playing), Block.UPDATE_CLIENTS);
        var upper = level.getBlockState(pos.above());
        if (upper.is(main.getBlock()) && upper.getValue(PART) == Part.EXTENSION
                && upper.getValue(FACING) == main.getValue(FACING))
            level.setBlock(pos.above(), upper.setValue(PLAYING, playing), Block.UPDATE_CLIENTS);
    }

    @Override
    public void onRemove(BlockState state, Level level, BlockPos pos, BlockState next, boolean moving) {
        if (level instanceof ServerLevel server && !state.is(next.getBlock())) {
            JukeboxData.get(server).setTrack(pos, "");
        }
        super.onRemove(state, level, pos, next, moving);
    }
}
