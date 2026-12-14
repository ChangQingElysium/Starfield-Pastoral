// Upstream-SHA256: 49c0a23407b3435eef787010042035e84c067d5af2edce99aca97c3b372a5c94
package com.stardew.craft.blockentity;


import com.stardew.craft.production.MachineProductionData;
import com.stardew.craft.gingerisland.IslandClimate;
import com.stardew.craft.item.ModItems;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.Item;
import com.stardew.craft.api.v1.internal.tree.StardewTreeRuntimeRegistry;
import com.stardew.craft.api.v1.tree.StardewTreeRuntimeAdapter;
import com.stardew.craft.api.v1.tree.StardewTreeState;
import com.stardew.craft.time.StardewTimeManager;
import com.stardew.craft.block.utility.TapperBlock;
import com.stardew.craft.tree.WildTrees;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

import javax.annotation.Nullable;

public class TapperBlockEntity extends TimedProductionBlockEntity
        implements com.stardew.craft.platform.fabric.item.transfer.TransactionalMachineAccess {
    private final net.fabricmc.fabric.api.transfer.v1.storage.Storage<net.fabricmc.fabric.api.transfer.v1.item.ItemVariant>
            transactionalOutput = com.stardew.craft.platform.fabric.item.transfer.OutputOnlyItemStorage.of(
                    this::getAutomationOutput, TapperTransactionState::new,
                    snapshot -> snapshot instanceof TapperTransactionState state && state.matches(),
                    amount -> extractAutomation(amount, false));

    @Override public net.fabricmc.fabric.api.transfer.v1.storage.Storage<net.fabricmc.fabric.api.transfer.v1.item.ItemVariant>
    stardewcraft$automationStorage() { return transactionalOutput; }

    private final class TapperTransactionState {
        private final Object machine = captureTransactionalAutomationState();
        private final String previousTreeId = treeId;
        private final WildTrees.Def support = currentValidSupportDef();
        private final StardewTreeState addon = currentValidAddonSupport();
        private boolean matches() {
            return matchesTransactionalAutomationState(machine)
                    && java.util.Objects.equals(previousTreeId, treeId)
                    && java.util.Objects.equals(support, currentValidSupportDef())
                    && java.util.Objects.equals(addon, currentValidAddonSupport());
        }
    }


	private String treeId;
	private long lastSeasonalDay = Long.MIN_VALUE;

	public record RemainingTime(int days, int hours, int minutes) {}

	public TapperBlockEntity(BlockPos pos, BlockState state) {
		super(ModBlockEntities.TAPPER.get(), pos, state);
	}

	public static void serverTick(Level level, BlockPos pos, BlockState state, TapperBlockEntity be) {
		if (level.isClientSide) {
			return;
		}
		if (!be.isProductionSiteValid()) {
			if (be.ready) {
				be.ready = false;
				be.setChanged();
				be.syncToClient();
			}
			return;
		}
		if ((WildTrees.MUSHROOM.id().equals(be.treeId) || WildTrees.GREEN_12.id().equals(be.treeId)) && be.lastSeasonalDay != getCurrentDayIndex()) {
            be.lastSeasonalDay = getCurrentDayIndex();
            if (be.supportSeason() == 3 && !be.product.isEmpty()) {
                be.product = ItemStack.EMPTY;
                be.readyAtAbsMinute = -1;
                be.ready = false;
                be.setChanged();
                be.syncToClient();
            } else if (be.product.isEmpty()) {
                be.startCycleIfEmpty();
            }
        }
        boolean newReady = be.refreshReady();
		if (newReady != be.ready) {
			be.ready = newReady;
			be.setChanged();
			be.syncToClient();
		}
	}

	public boolean hasProduct() {
		return !product.isEmpty();
	}

	public ItemStack getProduct() {
		return product;
	}

	public boolean isReady() {
		return ready;
	}

	public boolean canApplyFairyDust() {
		boolean base = !product.isEmpty() && !ready && readyAtAbsMinute >= 0;
		return base && (level == null || level.isClientSide || isProductionSiteValid());
	}

	public boolean isProductionSiteValid() {
		return currentValidSupportDef() != null || currentValidAddonSupport() != null;
	}

	@SuppressWarnings("null")
	public void ensureCycleStarted(BlockState state) {
		Level currentLevel = level;
		if (currentLevel == null || currentLevel.isClientSide) {
			return;
		}
		if (product != null && !product.isEmpty()) {
			return;
		}
		if (!(state.getBlock() instanceof TapperBlock)) {
			return;
		}
		WildTrees.Def def = TapperBlock.findValidProductionDef(currentLevel, worldPosition, state);
		if (def != null) {
			startCycleIfEmpty(def.id());
			return;
		}
		StardewTreeState addonTree =
				TapperBlock.findValidAddonProductionState(currentLevel, worldPosition, state);
		if (addonTree != null) {
			startAddonCycleIfEmpty(addonTree);
		}
	}

	public boolean applyFairyDust() {
		if (!canApplyFairyDust()) {
			return false;
		}
		Level currentLevel = level;
		if (currentLevel == null || currentLevel.isClientSide) {
			return false;
		}
		if (!isProductionSiteValid()) {
			return false;
		}
		readyAtAbsMinute = getCurrentAbsMinute();
		ready = true;
		setChanged();
		syncToClient();
		return true;
	}

	public RemainingTime getRemainingTime() {
		long remaining = getRemainingAbsMinutes();
		int days = (int) (remaining / EFFECTIVE_MINUTES_PER_DAY);
		int minutesRemainder = (int) (remaining % EFFECTIVE_MINUTES_PER_DAY);
		int hours = minutesRemainder / StardewTimeManager.MINUTES_PER_HOUR;
		int minutes = minutesRemainder % StardewTimeManager.MINUTES_PER_HOUR;
		return new RemainingTime(days, hours, minutes);
	}

	@SuppressWarnings("null")
	public void startCycleIfEmpty(String treeId) {
        startCycleIfEmpty(treeId, ItemStack.EMPTY);
    }

    private void startCycleIfEmpty(String treeId, ItemStack previous) {
		if (!product.isEmpty()) {
			return;
		}
		if (level == null || level.isClientSide) {
			return;
		}
		if (treeId == null || treeId.isBlank()) {
			return;
		}
		WildTrees.Def supportDef = currentValidSupportDef();
		if (supportDef == null) {
			return;
		}

		this.treeId = supportDef.id();
        if (supportDef == WildTrees.GREEN_12 && supportSeason() == 3) {
            setChanged();
            return;
        }
        var cycle = supportDef == WildTrees.MUSHROOM ? mushroomCycle(previous)
                : MachineProductionData.cycle("tapper", supportDef.id());
		if (cycle == null) {
            setChanged();
			return;
		}
		product = cycle.createOutput(level.random);
		readyAtAbsMinute = deadline(cycle);
		ready = false;
		setChanged();
		syncToClient();
	}

	private int supportSeason() {
        return IslandClimate.seasonAt(level, currentSupportPosition(), StardewTimeManager.get().getCurrentSeason());
    }

    /** WildTrees[7].TapItems uses the first matching row, including on days 10 and 20. */
    private MachineProductionData.Cycle mushroomCycle(ItemStack previous) {
        int season = supportSeason();
        if (season == 3) return null;
        boolean fall = season == 2;
        int day = StardewTimeManager.get().getCurrentDay();
        var common = ModItems.COMMON_MUSHROOM.get();
        var red = ModItems.RED_MUSHROOM.get();
        var purple = ModItems.PURPLE_MUSHROOM.get();
        Item output;
        int mornings = fall ? 1 : 2;
        if (previous.isEmpty()) {
            output = fall ? red : common;
        } else if (previous.is(purple)) {
            output = red;
            mornings = 1;
        } else if (day == 10 || day == 20) {
            output = purple;
        } else {
            output = fall ? previous.getItem() : common;
        }
        return new MachineProductionData.Cycle(BuiltInRegistries.ITEM.getKey(output), 1, 1, mornings, true);
    }

    public void startCycleIfEmpty() {
		WildTrees.Def supportDef = currentValidSupportDef();
		if (supportDef != null) {
			startCycleIfEmpty(supportDef.id());
			return;
		}
		StardewTreeState addonTree = currentValidAddonSupport();
		if (addonTree != null) {
			startAddonCycleIfEmpty(addonTree);
		}
	}

	public void startAddonCycleIfEmpty(StardewTreeState expectedTree) {
		if (!product.isEmpty() || level == null || level.isClientSide()) {
			return;
		}
		if (!(level instanceof net.minecraft.server.level.ServerLevel serverLevel)) {
			return;
		}
		BlockPos supportPosition = currentSupportPosition();
		if (supportPosition == null) {
			return;
		}
		StardewTreeRuntimeAdapter.TapperCycle cycle =
				StardewTreeRuntimeRegistry.resolveAddonTapperCycle(
						serverLevel, expectedTree, supportPosition);
		var configured = MachineProductionData.cycle("tapper", expectedTree.typeId().toString());
		if (cycle == null && configured == null) {
			return;
		}
		treeId = expectedTree.typeId().toString();
		product = configured != null ? configured.createOutput(level.random) : cycle.output();
		readyAtAbsMinute = configured != null ? deadline(configured) :
				getCurrentAbsMinute() + MachineProductionData.minutes("tapper", Math.toIntExact(
                        (getCurrentDayIndex() - 1 + adjustedDays(cycle.daysUntilReady())) * EFFECTIVE_MINUTES_PER_DAY - getCurrentAbsMinute()));
		ready = false;
		setChanged();
		syncToClient();
	}

	private int adjustedDays(int days) {
		int multiplier = getBlockState().getBlock() instanceof TapperBlock block ? block.productionMultiplier() : 1;
		return Math.max(1, Math.floorDiv(days, multiplier));
	}

	private long deadline(MachineProductionData.Cycle cycle) {
		int multiplier = getBlockState().getBlock() instanceof TapperBlock block ? block.productionMultiplier() : 1;
		if (multiplier == 1) return cycle.deadline(getCurrentAbsMinute(), "tapper");
		// Tree.TryGetTapperOutput rounds the day count before CalculateMinutesUntilMorning.
		int duration = cycle.mornings() ? adjustedDays(cycle.duration())
				: Math.max(1, (int) Math.ceil((double) cycle.duration() / multiplier));
		return new MachineProductionData.Cycle(cycle.output(), cycle.minCount(), cycle.maxCount(), duration, cycle.mornings())
				.deadline(getCurrentAbsMinute(), "tapper");
	}

    @Override
    protected void syncToClient() {
        if (!(level instanceof net.minecraft.server.level.ServerLevel server)) return;
        // The block state stays identical when the bubble changes. Send the main cell's
        // snapshot to all watchers, even when no chunk mesh update is pending.
        var viewers = net.fabricmc.fabric.api.networking.v1.PlayerLookup.tracking(server, worldPosition);
        if (viewers.isEmpty()) return;
        var update = ClientboundBlockEntityDataPacket.create(this);
        for (var viewer : viewers) viewer.connection.send(update);
    }

	public ItemStack harvestOne() {
		if (!isReady() || !isProductionSiteValid()) {
			return ItemStack.EMPTY;
		}
		ItemStack out = product.copy();
		product = ItemStack.EMPTY;
		readyAtAbsMinute = -1;
		ready = false;
		setChanged();
		// Mushroom production selects the next row using the harvested item.
        if (WildTrees.MUSHROOM.id().equals(treeId)) startCycleIfEmpty(treeId, out);
        else startCycleIfEmpty();
        // A successful restart already sent the final snapshot. Dormant trees need an empty one.
        if (product.isEmpty()) syncToClient();
		return out;
	}

	@Override
	public ItemStack getAutomationInput() {
		return ItemStack.EMPTY;
	}

	@Override
	public ItemStack getAutomationOutput() {
		return ready && isProductionSiteValid() ? product : ItemStack.EMPTY;
	}

	@Override
	public ItemStack insertAutomation(ItemStack stack, boolean simulate) {
		return stack;
	}

	@Override
	public ItemStack extractAutomation(int amount, boolean simulate) {
		if (!ready || product.isEmpty() || !isProductionSiteValid()) {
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

	private WildTrees.Def currentValidSupportDef() {
		Level currentLevel = level;
		if (currentLevel == null || currentLevel.isClientSide) {
			return null;
		}
		BlockState state = getBlockState();
		if (!(state.getBlock() instanceof TapperBlock)) {
			return null;
		}
		return TapperBlock.findValidProductionDef(currentLevel, worldPosition, state);
	}

	private StardewTreeState currentValidAddonSupport() {
		Level currentLevel = level;
		if (currentLevel == null || currentLevel.isClientSide) {
			return null;
		}
		BlockState state = getBlockState();
		if (!(state.getBlock() instanceof TapperBlock)) {
			return null;
		}
		return TapperBlock.findValidAddonProductionState(
				currentLevel, worldPosition, state);
	}

	@Nullable
	private BlockPos currentSupportPosition() {
		BlockState state = getBlockState();
		if (!(state.getBlock() instanceof TapperBlock)
				|| !state.hasProperty(TapperBlock.FACING)) {
			return null;
		}
		return worldPosition.relative(state.getValue(TapperBlock.FACING));
	}


	@SuppressWarnings("null")
	@Override
	protected void saveAdditional(@SuppressWarnings("null") CompoundTag tag, @SuppressWarnings("null") net.minecraft.core.HolderLookup.Provider registries) {
		super.saveAdditional(tag, registries);
		if (!product.isEmpty()) {
			tag.put("product", product.save(registries));
		}
		if (treeId != null && !treeId.isBlank()) {
			tag.putString("treeId", treeId);
		}
		tag.putLong("readyAtAbsMinute", readyAtAbsMinute);
		tag.putBoolean("ready", ready);
	}

	@SuppressWarnings("null")
	@Override
	protected void loadAdditional(@SuppressWarnings("null") CompoundTag tag, @SuppressWarnings("null") net.minecraft.core.HolderLookup.Provider registries) {
		super.loadAdditional(tag, registries);
		product = tag.contains("product") ? ItemStack.parse(registries, tag.getCompound("product")).orElse(ItemStack.EMPTY) : ItemStack.EMPTY;
		treeId = tag.contains("treeId") ? tag.getString("treeId") : null;
		readyAtAbsMinute = tag.getLong("readyAtAbsMinute");
		ready = tag.getBoolean("ready");
	}

	@Override
	public CompoundTag getUpdateTag(@SuppressWarnings("null") net.minecraft.core.HolderLookup.Provider registries) {
		CompoundTag tag = new CompoundTag();
		saveAdditional(tag, registries);
		return tag;
	}

	@Override
	public @Nullable Packet<ClientGamePacketListener> getUpdatePacket() {
		return ClientboundBlockEntityDataPacket.create(this);
	}
}
