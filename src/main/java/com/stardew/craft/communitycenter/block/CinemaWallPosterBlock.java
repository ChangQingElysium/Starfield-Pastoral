package com.stardew.craft.communitycenter.block;

import com.stardew.craft.block.decor.DesertPrizeFurniture;
import com.stardew.craft.block.decor.FramedMoviePosterBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.BlockHitResult;

import javax.annotation.Nullable;

/** One placeable case. The pair reads left to right when facing the cinema. */
public final class CinemaWallPosterBlock extends DesertPrizeFurniture implements EntityBlock {
    private static final BooleanProperty PREVIEW_ONLY = BooleanProperty.create("preview_only");
    private static final int PAIR_DISTANCE = 16;

    public CinemaWallPosterBlock() {
        super(Properties.of().noOcclusion().strength(1.5F).sound(SoundType.METAL)
                        .lightLevel(state -> state.getValue(CELL) == 1 ? 8 : 0),
                "stardewcraft:block/cinema/wall_poster/held", 1, 2, 1, Mount.WALL, 0, 0, 10, 16, 27, 16);
        registerDefaultState(defaultBlockState().setValue(FramedMoviePosterBlock.FILM, 0).setValue(PREVIEW_ONLY, false));
    }

    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(FramedMoviePosterBlock.FILM, PREVIEW_ONLY);
    }

    @Override public @Nullable BlockState getStateForPlacement(BlockPlaceContext context) {
        var state = super.getStateForPlacement(context);
        return state == null ? null : state.setValue(PREVIEW_ONLY, context.isSecondaryUseActive());
    }

    boolean upcoming(Level level, BlockPos root, BlockState state) {
        if (state.getValue(PREVIEW_ONLY)) return true;
        var facing = state.getValue(FACING);
        for (int distance = 1; distance <= PAIR_DISTANCE; distance++) {
            var pos = root.relative(facing.getClockWise(), distance);
            if (!level.hasChunkAt(pos)) break;
            var other = level.getBlockState(pos);
            if (other.is(this) && other.getValue(PART) == Part.MAIN && other.getValue(FACING) == facing
                    && !other.getValue(PREVIEW_ONLY)) return true;
        }
        return false;
    }

    @Override protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (player instanceof ServerPlayer viewer) {
            var root = state.getValue(PART) == Part.MAIN ? pos : pos.below();
            CinemaPosterBlock.showProgramme(viewer, upcoming(level, root, state));
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return state.getValue(PART) == Part.MAIN ? new CinemaPosterBlock.Display(pos, state) : null;
    }

    @Override public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return CinemaPosterBlock.displayTicker(level, type);
    }
}
