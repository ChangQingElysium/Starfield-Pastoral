package com.stardew.craft.communitycenter.menu;

import com.stardew.craft.communitycenter.block.CommunityBulletinBoardBlock;
import com.stardew.craft.communitycenter.block.JunimoNoteBlock;
import com.stardew.craft.communitycenter.state.CommunityCenterProgress;
import com.stardew.craft.communitycenter.data.BundleDefinition;
import com.stardew.craft.communitycenter.state.CommunityCenterSavedData;
import com.stardew.craft.communitycenter.state.CommunityCenterOwnership;
import com.stardew.craft.api.v1.internal.communitycenter.StardewCommunityCenterVariantRegistry;
import net.minecraft.server.level.ServerPlayer;
import com.stardew.craft.menu.ModMenuTypes;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.DataSlot;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.NotNull;

import java.util.List;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * SDV parity: ItemGrabMenu for bundle rewards.
 * Shows reward items for completed bundles in an area; player takes items manually.
 * On slot pick-up, marks reward as claimed on the server.
 */
public class BundleRewardMenu extends AbstractContainerMenu {

    public static final int MAX_REWARD_SLOTS = 9;

    private final SimpleContainer rewardContainer;
    private final int rewardSlots;
    private net.minecraft.core.BlockPos anchor;
    private final ServerPlayer serverPlayer;
    private final UUID openedFarm;
    private long rewardRevision;
    private final int[] displayedCounts;
    private int areaId;
    /** Once displayed, a bundle keeps its slot until this menu closes. */
    private final Map<Integer, Integer> slotByBundle = new HashMap<>();

    /** Client-side constructor (from MenuType factory) */
    public BundleRewardMenu(int containerId, Inventory playerInventory) {
        this(containerId, playerInventory, 0);
    }

