package com.stardew.craft.blockentity;

import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/** The synchronized door state owns collision and passage. Only the client interpolates the leaf. */
public final class HutchDoorBlockEntity extends BlockEntity {
    private static final float[] DEGREES = {0, 12, 45, 78, 90};
    private static final float DURATION = 8;
    private long changedAt;
    private float start;
    private boolean opening;

    public HutchDoorBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.HUTCH_DOOR.get(), pos, state);
        opening = state.getValue(DoorBlock.OPEN);
        start = opening ? DURATION : 0;
    }

    @Override
    public void setBlockState(BlockState state) {
        super.setBlockState(state);
        boolean next = state.getValue(DoorBlock.OPEN);
        if (next == opening) {
            return;
        }
        if (level != null && level.isClientSide) {
            long now = level.getGameTime();
            start = progress(now - changedAt);
            changedAt = now;
        } else {
            start = next ? DURATION : 0;
        }
        opening = next;
    }

    private float progress(float elapsed) {
        return Mth.clamp(start + (opening ? elapsed : -elapsed), 0, DURATION);
    }

    public float angle(float partialTick) {
        if (level == null) {
            return opening ? 90 : 0;
        }
        float frame = progress(level.getGameTime() - changedAt + partialTick) / 2;
        int index = Math.min((int) frame, DEGREES.length - 2);
        return Mth.lerp(frame - index, DEGREES[index], DEGREES[index + 1]);
    }
}
