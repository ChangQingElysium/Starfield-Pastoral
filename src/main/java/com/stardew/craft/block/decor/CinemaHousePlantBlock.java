package com.stardew.craft.block.decor;

import com.stardew.craft.port.PortItemData;
import com.mojang.serialization.MapCodec;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import com.stardew.craft.port.net.minecraft.core.component.DataComponents;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import com.stardew.craft.port.net.minecraft.world.item.component.BlockItemStateProperties;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.minecraft.world.InteractionHand;
import com.stardew.craft.port.PortBlockInteraction;

public final class CinemaHousePlantBlock extends HorizontalDirectionalBlock implements PortBlockInteraction {
    public static final int LEAFY = 2, JADE = 8, OPAL = 9;
    public static final IntegerProperty STYLE = IntegerProperty.create("style", 0, OPAL);
    private static final VoxelShape[] OUTLINES = {
            box(2,0,2,14,16,14), box(2,0,2,14,12,14), box(2,0,2,14,16,14), box(2,0,2,14,16,14),
            box(1,0,1,15,12,15), box(3,0,3,13,12,13), box(3,0,3,13,14,13), box(3,0,3,13,12,13),
            box(2,0,3,14,16,13), box(3,0,3,13,16,13)
    };
    private static final VoxelShape SMALL_POT = box(4,0,4,12,5,12), WIDE_POT = box(3,0,3,13,6,13);

    public CinemaHousePlantBlock(Properties properties) {
        super(properties);
        registerDefaultState(defaultBlockState().setValue(FACING,Direction.NORTH).setValue(STYLE,LEAFY));
    }

    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block,BlockState> builder) { builder.add(FACING,STYLE); }
    public static int style(ItemStack stack) {
        Integer style = PortItemData.getOrDefault(stack, DataComponents.BLOCK_STATE,BlockItemStateProperties.EMPTY).get(STYLE);
        return style == null ? LEAFY : style;
    }
    public ItemStack plant(int style) {
        ItemStack item = new ItemStack(this);
        if (style != LEAFY) PortItemData.set(item, DataComponents.BLOCK_STATE,
                BlockItemStateProperties.EMPTY.with(STYLE,defaultBlockState().setValue(STYLE,style)));
        return item;
    }
    @Override public BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState().setValue(STYLE,style(context.getItemInHand())).setValue(FACING,context.getHorizontalDirection().getOpposite());
    }
    @Override public boolean canSurvive(BlockState state,LevelReader level,BlockPos pos) {
        return level.getBlockState(pos.below()).isFaceSturdy(level,pos.below(),Direction.UP);
    }
    @Override public BlockState updateShape(BlockState state,Direction face,BlockState neighbor,LevelAccessor level,BlockPos pos,BlockPos adjacent) {
        return face == Direction.DOWN && !state.canSurvive(level,pos) ? Blocks.AIR.defaultBlockState() : super.updateShape(state,face,neighbor,level,pos,adjacent);
    }
    // PORT(1.20.1): replay the 1.21 useItemOn/useWithoutItem dispatch.
    @Override
    public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player,
            InteractionHand hand, BlockHitResult hit) {
        return PortBlockInteraction.dispatch(this, state, level, pos, player, hand, hit);
    }

    @Override public InteractionResult useWithoutItem(BlockState state,Level level,BlockPos pos,Player player,BlockHitResult hit) {
        int style = state.getValue(STYLE);
        if (style >= JADE || !player.mayBuild()) return InteractionResult.PASS;
        if (!level.isClientSide) level.setBlock(pos,state.setValue(STYLE,(style+1)%8),UPDATE_ALL);
        return InteractionResult.sidedSuccess(level.isClientSide);
    }
    @Override public VoxelShape getShape(BlockState state,BlockGetter level,BlockPos pos,CollisionContext context) {
        return OUTLINES[state.getValue(STYLE)];
    }
    @Override public VoxelShape getCollisionShape(BlockState state,BlockGetter level,BlockPos pos,CollisionContext context) {
        return state.getValue(STYLE) >= JADE ? WIDE_POT : SMALL_POT;
    }
    @Override public BlockState rotate(BlockState state,Rotation rotation) { return state.setValue(FACING,rotation.rotate(state.getValue(FACING))); }
    @Override public BlockState mirror(BlockState state,Mirror mirror) { return state.rotate(mirror.getRotation(state.getValue(FACING))); }
    @Override public List<ItemStack> getDrops(BlockState state,LootParams.Builder builder) { return List.of(plant(state.getValue(STYLE))); }
    @Override public ItemStack getCloneItemStack(BlockGetter level, BlockPos pos, BlockState state) { return plant(state.getValue(STYLE)); }
}
