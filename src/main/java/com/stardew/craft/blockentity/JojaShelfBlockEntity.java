package com.stardew.craft.blockentity;

import com.stardew.craft.block.decor.JojaShelfBlock;
import net.minecraft.core.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.*;
import net.minecraft.world.entity.player.*;
import net.minecraft.world.inventory.*;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;

/** Three levels, three places per side: eighteen real ItemStacks. */
public final class JojaShelfBlockEntity extends BlockEntity implements Container,MenuProvider {
    private final NonNullList<ItemStack> items=NonNullList.withSize(18,ItemStack.EMPTY);
    public JojaShelfBlockEntity(BlockPos p,BlockState s){super(ModBlockEntities.JOJA_SHELF.get(),p,s);}
    @Override public int getContainerSize(){return items.size();}
    @Override public int getMaxStackSize(){return 999;}
    @Override public boolean isEmpty(){return items.stream().allMatch(ItemStack::isEmpty);}
    @Override public ItemStack getItem(int i){return i>=0&&i<items.size()?items.get(i):ItemStack.EMPTY;}
    @Override public boolean canPlaceItem(int i,ItemStack stack){return i>=0&&i<items.size()&&getBlockState().getValue(JojaShelfBlock.DISPLAY)==0;}
    @Override public void setItem(int i,ItemStack stack){if(!canPlaceItem(i,stack))return;items.set(i,stack.copyWithCount(Math.min(stack.getCount(),stack.getMaxStackSize())));setChanged();}
    @Override public ItemStack removeItem(int i,int amount){if(i<0||i>=items.size()||amount<=0)return ItemStack.EMPTY;var result=ContainerHelper.removeItem(items,i,amount);if(!result.isEmpty())setChanged();return result;}
    @Override public ItemStack removeItemNoUpdate(int i){if(i<0||i>=items.size())return ItemStack.EMPTY;var result=ContainerHelper.takeItem(items,i);setChanged();return result;}
    @Override public void clearContent(){items.clear();setChanged();}
    @Override public boolean stillValid(Player p){return getBlockState().getValue(JojaShelfBlock.DISPLAY)==0&&Container.stillValidBlockEntity(this,p);}
    @Override public Component getDisplayName(){return Component.translatable("block.stardewcraft.supermarket_shelf_1");}
    @Override public AbstractContainerMenu createMenu(int id,Inventory inv,Player p){return new ChestMenu(MenuType.GENERIC_9x2,id,inv,this,2);}
    @Override public void setChanged(){super.setChanged();if(level==null||level.isClientSide||isRemoved())return;var s=level.getBlockState(worldPosition);if(!(s.getBlock()instanceof JojaShelfBlock block))return;level.sendBlockUpdated(worldPosition,s,s,3);for(var pos:block.placementPositions(worldPosition,s.getValue(JojaShelfBlock.FACING)))level.updateNeighbourForOutputSignal(pos,block);}
    @Override public void onLoad(){super.onLoad();if(level!=null&&!level.isClientSide)level.scheduleTick(worldPosition,getBlockState().getBlock(),1);}
    public void dropContents(){if(level==null||level.isClientSide)return;var copy=new SimpleContainer(items.stream().map(ItemStack::copy).toArray(ItemStack[]::new));items.clear();super.setChanged();Containers.dropContents(level,worldPosition,copy);}
    @Override protected void saveAdditional(CompoundTag tag){ net.minecraft.core.HolderLookup.Provider p = com.stardew.craft.port.PortRegistries.lookup();super.saveAdditional(tag);ContainerHelper.saveAllItems(tag,items);}
    @Override public void load(CompoundTag tag){ net.minecraft.core.HolderLookup.Provider p = com.stardew.craft.port.PortRegistries.lookup();super.load(tag);items.clear();ContainerHelper.loadAllItems(tag,items);}
    @Override public CompoundTag getUpdateTag(){ net.minecraft.core.HolderLookup.Provider p = com.stardew.craft.port.PortRegistries.lookup();return saveWithoutMetadata();}
    @Override public ClientboundBlockEntityDataPacket getUpdatePacket(){return ClientboundBlockEntityDataPacket.create(this);}
    public AABB getRenderBoundingBox(){return ((JojaShelfBlock)getBlockState().getBlock()).renderBounds(getBlockState(),worldPosition);}
}
