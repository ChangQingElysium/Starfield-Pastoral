package com.stardew.craft.gingerisland;

import com.stardew.craft.block.decor.MapDecorStaticBlock;
import com.stardew.craft.blockentity.MusicCrystalBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

/** The approved single grey mesh is tinted by scene position, never five inventory variants. */
public final class MusicCrystalBlock extends MapDecorStaticBlock implements EntityBlock {
    public MusicCrystalBlock(Properties props,String model) { super(props,model); }
    @Override public RenderShape getRenderShape(BlockState state) { return RenderShape.INVISIBLE; }
    @Override public BlockEntity newBlockEntity(BlockPos pos,BlockState state) {
        return state.getValue(PART)==Part.MAIN ? new MusicCrystalBlockEntity(pos,state) : null;
    }
    @Override protected InteractionResult useWithoutItem(BlockState state,Level level,BlockPos pos,Player player,BlockHitResult hit) {
        if(state.getValue(PART)==Part.EXTENSION) return super.useWithoutItem(state,level,pos,player,hit);
        if(level.isClientSide) return InteractionResult.SUCCESS;
        return player instanceof ServerPlayer actor && IslandContext.canModifyAt(actor,pos)
                && level.getBlockEntity(pos) instanceof MusicCrystalBlockEntity crystal && crystal.play()
                ? InteractionResult.SUCCESS : InteractionResult.FAIL;
    }
}