    /** Server-side constructor */
    @SuppressWarnings("null")
    public BundleRewardMenu(int containerId, Inventory playerInventory, int areaId) {
        super(areaId == -1 ? ModMenuTypes.MISSED_BUNDLE_REWARDS.get() : ModMenuTypes.BUNDLE_REWARD.get(), containerId);
        this.rewardSlots = areaId == -1 ? 54 : MAX_REWARD_SLOTS;
        this.areaId = areaId;
        this.rewardContainer = new SimpleContainer(rewardSlots);
        this.serverPlayer = playerInventory.player instanceof ServerPlayer sp ? sp : null;
        this.openedFarm = serverPlayer == null ? null : CommunityCenterOwnership.progressKey(serverPlayer.getUUID());
        this.displayedCounts = new int[rewardSlots];

        // DataSlot for areaId sync
        this.addDataSlot(new DataSlot() {
            @Override public int get() { return BundleRewardMenu.this.areaId; }
            @Override public void set(int value) { BundleRewardMenu.this.areaId = value; }
        });

        // Populate reward items (server-side only; client sees via slot sync)
        if (serverPlayer != null) {
            populateRewards(serverPlayer);
        }

        // Take-only reward slots, using the vanilla chest layout
        for (int i = 0; i < rewardSlots; i++) {
            this.addSlot(new RewardSlot(rewardContainer, i, 8 + (i % 9) * 18, 18 + (i / 9) * 18));
        }

        // Player inventory (3×9) — vanilla 1-row chest: y = 1*18 + 31 = 49
        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 9; col++) {
                this.addSlot(new Slot(playerInventory, col + row * 9 + 9, 8 + col * 18, 49 + (getRows() - 1) * 18 + row * 18));
            }
        }

        // Hotbar — vanilla 1-row chest: y = 1*18 + 89 = 107
        for (int col = 0; col < 9; col++) {
            this.addSlot(new Slot(playerInventory, col, 8 + col * 18, 107 + (getRows() - 1) * 18));
        }
    }

    private void populateRewards(ServerPlayer player) {
        UUID playerUUID = player.getUUID();
        CommunityCenterSavedData data = CommunityCenterSavedData.get(player.serverLevel());
        List<BundleDefinition> bundles =
                areaId == -1
                ? com.stardew.craft.communitycenter.reward.MissedRewardsService.available(player)
                : StardewCommunityCenterVariantRegistry.area(playerUUID, areaId);
        rewardContainer.clearContent();
        java.util.Arrays.fill(displayedCounts, 0);
        for (BundleDefinition def : bundles) {
            int bundle = def.bundleId();
            if (!data.isRewardAvailable(playerUUID, bundle)) continue;
            Integer slot = slotByBundle.get(bundle);
            if (slot == null && slotByBundle.size() >= rewardSlots) continue;
            ItemStack reward = com.stardew.craft.communitycenter.reward.MissedRewardsService.rewardStack(player, def);
            if (reward.isEmpty()) continue;
            if (slot == null) {
                slot = slotByBundle.size();
                slotByBundle.put(bundle, slot);
            }
            rewardContainer.setItem(slot, reward);
            displayedCounts[slot] = reward.getCount();
        }
        rewardRevision = data.rewardRevision(playerUUID);
    }

    public int getAreaId() {
        return areaId;
    }

    @SuppressWarnings("null")
    @Override
    public @NotNull ItemStack quickMoveStack(@NotNull Player player, int index) {
        if (index < 0 || index >= rewardSlots || !refreshFarmRewards(player)) return ItemStack.EMPTY;
        Slot slot = slots.get(index);
        ItemStack stack = slot.getItem();
        if (stack.isEmpty()) return ItemStack.EMPTY;
        ItemStack original = stack.copy();
        if (!moveItemStackTo(stack, rewardSlots, slots.size(), true)) return ItemStack.EMPTY;
        if (stack.isEmpty()) {
            slot.set(ItemStack.EMPTY);
        } else {
            slot.setChanged();
        }
        persistChanges();
        return original;
    }

    // Keep bundle IDs in their original slots while this menu is open. A delayed
    // click on an emptied slot must never claim a different bundle.
    private boolean refreshFarmRewards(Player player) {
        if (serverPlayer == null) return true;
        if (!stillValid(player)) return false;
        UUID farmer = serverPlayer.getUUID();
        var data = CommunityCenterSavedData.get(serverPlayer.serverLevel());
        if (rewardRevision != data.rewardRevision(farmer)) populateRewards(serverPlayer);
        return true;
    }

    private void persistChanges() {
        if (serverPlayer == null) return;
        var data = CommunityCenterSavedData.get(serverPlayer.serverLevel());
        UUID farmer = serverPlayer.getUUID();
        boolean claimed = false;
        for (var entry : slotByBundle.entrySet()) {
            int slot = entry.getValue();
            ItemStack remaining = rewardContainer.getItem(slot);
            if (remaining.getCount() != displayedCounts[slot]) {
                claimed |= remaining.isEmpty();
                displayedCounts[slot] = remaining.getCount();
                data.storeRewardRemainder(farmer, entry.getKey(), remaining, serverPlayer.level().registryAccess());
            }
        }
        rewardRevision = data.rewardRevision(farmer);
        if (claimed) com.stardew.craft.communitycenter.network.BundleSyncPayload.sendFarmSync(serverPlayer);
    }

    @Override
    public void clicked(int slot, int button, @NotNull ClickType type, @NotNull Player player) {
        if (!refreshFarmRewards(player)) return;
        super.clicked(slot, button, type, player);
        persistChanges();
    }

    @Override
    public void broadcastChanges() {
        if (serverPlayer != null) refreshFarmRewards(serverPlayer);
        super.broadcastChanges();
    }

    public static final int EXIT_REWARDS = 1;

    // JunimoNoteMenu.openRewardsMenu installs either reOpenThisMenu or restoreAreaOnExit.
    // Only a normal player exit returns to a scroll. Disconnects and forced closes never reopen it.
    @Override
    public boolean clickMenuButton(@NotNull Player player, int button) {
        if (button != EXIT_REWARDS || !(player instanceof ServerPlayer sp) || sp.containerMenu != this) return false;
        if (areaId >= 0 && areaId < 6 && stillValid(sp) && sp.isAlive()) {
            UUID owner = CommunityBulletinBoardBlock.owner(sp.serverLevel(), sp.blockPosition());
            if (CommunityCenterOwnership.shares(sp.getUUID(), owner)
                    && CommunityCenterProgress.shouldNoteAppearInArea(areaId, sp.getUUID())) {
                JunimoNoteBlock.openBundle(sp.serverLevel(), sp, areaId);
            }
        }
        if (sp.containerMenu == this) sp.closeContainer();
        return true;
    }

    public int getRows() { return rewardSlots / 9; }
    public int getRewardSlotCount() { return rewardSlots; }
    public BundleRewardMenu atAnchor(net.minecraft.core.BlockPos pos) { anchor = pos.immutable(); return this; }
    public boolean usesAnchor(net.minecraft.core.BlockPos pos) { return pos.equals(anchor); }

    @SuppressWarnings("null")
    @Override
    public boolean stillValid(@NotNull Player player) {
        if (serverPlayer != null && !openedFarm.equals(CommunityCenterOwnership.progressKey(player.getUUID()))) return false;
        return anchor == null || (player.distanceToSqr(net.minecraft.world.phys.Vec3.atCenterOf(anchor)) <= 64
                && player.level().getBlockState(anchor).is(com.stardew.craft.block.ModBlocks.COMMUNITY_REWARDS_CHEST.get())
                && player.level() instanceof net.minecraft.server.level.ServerLevel sl
                && com.stardew.craft.communitycenter.state.CommunityCenterOwnership.shares(player.getUUID(), com.stardew.craft.communitycenter.block.CommunityBulletinBoardBlock.owner(sl, anchor)));
    }

    @SuppressWarnings("null")
    @Override
    public void removed(@NotNull Player player) {
        super.removed(player);
        if (serverPlayer != null) {
            com.stardew.craft.communitycenter.network.BundleSyncPayload.sendFullSync(serverPlayer);
            if (anchor != null) {
                com.stardew.craft.communitycenter.reward.MissedRewardsService.ensureForPlayer(serverPlayer);
            }
        }
        // Unclaimed rewards stay in savedData — don't drop anything
        // (SDV: rewards persist until claimed)
    }

    /** Reward slot — take-only, marks bundle reward as claimed on pickup */
    @SuppressWarnings("null")
    private static class RewardSlot extends Slot {
        public RewardSlot(SimpleContainer container, int index, int x, int y) {
            super(container, index, x, y);
        }

        @Override
        public boolean mayPlace(@NotNull ItemStack stack) {
            return false; // Can't put items in
        }
    }
}
