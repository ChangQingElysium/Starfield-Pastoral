package com.stardew.craft.blockentity;

import com.stardew.craft.core.ModDimensions;
import com.stardew.craft.farm.FarmSlimeRange;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;

public final class WickedStatueBlockEntity extends BlockEntity {
    private long shakeStart = -100;
    private long placedInterval = Long.MIN_VALUE;

    public WickedStatueBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.WICKED_STATUE.get(), pos, state);
    }

    public void checkEncounter() {
        if (!(level instanceof ServerLevel server) || server.dimension() != ModDimensions.STARDEW_VALLEY) return;
        long now = TimedProductionBlockEntity.getCurrentAbsMinute() / 10;
        if (placedInterval == Long.MIN_VALUE) placedInterval = now;
        if ((server.getGameTime() & 3) != 0) return;
        var lit = BlockStateProperties.LIT;
        var state = getBlockState();
        var farm = FarmSlimeRange.surfaceFarm(server, worldPosition);
        boolean active = farm != null && farm.statuePulse() == now && (now != placedInterval || state.getValue(lit));
        if (state.getValue(lit) == active) return;
        var upper = server.getBlockState(worldPosition.above());
        if (!upper.is(state.getBlock())) return;
        server.setBlock(worldPosition.above(), upper.setValue(lit, active), Block.UPDATE_CLIENTS);
        server.setBlock(worldPosition, state.setValue(lit, active), Block.UPDATE_CLIENTS);
        if (active) server.blockEvent(worldPosition, state.getBlock(), 1, 0);
    }

    @Override public boolean triggerEvent(int event, int value) {
        if (event != 1 || level == null) return false;
        shakeStart = level.getGameTime();
        return true;
    }

    public boolean shaking(long tick) { return tick - shakeStart < 20; }
}
