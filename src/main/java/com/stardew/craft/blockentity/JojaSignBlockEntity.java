package com.stardew.craft.blockentity;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;

/** Visual assembly only; no ticker or inventory. */
public final class JojaSignBlockEntity extends BlockEntity {
    public JojaSignBlockEntity(BlockPos pos,BlockState state){super(ModBlockEntities.JOJA_SIGN.get(),pos,state);}
    public AABB getRenderBoundingBox(){return getBlockState().getShape(level,worldPosition).bounds().move(worldPosition);}
}
