package com.stardew.craft.block.decor;

import com.stardew.craft.blockentity.TableDisplayBlockEntity;
import com.stardew.craft.festival.FairFestivalService;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import com.stardew.craft.port.net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.BooleanOp;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import javax.annotation.Nullable;

/** A single fair fixture, with one independently rendered exhibit per cell. */
public final class FairGrangeStandBlock extends MapDecorStaticBlock implements EntityBlock {
    public static final IntegerProperty CELL = IntegerProperty.create("cell", 0, 8);
    private static final int CENTER = 4;

    public FairGrangeStandBlock(Properties properties) {
        super(properties, "stardewcraft:block/festival/grange/stand_proxy");
        registerDefaultState(defaultBlockState().setValue(CELL, CENTER));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(CELL);
    }

    @Override
    protected BlockState extensionState(BlockState main, BlockPos offset) {
        var local = new CellOffset(offset.getX(), offset.getY(), offset.getZ()).unrotateY(main.getValue(FACING));
        return super.extensionState(main, offset).setValue(CELL, CENTER + local.dx() + 3 * local.dz());
    }

    @Override
    protected @Nullable CellOffset findOffsetForExtension(BlockGetter level, BlockPos pos, BlockState state) {
        int cell = state.getValue(CELL);
        var facing = state.getValue(FACING);
        var offset = new CellOffset(cell % 3 - 1, 0, cell / 3 - 1).rotateY(facing);
        var root = level.getBlockState(pos.offset(-offset.dx(), 0, -offset.dz()));
        return cell != CENTER && root.is(this) && root.getValue(PART) == Part.MAIN && root.getValue(FACING) == facing
                ? offset : null;
    }

    @Override
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return Shapes.join(super.getShape(state, level, pos, context), Shapes.block(), BooleanOp.AND);
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new TableDisplayBlockEntity(pos, state);
    }

    @Override
    public ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos,
                                              Player player, InteractionHand hand, BlockHitResult hit) {
        return interact(level, pos, player) ? ItemInteractionResult.sidedSuccess(level.isClientSide)
                : ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
    }

    @Override
    public InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        return interact(level, pos, player) ? InteractionResult.sidedSuccess(level.isClientSide) : InteractionResult.PASS;
    }

    private boolean interact(Level level, BlockPos pos, Player player) {
        if (level.dimension() != com.stardew.craft.core.ModDimensions.STARDEW_VALLEY
                || !FairFestivalService.isPlayerGrangeDisplayTable(pos)) return false;
        return level.isClientSide || player instanceof ServerPlayer guest && FairFestivalService.openGrangeDisplay(guest);
    }
}
