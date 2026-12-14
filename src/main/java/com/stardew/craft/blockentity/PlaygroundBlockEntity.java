package com.stardew.craft.blockentity;

import com.stardew.craft.block.decor.BirdSpringRiderBlock;
import com.stardew.craft.block.decor.BirdSpringRiderBlock.Finish;
import com.stardew.craft.block.decor.PlaygroundBlock;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;

/** Only the owner of a painted bird stores a finish. */
public final class PlaygroundBlockEntity extends BlockEntity {
    private static final String RIDER_FINISH = "RiderFinish";
    private Finish riderFinish = Finish.PURPLE;

    public Finish riderFinish() {
        return riderFinish;
    }

    public void setRiderFinish(Finish finish) {
        if (riderFinish == finish) return;
        riderFinish = finish;
        setChanged();
        if (level != null) level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 2);
    }

    @Override
    protected void saveAdditional(CompoundTag tag) { net.minecraft.core.HolderLookup.Provider provider = com.stardew.craft.port.PortRegistries.lookup();
        super.saveAdditional(tag);
        if (riderFinish != Finish.PURPLE) tag.putInt(RIDER_FINISH, riderFinish.ordinal());
    }

    @Override
    public void load(CompoundTag tag) { net.minecraft.core.HolderLookup.Provider provider = com.stardew.craft.port.PortRegistries.lookup();
        super.load(tag);
        riderFinish = Finish.fromId(tag.getInt(RIDER_FINISH));
    }

    @Override
    public CompoundTag getUpdateTag() { net.minecraft.core.HolderLookup.Provider provider = com.stardew.craft.port.PortRegistries.lookup();
        var tag = super.getUpdateTag();
        if (getBlockState().getBlock() instanceof BirdSpringRiderBlock)
            tag.putInt(RIDER_FINISH, riderFinish.ordinal());
        return tag;
    }

    @Override
    public ClientboundBlockEntityDataPacket getUpdatePacket() {
        return getBlockState().getBlock() instanceof BirdSpringRiderBlock
                ? ClientboundBlockEntityDataPacket.create(this) : null;
    }

    public PlaygroundBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.PLAYGROUND.get(), pos, state);
    }

    public AABB getRenderBoundingBox() {
        int radius = ((PlaygroundBlock) getBlockState().getBlock()).isSlide() ? 5 : 3;
        return new AABB(worldPosition.getX() - radius, worldPosition.getY(), worldPosition.getZ() - radius,
                worldPosition.getX() + radius + 1, worldPosition.getY() + 5, worldPosition.getZ() + radius + 1);
    }
}
