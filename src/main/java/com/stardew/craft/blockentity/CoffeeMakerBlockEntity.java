package com.stardew.craft.blockentity;

import com.stardew.craft.port.PortItemStacks;
import com.stardew.craft.block.utility.SodaMachineBlock;
import com.stardew.craft.item.ModItems;
import com.stardew.craft.time.StardewTimeManager;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.items.IItemHandler;

import javax.annotation.Nullable;

@SuppressWarnings("null")
public class CoffeeMakerBlockEntity extends BlockEntity implements UtilityAutomationAccess, AdvanceableUtility, UtilityMachineInfo {
    private static final String TAG_PRODUCT = "product";
    private static final String TAG_READY = "ready";
    private static final String TAG_LAST_DAY = "lastDayIndex";

    private ItemStack product = ItemStack.EMPTY;
    private boolean ready = false;
    private long lastDayIndex = -1;
    private final UtilityItemHandler automationItemHandler = new UtilityItemHandler(this);

    public CoffeeMakerBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.COFFEE_MAKER.get(), pos, state);
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, CoffeeMakerBlockEntity be) {
        if (level.isClientSide) {
            return;
        }
        be.refreshForToday();
    }

    public void refreshForToday() {
        long currentDayIndex = StardewTimeManager.get().getAbsoluteDay();
        if (lastDayIndex < 0) {
            lastDayIndex = currentDayIndex;
            setChanged();
            return;
        }

        if (currentDayIndex == lastDayIndex || isSodaMachine() && currentDayIndex < lastDayIndex) {
            return;
        }

        lastDayIndex = currentDayIndex;
        setChanged();
        if (product.isEmpty() || !ready) {
            if (product.isEmpty()) product = dailyDrink();
            ready = true;
            syncToClient();
        }
    }

    private boolean isSodaMachine() {
        return getBlockState().getBlock() instanceof SodaMachineBlock;
    }

    private ItemStack dailyDrink() {
        return isSodaMachine() ? ModItems.JOJA_COLA.toStack() : ModItems.COFFEE.toStack();
    }

    public boolean isReady() {
        return ready;
    }

    public boolean isWorking() {
        return false;
    }

    public ItemStack getProduct() {
        return product;
    }

    public ItemStack harvestOne() {
        if (isSodaMachine() && level != null && !level.isClientSide) refreshForToday();
        if (!ready || product.isEmpty()) {
            return ItemStack.EMPTY;
        }
        ItemStack out = product.copy();
        product = ItemStack.EMPTY;
        ready = false;
        setChanged();
        syncToClient();
        return out;
    }

    public IItemHandler getAutomationItemHandler() {
        return automationItemHandler;
    }

    @Override
    public void advanceDays(int days) {
        if (days <= 0) {
            return;
        }
        Level currentLevel = level;
        if (currentLevel == null || currentLevel.isClientSide) {
            return;
        }
        if (product.isEmpty()) {
            product = dailyDrink();
        }
        ready = true;
        lastDayIndex = StardewTimeManager.get().getAbsoluteDay();
        setChanged();
        syncToClient();
    }

    @Override
    public String getUtilityTooltipKey() {
        return isSodaMachine() ? "daily_statue" : "coffee_maker";
    }

    @Override
    public boolean isReadyForDisplay() {
        return isReady();
    }

    @Override
    public boolean isWorkingForDisplay() {
        return false;
    }

    @Override
    public boolean shouldShowInputInDisplay() {
        return false;
    }

    @Override
    public ItemStack getDisplayOutput() {
        return product;
    }

    @Override
    public String getIdleTooltipKey() {
        return "stardewcraft.tooltip." + getUtilityTooltipKey() + ".waiting";
    }

    @Override
    public ItemStack getAutomationInput() {
        return ItemStack.EMPTY;
    }

    @Override
    public ItemStack getAutomationOutput() {
        return ready ? product : ItemStack.EMPTY;
    }

    @Override
    public ItemStack insertAutomation(ItemStack stack, boolean simulate) {
        return stack;
    }

    @Override
    public ItemStack extractAutomation(int amount, boolean simulate) {
        if (!ready || product.isEmpty()) {
            return ItemStack.EMPTY;
        }
        ItemStack out = AutomationStackHelper.extractUpTo(product, amount);
        if (simulate) {
            return out;
        }
        if (out.getCount() >= product.getCount()) {
            return harvestOne();
        }
        product.shrink(out.getCount());
        setChanged();
        syncToClient();
        return out;
    }

    private void syncToClient() {
        Level currentLevel = level;
        if (currentLevel == null || currentLevel.isClientSide) {
            return;
        }
        currentLevel.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
    }

    @Nullable
    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    @Override
    public CompoundTag getUpdateTag() { net.minecraft.core.HolderLookup.Provider registries = com.stardew.craft.port.PortRegistries.lookup();
        CompoundTag tag = super.getUpdateTag();
        saveAdditional(tag);
        return tag;
    }

    @Override
    protected void saveAdditional(CompoundTag tag) { net.minecraft.core.HolderLookup.Provider registries = com.stardew.craft.port.PortRegistries.lookup();
        super.saveAdditional(tag);
        if (!product.isEmpty()) {
            tag.put(TAG_PRODUCT, PortItemStacks.save(product, registries));
        }
        tag.putBoolean(TAG_READY, ready);
        tag.putLong(TAG_LAST_DAY, lastDayIndex);
    }

    @Override
    public void load(CompoundTag tag) { net.minecraft.core.HolderLookup.Provider registries = com.stardew.craft.port.PortRegistries.lookup();
        super.load(tag);
        product = tag.contains(TAG_PRODUCT) ? PortItemStacks.parse(registries, tag.getCompound(TAG_PRODUCT)).orElse(ItemStack.EMPTY) : ItemStack.EMPTY;
        ready = tag.getBoolean(TAG_READY);
        lastDayIndex = tag.contains(TAG_LAST_DAY) ? tag.getLong(TAG_LAST_DAY) : -1;
    }
}
