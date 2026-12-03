package com.stardew.craft.shop;

import com.stardew.craft.StardewCraft;
import com.stardew.craft.block.ModBlocks;
import com.stardew.craft.core.ModDimensions;
import com.stardew.craft.npc.runtime.NpcFriendshipDataManager;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import com.stardew.craft.port.net.neoforged.fml.common.EventBusSubscriber;
import com.stardew.craft.port.net.neoforged.neoforge.event.tick.LevelTickEvent;
import net.minecraft.world.InteractionHand;
import com.stardew.craft.port.PortBlockInteraction;

/** The shared sewer's map tile replaces Krobus at his usual stand after he moves in. */
@EventBusSubscriber(modid = StardewCraft.MODID)
public final class KrobusCashBoxBlock extends Block implements PortBlockInteraction {
    public static final BlockPos STAND = new BlockPos(30, 51, 54);
    private static final VoxelShape SHAPE = box(2, 0, 2, 14, 15, 14);

    public KrobusCashBoxBlock(Properties properties) {
        super(properties);
    }

    @SubscribeEvent
    public static void updateStall(LevelTickEvent.Post event) {
        if (event.getLevel() instanceof ServerLevel level && level.getGameTime() % 20 == 0) refresh(level);
    }

    public static void refresh(ServerLevel level) {
        if (level.dimension() != ModDimensions.STARDEW_VALLEY || !level.hasChunkAt(STAND)) return;
        var block = ModBlocks.KROBUS_CASH_BOX.get();
        var current = level.getBlockState(STAND);
        if (NpcFriendshipDataManager.get(level).spouseOwner("krobus") != null) {
            if (current.isAir() && level.getBlockState(STAND.below()).isFaceSturdy(level, STAND.below(), Direction.UP)) {
                level.setBlockAndUpdate(STAND, block.defaultBlockState());
            }
        } else if (current.is(block)) {
            level.removeBlock(STAND, false);
        }
    }

    @Override
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }

    // PORT(1.20.1): replay the 1.21 useItemOn/useWithoutItem dispatch.
    @Override
    public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player,
            InteractionHand hand, BlockHitResult hit) {
        return PortBlockInteraction.dispatch(this, state, level, pos, player, hand, hit);
    }

    @Override
    public InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (level.dimension() != ModDimensions.STARDEW_VALLEY || !pos.equals(STAND)) return InteractionResult.PASS;
        if (player instanceof ServerPlayer visitor && ShadowShopService.canUseBox(visitor)) {
            ShadowShopService.openShadowShop(visitor, true);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }
}
