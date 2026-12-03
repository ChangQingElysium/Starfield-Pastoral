package com.stardew.craft.gingerisland;

import com.stardew.craft.blockentity.CrystalCaveBlockEntity;
import com.stardew.craft.blockentity.ModBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.phys.BlockHitResult;

public final class CrystalCaveStatueBlock extends GingerIslandStateDecorBlock implements EntityBlock {
    public CrystalCaveStatueBlock(Properties props,GingerIslandAssets.BlockAsset asset) {
        super(props,asset);registerDefaultState(defaultBlockState().setValue(ACTIVE,false));
    }
    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block,BlockState> builder) {
        super.createBlockStateDefinition(builder);builder.add(ACTIVE);
    }
    @Override public BlockEntity newBlockEntity(BlockPos pos,BlockState state) {
        return state.getValue(PART)==Part.MAIN ? new CrystalCaveBlockEntity(pos,state) : null;
    }
    @Override public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level,BlockState state,BlockEntityType<T> type) {
        return !level.isClientSide && type==ModBlockEntities.CRYSTAL_CAVE.get()
                ? (world,pos,actual,be)->((CrystalCaveBlockEntity)be).serverTick() : null;
    }
    @Override public int getLightEmission(BlockState state,BlockGetter level,BlockPos pos) {
        return state.getValue(ACTIVE) && state.getValue(PART)==Part.MAIN ? 12 : 0;
    }
    @Override protected InteractionResult useWithoutItem(BlockState state,Level level,BlockPos pos,Player player,BlockHitResult hit) {
        if(state.getValue(PART)==Part.EXTENSION) return super.useWithoutItem(state,level,pos,player,hit);
        if(level.isClientSide) return InteractionResult.SUCCESS;
        return player instanceof ServerPlayer actor && IslandContext.canModifyAt(actor,pos)
                && level.getBlockEntity(pos) instanceof CrystalCaveBlockEntity cave && cave.start()
                ? InteractionResult.SUCCESS : InteractionResult.FAIL;
    }
    @Override public void onRemove(BlockState state,Level level,BlockPos pos,BlockState next,boolean moving) {
        if(!state.is(next.getBlock()) && !level.isClientSide && state.getValue(PART)==Part.MAIN
                && level.getBlockEntity(pos) instanceof CrystalCaveBlockEntity cave) cave.detach();
        super.onRemove(state,level,pos,next,moving);
    }
    public boolean canDiscardOrphan(net.minecraft.world.level.LevelReader level,BlockPos pos,BlockState state) {
        if(!state.is(this) || state.getValue(PART)!=Part.EXTENSION) return false;
        for(CellOffset offset:occupiedOffsets(state.getValue(FACING)))
            if(!level.hasChunkAt(pos.offset(-offset.dx(),-offset.dy(),-offset.dz()))) return false;
        return findMainPos(level,pos,state)==null && level.getBlockEntity(pos)==null;
    }
}
