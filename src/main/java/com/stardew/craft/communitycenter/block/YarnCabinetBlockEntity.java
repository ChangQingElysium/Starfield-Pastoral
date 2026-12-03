package com.stardew.craft.communitycenter.block;

import com.stardew.craft.blockentity.ModBlockEntities;
import com.stardew.craft.communitycenter.menu.YarnCabinetMenu;
import net.minecraft.core.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.*;
import net.minecraft.world.entity.player.*;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.*;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;

public final class YarnCabinetBlockEntity extends BlockEntity implements Container, MenuProvider {
    public static final TagKey<Item> MATERIALS = TagKey.create(Registries.ITEM,new ResourceLocation("stardewcraft","yarn_cabinet_materials"));
    private final NonNullList<ItemStack> items = NonNullList.withSize(18,ItemStack.EMPTY);
    public YarnCabinetBlockEntity(BlockPos pos,BlockState state) { super(ModBlockEntities.YARN_CABINET.get(),pos,state); }
    public static boolean accepts(ItemStack stack) { return stack.is(MATERIALS); }
    @Override public boolean canPlaceItem(int slot,ItemStack stack) { return slot>=0 && slot<18 && accepts(stack); }
    @Override public int getContainerSize() { return 18; }
    @Override public int getMaxStackSize() { return 999; }
    @Override public boolean isEmpty() { return items.stream().allMatch(ItemStack::isEmpty); }
    @Override public ItemStack getItem(int slot) { return slot>=0&&slot<18 ? items.get(slot) : ItemStack.EMPTY; }
    @Override public ItemStack removeItem(int slot,int amount) {
        if(slot<0||slot>=18||amount<=0)return ItemStack.EMPTY;
        var out=ContainerHelper.removeItem(items,slot,amount);if(!out.isEmpty())setChanged();return out;
    }
    @Override public ItemStack removeItemNoUpdate(int slot) {
        if(slot<0||slot>=18)return ItemStack.EMPTY;
        var out=ContainerHelper.takeItem(items,slot);setChanged();return out;
    }
    @Override public void setItem(int slot,ItemStack stack) {
        if(slot<0||slot>=18||(!stack.isEmpty()&&!accepts(stack)))return;
        items.set(slot,stack.isEmpty()?ItemStack.EMPTY:stack.copyWithCount(Math.min(stack.getCount(),stack.getMaxStackSize())));setChanged();
    }
    @Override public void clearContent() { items.clear();setChanged(); }
    @Override public boolean stillValid(Player player) { return Container.stillValidBlockEntity(this,player); }
    @Override public Component getDisplayName() { return Component.translatable(getBlockState().getBlock().getDescriptionId()); }
    @Override public AbstractContainerMenu createMenu(int id,Inventory inv,Player player) { return new YarnCabinetMenu(id,inv,this); }
    @Override public void setChanged() {
        super.setChanged();
        if(level==null||level.isClientSide||isRemoved())return;
        var main=level.getBlockState(worldPosition);
        if(!(main.getBlock() instanceof YarnCabinetBlock block))return;
        if(main.getValue(YarnCabinetBlock.LEGACY))return;
        boolean stocked=!isEmpty();
        if(main.getValue(YarnCabinetBlock.STOCKED)==stocked)return;
        for(var pos:block.placementPositions(worldPosition,main.getValue(YarnCabinetBlock.FACING))) {
            var part=level.getBlockState(pos);
            if(part.is(block)&&worldPosition.equals(block.findMainPos(level,pos,part)))level.setBlock(pos,part.setValue(YarnCabinetBlock.STOCKED,stocked),3);
        }
    }
    @Override public void onLoad() { super.onLoad();if(level!=null&&!level.isClientSide)level.scheduleTick(worldPosition,getBlockState().getBlock(),1); }
    public void dropContents() {
        if(level==null||level.isClientSide)return;
        // Clear first so nested removal/neighbor updates cannot drop the inventory twice.
        var copy=new SimpleContainer(items.stream().map(ItemStack::copy).toArray(ItemStack[]::new));items.clear();super.setChanged();
        Containers.dropContents(level,worldPosition,copy);
    }
    @Override protected void saveAdditional(CompoundTag tag) { net.minecraft.core.HolderLookup.Provider provider = com.stardew.craft.port.PortRegistries.lookup(); super.saveAdditional(tag);ContainerHelper.saveAllItems(tag,items); }
    @Override public void load(CompoundTag tag) { net.minecraft.core.HolderLookup.Provider provider = com.stardew.craft.port.PortRegistries.lookup(); super.load(tag);items.clear();ContainerHelper.loadAllItems(tag,items); }
    public AABB getRenderBoundingBox() {
        if(getBlockState().getValue(YarnCabinetBlock.LEGACY))return new AABB(worldPosition).inflate(2);
        var facing=getBlockState().getValue(YarnCabinetBlock.FACING);var end=worldPosition.offset(YarnCabinetBlock.rotateOffset(new BlockPos(1,0,0),facing));
        return new AABB(Math.min(worldPosition.getX(),end.getX()),worldPosition.getY(),Math.min(worldPosition.getZ(),end.getZ()),Math.max(worldPosition.getX(),end.getX())+1,worldPosition.getY()+2,Math.max(worldPosition.getZ(),end.getZ())+1);
    }
}
