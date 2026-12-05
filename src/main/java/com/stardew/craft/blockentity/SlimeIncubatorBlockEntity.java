package com.stardew.craft.blockentity;

import com.stardew.craft.port.PortItemStacks;
import com.stardew.craft.block.utility.AbstractTwoBlockUtilityBlock;
import com.stardew.craft.farm.SlimeIncubation;
import com.stardew.craft.gingerisland.IslandContext;
import com.stardew.craft.player.PlayerDataManager;
import com.stardew.craft.player.ProfessionType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;

import java.util.UUID;

public final class SlimeIncubatorBlockEntity extends TimedProductionBlockEntity implements UtilityMachineInfo {
    private UUID hatchId;
    private long morning;

    public SlimeIncubatorBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.SLIME_INCUBATOR.get(), pos, state);
    }

    public UUID hatchId() { return hatchId; }
    public long morning() { return morning; }

    @Override protected boolean readyCheckRequiresProduct() { return false; }
    @Override protected boolean computeReady() { return false; } // No harvestable output, even at capacity.
    @Override public String getUtilityTooltipKey() { return "slime_machine"; }
    @Override public boolean isReadyForDisplay() { return false; }
    @Override public boolean isWorkingForDisplay() { return hatchId != null; }
    @Override public ItemStack getDisplayInput() { return input; }
    @Override public boolean hasRemainingTimeForDisplay() { return isWorkingForDisplay(); }
    @Override public RemainingTime getRemainingTimeForDisplay() {
        return RemainingTime.fromMinutes(Math.max(0, morning - getCurrentAbsMinute()));
    }

    // Object.performToolAction only ejects a harvestable product. In-process inputs are spent.
    @Override public ItemStack getRemovalDrop() { return ItemStack.EMPTY; }
    @Override public ItemStack getAutomationInput() { return input; }
    @Override public ItemStack getAutomationOutput() { return ItemStack.EMPTY; }
    @Override public ItemStack extractAutomation(int amount, boolean simulate) { return ItemStack.EMPTY; }

    @Override public ItemStack insertAutomation(ItemStack stack, boolean simulate) {
        var remainder = stack.copy();
        if (insert(remainder, null, simulate) && simulate) remainder.shrink(1);
        return remainder;
    }

    public boolean insert(ItemStack stack, Player player, boolean simulate) {
        if (!(level instanceof ServerLevel server) || !input.isEmpty() || SlimeIncubation.egg(stack) == null) return false;
        if (player instanceof ServerPlayer actor && !IslandContext.canModifyAt(actor, worldPosition)) return false;
        if (simulate) return true;
        // Match livestock incubators for automated insertion. Manual input uses the operator.
        var host = player == null ? SlimeIncubation.hostFarm(server, worldPosition) : null;
        UUID operator = player != null ? player.getUUID() : host == null ? null : host.getOwnerUUID();
        boolean faster = operator != null && PlayerDataManager.getPlayerData(operator).hasProfession(ProfessionType.COOPMASTER);
        input = stack.copyWithCount(1);
        if (player == null || !player.isCreative()) stack.shrink(1);
        hatchId = UUID.randomUUID();
        readyAtAbsMinute = getCurrentAbsMinute() + (faster ? 2000 : 4000);
        morning = com.stardew.craft.port.PortJava.ceilDiv(readyAtAbsMinute, EFFECTIVE_MINUTES_PER_DAY) * EFFECTIVE_MINUTES_PER_DAY;
        schedule(server);
        return true;
    }

    public void retry(ServerLevel server, long nextMorning) {
        readyAtAbsMinute = nextMorning;
        morning = nextMorning;
        schedule(server);
    }

    private void schedule(ServerLevel server) {
        SlimeIncubation.get(server).schedule(worldPosition, morning);
        AbstractTwoBlockUtilityBlock.updateWorkingState(server, worldPosition, getBlockState(), true);
        setChanged();
        syncToClient();
    }

    public void hatched(ServerLevel server) {
        hatchId = null;
        morning = 0;
        clearProduction();
        AbstractTwoBlockUtilityBlock.updateWorkingState(server, worldPosition, getBlockState(), false);
        SlimeIncubation.get(server).remove(worldPosition);
    }

    @Override public void onLoad() {
        super.onLoad();
        if (level instanceof ServerLevel server && hatchId != null)
            SlimeIncubation.get(server).schedule(worldPosition, morning);
    }

    @Override public void advanceDays(int days) {
        if (days <= 0 || hatchId == null || !(level instanceof ServerLevel server)) return;
        super.advanceDays(days);
        morning = Math.max(0, morning - (long) days * EFFECTIVE_MINUTES_PER_DAY);
        schedule(server);
    }

    @Override public ClientboundBlockEntityDataPacket getUpdatePacket() { return ClientboundBlockEntityDataPacket.create(this); }
    @Override public CompoundTag getUpdateTag() { net.minecraft.core.HolderLookup.Provider registries = com.stardew.craft.port.PortRegistries.lookup(); return saveWithoutMetadata(); }

    @Override protected void saveAdditional(CompoundTag tag) { net.minecraft.core.HolderLookup.Provider registries = com.stardew.craft.port.PortRegistries.lookup();
        super.saveAdditional(tag);
        if (hatchId == null) return;
        tag.putUUID("Hatch", hatchId);
        tag.put("Egg", input.save(new CompoundTag()));
        tag.putLong("ReadyAt", readyAtAbsMinute);
        tag.putLong("Morning", morning);
    }

    @Override public void load(CompoundTag tag) { net.minecraft.core.HolderLookup.Provider registries = com.stardew.craft.port.PortRegistries.lookup();
        super.load(tag);
        input = tag.contains("Egg") ? PortItemStacks.parseOptional(registries, tag.getCompound("Egg")) : ItemStack.EMPTY;
        hatchId = tag.hasUUID("Hatch") ? tag.getUUID("Hatch") : null;
        readyAtAbsMinute = hatchId == null ? -1 : tag.getLong("ReadyAt");
        morning = tag.getLong("Morning");
    }
}
