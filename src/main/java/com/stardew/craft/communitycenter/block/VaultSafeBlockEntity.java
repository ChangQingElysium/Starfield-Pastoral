package com.stardew.craft.communitycenter.block;

import com.stardew.craft.blockentity.ModBlockEntities;
import com.stardew.craft.communitycenter.menu.VaultSafeMenu;
import net.minecraft.core.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.*;
import net.minecraft.world.entity.player.*;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.*;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;

public final class VaultSafeBlockEntity extends BlockEntity implements Container, MenuProvider {
    private final NonNullList<ItemStack> items = NonNullList.withSize(27,ItemStack.EMPTY);
    public boolean discardEmptyOnRemoval;
    private int viewers;
    public int openers(){return viewers;}
    public VaultSafeBlockEntity(BlockPos pos,BlockState state) { super(ModBlockEntities.VAULT_SAFE.get(),pos,state); }
    public static boolean accepts(ItemStack stack) { return !stack.isEmpty() && stack.getItem().canFitInsideContainerItems(); }
    @Override public boolean canPlaceItem(int slot,ItemStack stack) { return slot>=0 && slot<27 && getBlockState().getValue(VaultSafeBlock.PHASE)!=VaultSafeBlock.Phase.BROKEN && accepts(stack); }
    @Override public int getContainerSize() { return 27; }
    @Override public int getMaxStackSize() { return 999; }
    @Override public boolean isEmpty() { return items.stream().allMatch(ItemStack::isEmpty); }
    @Override public ItemStack getItem(int slot) { return slot>=0&&slot<27 ? items.get(slot) : ItemStack.EMPTY; }
    @Override public ItemStack removeItem(int slot,int amount) {
        if(slot<0||slot>=27||amount<=0)return ItemStack.EMPTY;
        var out=ContainerHelper.removeItem(items,slot,amount);if(!out.isEmpty())setChanged();return out;
    }
    @Override public ItemStack removeItemNoUpdate(int slot) {
        if(slot<0||slot>=27)return ItemStack.EMPTY;
        var out=ContainerHelper.takeItem(items,slot);setChanged();return out;
    }
    @Override public void setItem(int slot,ItemStack stack) {
        if(slot<0||slot>=27||(!stack.isEmpty()&&!canPlaceItem(slot,stack)))return;
        items.set(slot,stack.isEmpty()?ItemStack.EMPTY:stack.copyWithCount(Math.min(stack.getCount(),stack.getMaxStackSize())));setChanged();
    }
    @Override public void clearContent() { items.clear();setChanged(); }
    @Override public boolean stillValid(Player player) { if(!Container.stillValidBlockEntity(this,player)||getBlockState().getValue(VaultSafeBlock.PHASE)==VaultSafeBlock.Phase.CLOSED)return false;
        if(level instanceof net.minecraft.server.level.ServerLevel server){var owner=CommunityBulletinBoardBlock.owner(server,worldPosition);return owner==null||com.stardew.craft.communitycenter.state.CommunityCenterOwnership.shares(player.getUUID(),owner);}return true; }
    @Override public Component getDisplayName() { return Component.translatable(getBlockState().getBlock().getDescriptionId()); }
    @Override public AbstractContainerMenu createMenu(int id,Inventory inv,Player player) { return new VaultSafeMenu(id,inv,this); }
    @Override public void startOpen(Player player){if(!player.isSpectator())viewers++;}
    @Override public void stopOpen(Player player){
        if(!player.isSpectator())viewers=Math.max(0,viewers-1);
        if(viewers==0&&level!=null&&!level.isClientSide&&!isRemoved()&&getBlockState().getValue(VaultSafeBlock.PHASE)==VaultSafeBlock.Phase.OPEN)
            ((VaultSafeBlock)getBlockState().getBlock()).setPhase(level,worldPosition,getBlockState(),VaultSafeBlock.Phase.CLOSED);
    }
    @Override public void onLoad() { super.onLoad();if(level!=null&&!level.isClientSide)level.scheduleTick(worldPosition,getBlockState().getBlock(),1); }
    @Override protected void saveAdditional(CompoundTag tag) { net.minecraft.core.HolderLookup.Provider provider = com.stardew.craft.port.PortRegistries.lookup(); super.saveAdditional(tag);ContainerHelper.saveAllItems(tag,items); }
    @Override public void load(CompoundTag tag) { net.minecraft.core.HolderLookup.Provider provider = com.stardew.craft.port.PortRegistries.lookup(); super.load(tag);items.clear();ContainerHelper.loadAllItems(tag,items); }
    public AABB getRenderBoundingBox(){return getBlockState().getShape(level,worldPosition).bounds().move(worldPosition);}
}
