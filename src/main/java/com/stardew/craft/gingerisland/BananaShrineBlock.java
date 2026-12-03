package com.stardew.craft.gingerisland;

import com.stardew.craft.block.decor.MapDecorStaticBlock;
import com.stardew.craft.blockentity.BananaShrineBlockEntity;
import com.stardew.craft.blockentity.ModBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import com.stardew.craft.port.net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

/** Existing three-cell altar, now accepting its original banana offering. */
public final class BananaShrineBlock extends MapDecorStaticBlock implements EntityBlock {
    public static final ResourceLocation BANANA = new ResourceLocation("stardewcraft", "banana");
    public BananaShrineBlock(Properties properties, String model) { super(properties, model); }

    @Override public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return state.getValue(PART)==Part.MAIN ? new BananaShrineBlockEntity(pos,state) : null;
    }

    @Override public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return !level.isClientSide && type==ModBlockEntities.BANANA_SHRINE.get()
                ? (world,pos,actual,be)->((BananaShrineBlockEntity)be).serverTick() : null;
    }

    @Override public ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos,
            Player player, InteractionHand hand, BlockHitResult hit) {
        if(state.getValue(PART)==Part.EXTENSION) return super.useItemOn(stack,state,level,pos,player,hand,hit);
        if(!BuiltInRegistries.ITEM.getKey(stack.getItem()).equals(BANANA))
            return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        if(level.isClientSide) return ItemInteractionResult.SUCCESS;
        if(!(player instanceof ServerPlayer actor) || !IslandContext.canModifyAt(actor,pos)
                || !(level.getBlockEntity(pos) instanceof BananaShrineBlockEntity shrine) || !shrine.offer())
            return ItemInteractionResult.FAIL;
        if(!player.getAbilities().instabuild) stack.shrink(1);
        return ItemInteractionResult.SUCCESS;
    }

    @Override public void onRemove(BlockState state, Level level, BlockPos pos, BlockState next, boolean moving) {
        if(!state.is(next.getBlock()) && !level.isClientSide && state.getValue(PART)==Part.MAIN
                && level.getBlockEntity(pos) instanceof BananaShrineBlockEntity shrine) shrine.finishInterrupted();
        super.onRemove(state,level,pos,next,moving);
    }
}
