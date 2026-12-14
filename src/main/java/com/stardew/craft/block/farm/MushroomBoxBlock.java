package com.stardew.craft.block.farm;

import com.stardew.craft.block.shape.ModelVoxelShapeCache;
import com.stardew.craft.blockentity.MushroomBoxBlockEntity;
import com.stardew.craft.blockentity.UtilityDropHelper;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import com.stardew.craft.port.net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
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
import com.stardew.craft.port.PortBlockInteraction;

/**
 * 蘑菇培养盆（Mushroom Box）— 放置在农场洞穴内，每日产蘑菇。
 *
 * <p>生存模式不可破坏（strength=-1），不受活塞影响（PushReaction.BLOCK），
 * 不在创造栏出现，无掉落。</p>
 */
public class MushroomBoxBlock extends Block implements EntityBlock, PortBlockInteraction {

    public static final BooleanProperty READY = BooleanProperty.create("ready");

    public static final DirectionProperty FACING = BlockStateProperties.HORIZONTAL_FACING;

    private static final class Shapes {
        static final VoxelShape[] EMPTY = ModelVoxelShapeCache.horizontalShapes("stardewcraft:block/mushroom_box_empty", Direction.NORTH);
        static final VoxelShape[] FULL = ModelVoxelShapeCache.horizontalShapes("stardewcraft:block/mushroom_box_full", Direction.NORTH);
    }

    public MushroomBoxBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(READY, false).setValue(FACING, Direction.NORTH));
    }

    @Override
    protected void createBlockStateDefinition(@Nonnull StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(READY, FACING);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite());
    }

    @Override
    public BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
    }

    @Override
    public BlockState mirror(BlockState state, Mirror mirror) {
        return rotate(state, mirror.getRotation(state.getValue(FACING)));
    }

    @Override
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        VoxelShape[] shapes = state.getValue(READY) ? Shapes.FULL : Shapes.EMPTY;
        return shapes[ModelVoxelShapeCache.horizontalIndex(state.getValue(FACING))];
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(@Nonnull BlockPos pos, @Nonnull BlockState state) {
        return new MushroomBoxBlockEntity(pos, state);
    }

    // PORT(1.20.1): replay the 1.21 useItemOn/useWithoutItem dispatch.
    @Override
    public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player,
            InteractionHand hand, BlockHitResult hit) {
        return PortBlockInteraction.dispatch(this, state, level, pos, player, hand, hit);
    }

    @SuppressWarnings("null")
    @Override
    public ItemInteractionResult useItemOn(@Nonnull ItemStack stack, @Nonnull BlockState state, @Nonnull Level level,
                                              @Nonnull BlockPos pos, @Nonnull Player player, @Nonnull InteractionHand hand,
                                              @Nonnull BlockHitResult hit) {
        if (harvest(level, pos, player)) {
            return ItemInteractionResult.sidedSuccess(level.isClientSide);
        }
        return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
    }

    @SuppressWarnings("null")
    @Override
    public InteractionResult useWithoutItem(@Nonnull BlockState state, @Nonnull Level level, @Nonnull BlockPos pos,
                                               @Nonnull Player player, @Nonnull BlockHitResult hit) {
        if (harvest(level, pos, player)) {
            return level.isClientSide ? InteractionResult.SUCCESS : InteractionResult.CONSUME;
        }
        return InteractionResult.PASS;
    }

    private boolean harvest(Level level, BlockPos pos, Player player) {
        if (level.isClientSide) {
            BlockState state = level.getBlockState(pos);
            return state.hasProperty(READY) && state.getValue(READY);
        }
        BlockEntity be = level.getBlockEntity(pos);
        if (!(be instanceof MushroomBoxBlockEntity box)) return false;
        if (!box.isReady()) return false;
        ItemStack out = box.harvest();
        if (out.isEmpty()) return false;
        if (!player.addItem(out)) {
            player.drop(out, false);
        }
        UtilityDropHelper.grantHarvestRewards(level, pos, player, UtilityDropHelper.STANDARD_MACHINE_VANILLA_XP);
        // Foraging +5 (SDV: MachineData ExperienceGainOnHarvest "Foraging 5")
        if (player instanceof ServerPlayer sp) {
            com.stardew.craft.player.PlayerStardewDataAPI.addExperience(
                    sp, com.stardew.craft.player.SkillType.FORAGING, 5);
        }
        return true;
    }

    @Nullable
    @Override
    public <T extends BlockEntity> net.minecraft.world.level.block.entity.BlockEntityTicker<T> getTicker(
            @Nonnull Level level, @Nonnull BlockState state,
            @Nonnull net.minecraft.world.level.block.entity.BlockEntityType<T> type) {
        return null;
    }
}
