package com.stardew.craft.communitycenter.block;

import com.stardew.craft.blockentity.ModBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;

public final class CommunityBulletinBoardBlockEntity extends BlockEntity {
    private int syncTicks;
    public CommunityBulletinBoardBlockEntity(BlockPos pos,BlockState state) { super(ModBlockEntities.COMMUNITY_BULLETIN_BOARD.get(),pos,state); }
    public static void serverTick(ServerLevel level,BlockPos pos,BlockState state,CommunityBulletinBoardBlockEntity be) {
        if(++be.syncTicks<100)return;be.syncTicks=0;
        if(!(state.getBlock() instanceof CommunityBulletinBoardBlock board))return;
        var phase=CommunityBulletinBoardBlock.phaseForOwner(level,CommunityBulletinBoardBlock.owner(level,pos));
        if(phase!=state.getValue(CommunityBulletinBoardBlock.PHASE))board.setPhase(level,pos,phase);
    }
    public AABB getRenderBoundingBox() {
        var state=getBlockState();var facing=state.getValue(CommunityBulletinBoardBlock.FACING);
        var a=worldPosition.offset(CommunityBulletinBoardBlock.rotateOffset(new BlockPos(-1,0,0),facing));
        var b=worldPosition.offset(CommunityBulletinBoardBlock.rotateOffset(new BlockPos(1,0,0),facing));
        return new AABB(Math.min(a.getX(),b.getX()),worldPosition.getY(),Math.min(a.getZ(),b.getZ()),Math.max(a.getX(),b.getX())+1,worldPosition.getY()+(state.getValue(CommunityBulletinBoardBlock.PHASE)==CommunityBulletinBoardBlock.Phase.RESTORED?2:3),Math.max(a.getZ(),b.getZ())+1);
    }
}
