package com.stardew.craft.blockentity;

import com.stardew.craft.gingerisland.GingerIslandBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

public final class MusicCrystalBlockEntity extends BlockEntity {
    private BlockPos controller;
    private int index=-1;
    private long activated=-1000;
    public MusicCrystalBlockEntity(BlockPos pos,BlockState state) { super(ModBlockEntities.MUSIC_CRYSTAL.get(),pos,state); }
    public int index() { return index; }
    public double age(float partial) { return level==null?1000:level.getGameTime()-activated+partial; }
    public boolean bind(BlockPos owner,int note) {
        if(controller!=null && !controller.equals(owner) && level.hasChunkAt(controller)
                && level.getBlockState(controller).is(GingerIslandBlocks.get("ginger_crystal_cave_statue"))) return false;
        if(owner.equals(controller) && index==note) return true;
        controller=owner.immutable();index=note;changed();return true;
    }
    public boolean play() {
        if(level==null || level.isClientSide || controller==null || index<0 || index>4 || !level.hasChunkAt(controller)) return false;
        return level.getBlockEntity(controller) instanceof CrystalCaveBlockEntity cave
                && cave.crystal(index).equals(worldPosition) && cave.enter(index);
    }
    public void activate() { activated=level.getGameTime();changed(); }
    public void detach(BlockPos owner) {
        if(owner.equals(controller)) { controller=null;index=-1;activated=-1000;changed(); }
    }
    private void changed() { setChanged();level.sendBlockUpdated(worldPosition,getBlockState(),getBlockState(),3); }
    @Override protected void saveAdditional(CompoundTag tag) { net.minecraft.core.HolderLookup.Provider registries = com.stardew.craft.port.PortRegistries.lookup();
        super.saveAdditional(tag);if(controller!=null)tag.putLong("Controller",controller.asLong());
        tag.putInt("Note",index);tag.putLong("Activated",activated);
    }
    @Override public void load(CompoundTag tag) { net.minecraft.core.HolderLookup.Provider registries = com.stardew.craft.port.PortRegistries.lookup();
        super.load(tag);controller=tag.contains("Controller")?BlockPos.of(tag.getLong("Controller")):null;
        index=tag.contains("Note")?tag.getInt("Note"):-1;if(index<0 || index>4)index=-1;
        activated=tag.contains("Activated")?tag.getLong("Activated"):-1000;
    }
    @Override public CompoundTag getUpdateTag() { net.minecraft.core.HolderLookup.Provider registries = com.stardew.craft.port.PortRegistries.lookup(); var tag=new CompoundTag();saveAdditional(tag);return tag; }
    @Override public ClientboundBlockEntityDataPacket getUpdatePacket() { return ClientboundBlockEntityDataPacket.create(this); }
}
