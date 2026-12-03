package com.stardew.craft.block.decor;

import com.stardew.craft.block.ModBlocks;
import com.stardew.craft.network.ObjectDialogueService;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.SignBlockEntity;
import net.minecraft.world.level.block.entity.SignText;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

public final class WitchWallBroomBlock extends MapDecorWallStaticBlock {
    private static final BooleanProperty TOP = BooleanProperty.create("top");
    private static final BlockPos SITE = new BlockPos(48, 40, -254);
    private static final VoxelShape SHAPE = Shapes.or(Block.box(1, 1, 10, 15, 16, 14),
            Block.box(5.5, 16, 10, 10.5, 18, 14), Block.box(7, 18, 11.5, 9, 42, 13.5),
            Block.box(6, 34, 11, 10, 36, 16));

    public WitchWallBroomBlock(Properties properties) {
        super(properties, "stardewcraft:block/witch_hut/wall_broom/brush");
        registerDefaultState(defaultBlockState().setValue(TOP, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(TOP);
    }

    @Override
    protected VoxelShape canonicalShape() {
        return SHAPE;
    }

    @Override
    protected BlockState extensionState(BlockState main, BlockPos offset) {
        return super.extensionState(main, offset).setValue(TOP, offset.getY() == 2);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (player.isSpectator()) return InteractionResult.PASS;
        if (player instanceof ServerPlayer reader) ObjectDialogueService.show(reader, "stardewcraft.witch_hut.broom");
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    public void installAtHut(ServerLevel level) {
        if (!level.hasChunkAt(SITE) || !level.getBlockState(SITE).is(Blocks.SPRUCE_HANGING_SIGN)
                || !(level.getBlockEntity(SITE) instanceof SignBlockEntity sign) || !sign.isWaxed()
                || !blank(sign.getFrontText()) || !blank(sign.getBackText())) return;
        var pineFence = ModBlocks.NEW_TREE_BUILDING_BLOCKS.get("pine_planks_fence").get();
        var middle = SITE.above();
        var top = SITE.above(2);
        var oldMiddle = level.getBlockState(middle);
        var oldTop = level.getBlockState(top);
        var main = defaultBlockState().setValue(FACING, Direction.SOUTH);
        if (!oldMiddle.is(pineFence) || !oldTop.is(pineFence) || !main.canSurvive(level, SITE)) return;
        // Replace the empty sign last. Until then its block entity and both texts remain intact.
        int flags = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE;
        if (!level.setBlock(top, extensionState(main, top.subtract(SITE)), flags)) return;
        if (!level.setBlock(middle, extensionState(main, middle.subtract(SITE)), flags)
                || !level.setBlock(SITE, main, flags)) {
            level.setBlock(middle, oldMiddle, flags);
            level.setBlock(top, oldTop, flags);
            return;
        }
        for (int dy = 0; dy < 3; dy++) level.updateNeighborsAt(SITE.above(dy), this);
    }

    private static boolean blank(SignText text) {
        for (int i = 0; i < 4; i++) {
            if (!text.getMessage(i, false).getString().isEmpty() || !text.getMessage(i, true).getString().isEmpty())
                return false;
        }
        return true;
    }
}
