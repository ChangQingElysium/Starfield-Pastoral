package com.stardew.craft.communitycenter.block;

import com.stardew.craft.communitycenter.menu.BundleRewardMenu;
import com.stardew.craft.communitycenter.reward.MissedRewardsService;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.*;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.*;
import java.util.List;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.level.Level;
import com.stardew.craft.port.PortBlockInteraction;

/** One bag, closed/open states. Scene instances contain no physical inventory and cannot lose rewards. */
public final class CommunityRewardsChestBlock extends Block implements PortBlockInteraction {
    public static final DirectionProperty FACING = BlockStateProperties.HORIZONTAL_FACING;
    public static final BooleanProperty OPEN = BlockStateProperties.OPEN;
    public static final BooleanProperty SCENE = BooleanProperty.create("scene");
    public CommunityRewardsChestBlock(Properties properties) {
        super(properties.pushReaction(PushReaction.BLOCK));
        registerDefaultState(defaultBlockState().setValue(FACING,Direction.NORTH).setValue(OPEN,false).setValue(SCENE,false));
    }
    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block,BlockState> builder) { builder.add(FACING,OPEN,SCENE); }
    @Override public VoxelShape getShape(BlockState state,BlockGetter level,BlockPos pos,CollisionContext context) {
        double height = state.getValue(OPEN) ? 16 : 12;
        return switch (state.getValue(FACING)) {
            case SOUTH -> box(1,0,3,15,height,14);
            case EAST -> box(3,0,1,14,height,15);
            case WEST -> box(2,0,1,13,height,15);
            default -> box(1,0,2,15,height,13);
        };
    }
    @Override public VoxelShape getCollisionShape(BlockState state,BlockGetter level,BlockPos pos,CollisionContext context) {
        // Keep the body collision stable; the flap stays within this one-cell envelope.
        return getShape(state.setValue(OPEN,false),level,pos,context);
    }
    @Override public BlockState getStateForPlacement(BlockPlaceContext context) {
        var pos = context.getClickedPos();
        if (!context.getLevel().getFluidState(pos).isEmpty()) return null;
        var state = defaultBlockState().setValue(FACING,context.getHorizontalDirection().getOpposite());
        return state.canSurvive(context.getLevel(),pos) ? state : null;
    }
    @Override public boolean canSurvive(BlockState state,LevelReader level,BlockPos pos) {
        return level.getBlockState(pos.below()).isFaceSturdy(level,pos.below(),Direction.UP);
    }
    @Override public BlockState updateShape(BlockState state,Direction side,BlockState neighbor,LevelAccessor level,BlockPos pos,BlockPos other) {
        return state.canSurvive(level,pos) ? state : Blocks.AIR.defaultBlockState();
    }
    @Override public boolean canBeReplaced(BlockState state,Fluid fluid) { return false; }
    @Override public float getDestroyProgress(BlockState state,Player player,BlockGetter level,BlockPos pos) {
        return state.getValue(SCENE) ? 0 : super.getDestroyProgress(state,player,level,pos);
    }
    @Override public List<ItemStack> getDrops(BlockState state,LootParams.Builder params) {
        return state.getValue(SCENE) ? List.of() : List.of(new ItemStack(this));
    }
    // PORT(1.20.1): replay the 1.21 useItemOn/useWithoutItem dispatch.
    @Override
    public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player,
            InteractionHand hand, BlockHitResult hit) {
        return PortBlockInteraction.dispatch(this, state, level, pos, player, hand, hit);
    }

    @Override public InteractionResult useWithoutItem(BlockState state,Level level,BlockPos pos,Player player,BlockHitResult hit) {
        if (player.isShiftKeyDown()) return InteractionResult.PASS;
        if (level.isClientSide) return InteractionResult.SUCCESS;
        if (!(player instanceof ServerPlayer sp)) return InteractionResult.PASS;
        var owner = CommunityBulletinBoardBlock.owner(sp.serverLevel(),pos);
        if (owner != null && com.stardew.craft.communitycenter.state.CommunityCenterOwnership.shares(sp.getUUID(), owner) && !MissedRewardsService.available(sp).isEmpty()) {
            if (sp.openMenu(new SimpleMenuProvider((id,inv,p) -> new BundleRewardMenu(id,inv,-1).atAnchor(pos),
                    Component.translatable("stardewcraft.bundle.rewards"))).isPresent()) {
                level.setBlock(pos,state.setValue(OPEN,true),3);
                level.scheduleTick(pos,this,20);
            }
        } else if (!state.getValue(SCENE)) level.setBlock(pos,state.cycle(OPEN),3);
        return InteractionResult.CONSUME;
    }
    @Override public void tick(BlockState state,ServerLevel level,BlockPos pos,RandomSource random) {
        boolean viewer = level.players().stream().anyMatch(p -> p.containerMenu instanceof BundleRewardMenu menu && menu.usesAnchor(pos));
        if (viewer) level.scheduleTick(pos,this,20);
        else if (state.getValue(OPEN)) level.setBlock(pos,state.setValue(OPEN,false),3);
    }
}
