package com.stardew.craft.blockentity;
import com.stardew.craft.block.decor.JojaEntryBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
public final class JojaEntryBlockEntity extends BlockEntity {
    public JojaEntryBlockEntity(BlockPos p,BlockState s){super(ModBlockEntities.JOJA_ENTRY.get(),p,s);}
    @Override public void onLoad(){super.onLoad();if(level!=null&&!level.isClientSide)level.scheduleTick(worldPosition,getBlockState().getBlock(),1);}
    public AABB getRenderBoundingBox(){return ((JojaEntryBlock)getBlockState().getBlock()).renderBounds(getBlockState(),worldPosition);}
}
