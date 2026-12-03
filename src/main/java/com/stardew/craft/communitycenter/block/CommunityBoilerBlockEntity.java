package com.stardew.craft.communitycenter.block;

import com.stardew.craft.blockentity.ModBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;

public final class CommunityBoilerBlockEntity extends BlockEntity {
    public CommunityBoilerBlockEntity(BlockPos pos,BlockState state) { super(ModBlockEntities.COMMUNITY_BOILER.get(),pos,state); }
    @Override public void onLoad() { super.onLoad();if(level!=null&&!level.isClientSide)level.scheduleTick(worldPosition,getBlockState().getBlock(),1); }
    public AABB getRenderBoundingBox() { return getBlockState().getShape(level,worldPosition).bounds().move(worldPosition); }
}
