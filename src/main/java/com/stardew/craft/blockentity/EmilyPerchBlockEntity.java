package com.stardew.craft.blockentity;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

public final class EmilyPerchBlockEntity extends BlockEntity {
    private long lastCall = Long.MIN_VALUE;

    public EmilyPerchBlockEntity(BlockPos pos,BlockState state) {
        super(ModBlockEntities.EMILY_PERCH.get(),pos,state);
    }

    public long lastCall() { return lastCall; }

    @Override public boolean triggerEvent(int id,int param) {
        if (id!=1 || level==null) return super.triggerEvent(id,param);
        lastCall=level.getGameTime();
        return true;
    }
}
