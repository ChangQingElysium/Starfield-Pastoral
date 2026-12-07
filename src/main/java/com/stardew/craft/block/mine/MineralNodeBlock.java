package com.stardew.craft.block.mine;

import com.stardew.craft.block.shape.ModelVoxelShapeCache;
import com.stardew.craft.event.MiningVanillaExperienceEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import com.stardew.craft.port.net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import java.util.Objects;
import com.stardew.craft.port.PortBlockInteraction;

/**
 * 直接采集矿物节点：右键可拾取，左键可正常破坏。
 */
public class MineralNodeBlock extends Block implements PortBlockInteraction {
    public static final BooleanProperty PLACED_BY_PLAYER = BooleanProperty.create("placed_by_player");
    public static final DirectionProperty FACING = BlockStateProperties.HORIZONTAL_FACING;
    private final VoxelShape[] shapes;

    @SuppressWarnings("null")
    public MineralNodeBlock(Properties properties, VoxelShape shape) {
        super(properties);
        this.shapes = ModelVoxelShapeCache.horizontalShapes(shape, Direction.NORTH);
        registerDefaultState(this.stateDefinition.any().setValue(PLACED_BY_PLAYER, false).setValue(FACING, Direction.NORTH));
    }

    @Override
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return shapes[ModelVoxelShapeCache.horizontalIndex(state.getValue(FACING))];
    }

    @Override
    protected void createBlockStateDefinition(@Nonnull StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(PLACED_BY_PLAYER, FACING);
    }

    @Override
    public @Nullable BlockState getStateForPlacement(@Nullable BlockPlaceContext context) {
        var state = defaultBlockState().setValue(PLACED_BY_PLAYER, true);
        return context == null ? state : state.setValue(FACING, context.getHorizontalDirection().getOpposite());
    }

    @Override
    public BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
    }

    @Override
    public BlockState mirror(BlockState state, Mirror mirror) {
        return state.rotate(mirror.getRotation(state.getValue(FACING)));
    }

    // PORT(1.20.1): replay the 1.21 useItemOn/useWithoutItem dispatch.
    @Override
    public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player,
            InteractionHand hand, BlockHitResult hit) {
        return PortBlockInteraction.dispatch(this, state, level, pos, player, hand, hit);
    }

    @Override
    public InteractionResult useWithoutItem(@Nonnull BlockState state,
                                               @Nonnull Level level,
                                               @Nonnull BlockPos pos,
                                               @Nonnull Player player,
                                               @Nonnull BlockHitResult hitResult) {
        return pickNode(state, level, pos, player);
    }

    @Override
    public ItemInteractionResult useItemOn(@Nonnull ItemStack stack,
                                              @Nonnull BlockState state,
                                              @Nonnull Level level,
                                              @Nonnull BlockPos pos,
                                              @Nonnull Player player,
                                              @Nonnull InteractionHand hand,
                                              @Nonnull BlockHitResult hitResult) {
        pickNode(state, level, pos, player);
        return ItemInteractionResult.sidedSuccess(level.isClientSide);
    }

    private InteractionResult pickNode(BlockState state, Level level, BlockPos pos, Player player) {
        if (!level.isClientSide) {
            ItemStack stack = new ItemStack(Objects.requireNonNull(this.asItem()));
            if (!player.addItem(stack)) {
                popResource(level, pos, stack);
            }
            MiningVanillaExperienceEvents.awardNodePickupExperience(player, state);
            level.setBlock(pos, Objects.requireNonNull(net.minecraft.world.level.block.Blocks.AIR.defaultBlockState()), Block.UPDATE_ALL);
            level.playSound(null, pos, Objects.requireNonNull(SoundEvents.ITEM_PICKUP), SoundSource.PLAYERS, 0.2F, 1.0F);
        }

        return InteractionResult.sidedSuccess(level.isClientSide);
    }
}
