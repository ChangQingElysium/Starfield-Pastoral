package com.stardew.craft.communitycenter.menu;

import com.stardew.craft.communitycenter.data.BundleDefinition;
import com.stardew.craft.api.v1.internal.communitycenter.StardewCommunityCenterVariantRegistry;
import com.stardew.craft.communitycenter.data.BundleIngredient;
import com.stardew.craft.communitycenter.data.BundleItemResolver;
import com.stardew.craft.item.ModItems;
import com.stardew.craft.item.artisan.FlavoredArtisanDrinkItem;
import com.stardew.craft.item.artisan.PreserveType;
import com.stardew.craft.communitycenter.junimo.JunimoSpawner;
import com.stardew.craft.communitycenter.network.BundleSyncPayload;
import com.stardew.craft.communitycenter.state.CCStoryFlags;
import com.stardew.craft.communitycenter.state.CommunityCenterOwnership;
import com.stardew.craft.communitycenter.state.CommunityCenterSavedData;
import com.stardew.craft.item.quality.QualityHelper;
import com.stardew.craft.menu.ModMenuTypes;
import com.stardew.craft.player.PlayerStardewDataAPI;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.DataSlot;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.List;

/**
 * Server-side container for the Community Center bundle interface.
 * Mirrors SDV JunimoNoteMenu's inventory + slot logic.
 *
 * Opened via /cc open [areaId] command (or JunimoNoteBlock interaction later).
 * The areaId is encoded as containerId data — for now this menu only hosts
 * the player inventory; all bundle rendering logic lives client-side in BundleScreen.
 */
@SuppressWarnings("null")
public class BundleMenu extends AbstractContainerMenu {

    /** Which area this menu was opened for (0-6). */
    private int areaId;
    private final java.util.UUID openedFarm;

    /**
     * Read-only mode — opened from inventory tab's junimo note icon (SDV: JunimoNoteMenu(fromGameMenu=true)).
     * In read-only mode: cannot deposit, purchase, partial-donate, or receive rewards.
     * Kept in sync with client via DataSlot.
     */
    private boolean readOnly = false;

    // ── Partial Donation State (SDV parity: JunimoNoteMenu.partialDonationItem) ──
    // Tracks items deposited partially when player doesn't have enough for the full count.
    // Items are held temporarily until the full required count is reached, then the deposit completes.
    // On menu close, partial items are returned to the player.
    @Nullable private ItemStack partialDonationItem = null;
    private final List<ItemStack> partialDonationComponents = new ArrayList<>();
    private int partialBundleId = -1;
    private int partialIngredientIndex = -1;

    // ── Client-side constructor (from network) ──
    public BundleMenu(int containerId, Inventory playerInventory) {
        this(containerId, playerInventory, 1, false); // default, will be synced via DataSlot
    }

    // ── Server-side constructor ──
    public BundleMenu(int containerId, Inventory playerInventory, int areaId) {
        this(containerId, playerInventory, areaId, false);
    }

    // ── Server-side constructor (supports read-only viewer from GameMenu) ──
    public static final int RETURN_TO_MENU = 1;
    private final boolean fromSkills;

    @Override
    public boolean clickMenuButton(Player player, int button) {
        if (!readOnly || button != RETURN_TO_MENU || !(player instanceof ServerPlayer sp)) return false;
        com.stardew.craft.network.payload.OpenStardewGameMenuPayload.open(sp);
        if (fromSkills && sp.containerMenu instanceof com.stardew.craft.menu.StardewGameMenu game)
            game.returnToSkills();
        return true;
    }

    public BundleMenu(int containerId, Inventory playerInventory, int areaId, boolean readOnly) {
        this(containerId, playerInventory, areaId, readOnly, false);
    }

    public BundleMenu(int containerId, Inventory playerInventory, int areaId, boolean readOnly, boolean fromSkills) {
        super(ModMenuTypes.BUNDLE.get(), containerId);
        this.areaId = areaId;
        this.readOnly = readOnly;
        this.fromSkills = fromSkills;
        this.openedFarm = playerInventory.player instanceof ServerPlayer sp ? CommunityCenterOwnership.progressKey(sp.getUUID()) : null;

        // Sync areaId to client via DataSlot (automatic S↔C each tick)
        this.addDataSlot(new DataSlot() {
            @Override public int get() { return BundleMenu.this.areaId; }
            @Override public void set(int value) { BundleMenu.this.areaId = value; }
        });
        // Sync readOnly as DataSlot (0/1)
        this.addDataSlot(new DataSlot() {
            @Override public int get() { return BundleMenu.this.readOnly ? 1 : 0; }
            @Override public void set(int value) { BundleMenu.this.readOnly = (value != 0); }
        });

        // SDV JunimoNoteMenu: InventoryMenu(x+128, y+140, capacity=36, rows=6, hGap=8, vGap=8)
        // → 6 columns × 6 rows, all 36 player slots shown sequentially.
        // Slot positions are placeholders; BundleScreen repositions dynamically.
        int xOffset = 32;
        int yOffset = 35;

        // Add all 36 inventory slots sequentially (0-35) → SDV's flat 6×6 grid
        for (int j = 0; j < 36; j++) {
            int col = j % 6;
            int row = j / 6;
            this.addSlot(new Slot(playerInventory, j,
                    xOffset + col * 18, yOffset + row * 18));
        }
    }

    public int getAreaId() {
        return areaId;
    }

    /**
     * Update the area being viewed (used by the read-only viewer's Next/Back buttons).
     * Server-authoritative: syncs to client via the areaId DataSlot on broadcastChanges().
     */
    public void setAreaId(int newArea) {
        this.areaId = newArea;
        this.broadcastChanges();
    }

    public boolean isReadOnly() {
        return readOnly;
    }

    @Override
    public boolean stillValid(@Nonnull Player player) {
        if (openedFarm != null && !openedFarm.equals(CommunityCenterOwnership.progressKey(player.getUUID()))) return false;
        return areaId != 6 || readOnly || !(player instanceof ServerPlayer sp)
                || com.stardew.craft.communitycenter.AbandonedJojaMart.atNote(sp);
    }

    /** A scrambled scroll remains open for reading, but cannot accept materials, money or claims. */
    public boolean canContribute(Player player) {
        return !readOnly && player instanceof ServerPlayer sp && stillValid(sp)
                && CCStoryFlags.canReadJunimoText(sp)
                && !CCStoryFlags.isJojaMember(sp) && !CCStoryFlags.farmHasFlag(sp, CCStoryFlags.JOJA_MEMBER);
    }

    @Override
    public @Nonnull ItemStack quickMoveStack(@Nonnull Player player, int index) {
        // Shift-click: move between top half (0-17) and bottom half (18-35) of the 6×6 grid
        ItemStack result = ItemStack.EMPTY;
        Slot slot = this.slots.get(index);

        if (slot.hasItem()) {
            ItemStack stackInSlot = slot.getItem();
            result = stackInSlot.copy();

            if (index < 18) {
                if (!this.moveItemStackTo(stackInSlot, 18, 36, false)) {
                    return ItemStack.EMPTY;
                }
            } else {
                if (!this.moveItemStackTo(stackInSlot, 0, 18, false)) {
                    return ItemStack.EMPTY;
                }
            }

            if (stackInSlot.isEmpty()) {
                slot.set(ItemStack.EMPTY);
            } else {
                slot.setChanged();
            }
        }
        return result;
    }

    // ── Server-side bundle deposit logic ──

    /**
     * Try to deposit an item into a bundle slot.
     * Called when the client sends a deposit request.
     *
     * @param player    the depositing player
     * @param bundleId  which bundle
     * @param slotIndex which ingredient slot
     * @param stack     the item to deposit
     * @return true if deposit succeeded
     */
    public boolean tryDeposit(Player player, int bundleId, int slotIndex, ItemStack stack) {
        if (player.level().isClientSide()) return false;
        if (!canContribute(player) || hasPartialDonation()) return false;

        BundleDefinition def = StardewCommunityCenterVariantRegistry.bundle(
                player.getUUID(), bundleId);
        if (def == null || def.areaId() != this.areaId) return false;

        CommunityCenterSavedData data = CommunityCenterSavedData.get();
        java.util.UUID uuid = player.getUUID();
        if (data.isBundleComplete(uuid, bundleId) || data.isSlotComplete(uuid, bundleId, slotIndex)) return false;

        List<BundleIngredient> ingredients = def.ingredients();
        if (slotIndex < 0 || slotIndex >= ingredients.size()) return false;

        BundleIngredient ingredient = ingredients.get(slotIndex);
        if (!isValidItem(stack, ingredient)) return false;

        // Consume items
        int toConsume = ingredient.stack();
        if (stack.getCount() < toConsume) return false;

        stack.shrink(toConsume);
        data.markSlotComplete(uuid, bundleId, slotIndex);

        // SDV parity: multiplayer chat message — "BundleDonate" with player name + item name
        if (player instanceof ServerPlayer sp) {
            ItemStack displayItem = BundleItemResolver.displayStack(ingredient);
            Component itemName = displayItem.isEmpty() ? Component.literal("???") : displayItem.getHoverName();
            broadcastBundleDonateMessage(sp, itemName);
        }

        // Check bundle completion
        checkBundleCompletion(player, bundleId, def, data);

        return true;
    }

    /**
     * Try to purchase a Vault bundle (money only).
     */
    public boolean tryPurchaseVault(Player player, int bundleId) {
        if (!canContribute(player)) return false;
        if (this.areaId != 4) return false;

        BundleDefinition def = StardewCommunityCenterVariantRegistry.bundle(
                player.getUUID(), bundleId);
        if (def == null || !def.isVaultBundle()) return false;

        CommunityCenterSavedData data = CommunityCenterSavedData.get();
        java.util.UUID uuid = player.getUUID();
        if (data.isBundleComplete(uuid, bundleId)) return false;

        BundleIngredient moneyIngredient = def.ingredients().get(0);
        if (!moneyIngredient.isMoneyIngredient()) return false;

        int cost = moneyIngredient.moneyRequired();

        if (!(player instanceof ServerPlayer sp)) return false;
        int currentMoney = PlayerStardewDataAPI.getMoney(sp);
        if (currentMoney < cost) return false;
        PlayerStardewDataAPI.removeMoney(sp, cost);

        data.markBundleAllSlotsComplete(uuid, bundleId);
        data.setRewardAvailable(uuid, bundleId, true);

        // SDV parity: multiplayer chat — "Bundle" (no item name for vault)
        broadcastBundleCompleteMessage(sp);

        if (player.level() instanceof net.minecraft.server.level.ServerLevel sl) {
            net.minecraft.core.BlockPos ccOrigin = com.stardew.craft.interior.PlayerInteriorAllocator.get(sl).getCCOrigin(uuid);
            com.stardew.craft.communitycenter.JunimoNotePlacer.afterDonation(sl, uuid, ccOrigin);
        }

        boolean allDone = true;
        for (BundleDefinition bd
                : StardewCommunityCenterVariantRegistry.area(uuid, 4)) {
            if (!data.isBundleComplete(uuid, bd.bundleId())) {
                allDone = false;
                break;
            }
        }
        if (allDone) {
            data.markAreaComplete(uuid, 4);
            onAreaComplete(player, 4, def.color());
        } else {
            spawnBundleCarrierJunimo(player, 4, def.color());
        }

        return true;
    }

    /** 区域完成后的处理，见 {@link com.stardew.craft.communitycenter.reward.AreaCompletionService#completeByBundles}。 */
    private void onAreaComplete(Player player, int areaId, int color) {
        if (player instanceof ServerPlayer sp) {
            com.stardew.craft.communitycenter.reward.AreaCompletionService.completeByBundles(sp, areaId, color);
        }
    }

    /**
     * Mirrors SDV Bundle.IsValidItemForThisIngredientDescription().
     * Checks item type + quality match. Does NOT check stack count
     * (SDV separates type match from stack count check).
     * Used for highlighting AND deposit validation.
     */
    public static boolean isValidItem(ItemStack stack, BundleIngredient ingredient) {
        if (!isItemTypeMatch(stack, ingredient)) return false;
        // Stack size check for deposit
        return stack.getCount() >= ingredient.stack();
    }

    /**
     * Checks if an item matches an ingredient by type + quality only.
     * Mirrors SDV HighlightObjects logic — no stack count check.
     * Used for inventory dimming.
     */
    public static boolean isItemTypeMatch(ItemStack stack, BundleIngredient ingredient) {
        if (stack.isEmpty()) return false;
        if (ingredient.isMoneyIngredient()) return false;

        // Quality check — SDV: item quality >= required quality
        int itemQuality = QualityHelper.getQuality(stack);
        if (itemQuality < ingredient.quality()) return false;

        // Bundle.IsValidItemForThisIngredientDescription explicitly accepts the
        // dinosaur egg (O)107 here even though its regular category is Artifact.
        if (ingredient.category() == -5) {
            return stack.is(ModItems.EGG_WHITE.get()) || stack.is(ModItems.EGG_BROWN.get())
                    || stack.is(ModItems.LARGE_EGG_WHITE.get()) || stack.is(ModItems.LARGE_EGG_BROWN.get())
                    || stack.is(ModItems.DUCK_EGG.get()) || stack.is(ModItems.VOID_EGG.get())
                    || stack.is(ModItems.OSTRICH_EGG.get()) || stack.is(ModItems.GOLDEN_EGG.get())
                    || stack.is(ModItems.DINOSAUR_EGG.get());
        }
        if (ingredient.category() == -6) {
            return stack.is(ModItems.MILK.get()) || stack.is(ModItems.LARGE_MILK.get())
                    || stack.is(ModItems.GOAT_MILK.get()) || stack.is(ModItems.LARGE_GOAT_MILK.get());
        }
        if (ingredient.category() < -1) return false;

        // Exact item match
        if (ingredient.itemId() == null) return false;

        ItemStack required = BundleItemResolver.resolveItemStack(ingredient.itemId());
        if (required.isEmpty()) return false;

        if (stack.getItem() instanceof FlavoredArtisanDrinkItem drink) {
            if (required.is(ModItems.WINE.get())) return drink.getFlavorType() == PreserveType.WINE;
            if (required.is(ModItems.JUICE.get())) return drink.getFlavorType() == PreserveType.JUICE;
        }
        return ItemStack.isSameItem(stack, required);
    }

    /**
     * 搬运者从提交者身边抱走收集包。
     */
    private void spawnBundleCarrierJunimo(Player player, int areaId, int bundleColorIndex) {
        if (!(player.level() instanceof ServerLevel serverLevel)) return;
        BlockPos ccOrigin = com.stardew.craft.interior.PlayerInteriorAllocator.get(serverLevel).getCCOrigin(player.getUUID());
        JunimoSpawner.spawnBundleCarrier(serverLevel, player.blockPosition(), areaId, bundleColorIndex, ccOrigin);
    }

    // ═══════════════════════════════════════════════════════════════════
    //  Partial Donation System (SDV parity: HandlePartialDonation)
    // ═══════════════════════════════════════════════════════════════════

    /**
     * Handle a partial deposit from the client.
     * SDV parity: HandlePartialDonation — takes partial items from cursor,
     * accumulates until full count is reached, then completes the deposit.
     */
    public boolean handlePartialDeposit(ServerPlayer player, int bundleId, int ingredientIndex, int amount, ItemStack carried) {
        if (!canContribute(player)) return false;
        BundleDefinition def = StardewCommunityCenterVariantRegistry.bundle(
                player.getUUID(), bundleId);
        if (def == null || def.areaId() != this.areaId || def.isVaultBundle()) return false;

        List<BundleIngredient> ingredients = def.ingredients();
        if (ingredientIndex < 0 || ingredientIndex >= ingredients.size()) return false;

        CommunityCenterSavedData data = CommunityCenterSavedData.get();
        java.util.UUID uuid = player.getUUID();
        if (data.isBundleComplete(uuid, bundleId) || data.isSlotComplete(uuid, bundleId, ingredientIndex)) return false;

        BundleIngredient ingredient = ingredients.get(ingredientIndex);
        if (!isItemTypeMatch(carried, ingredient)) return false;

        // SDV: can only have one partial donation at a time; must be same ingredient
        if (partialDonationItem != null && (partialBundleId != bundleId || partialIngredientIndex != ingredientIndex)) {
            return false;
        }

        // SDV: CanBePartiallyOrFullyDonated check — ensure total available >= required
        int totalAvailable = carried.getCount();
        if (partialDonationItem != null) {
            totalAvailable += partialDonationItem.getCount();
        }
        // Also count matching items in player inventory
        for (ItemStack invStack : player.getInventory().items) {
            if (!invStack.isEmpty() && isItemTypeMatch(invStack, ingredient)) {
                totalAvailable += invStack.getCount();
            }
        }
        if (totalAvailable < ingredient.stack()) return false;

        int actualAmount = Math.min(amount, carried.getCount());
        if (actualAmount <= 0) return false;

        if (partialDonationItem == null) {
            // Start new partial
            int toTake = Math.min(ingredient.stack(), actualAmount);
            partialDonationItem = carried.copyWithCount(toTake);
            carried.shrink(toTake);
            partialBundleId = bundleId;
            partialIngredientIndex = ingredientIndex;

            // Track component for return
            ItemStack component = partialDonationItem.copyWithCount(toTake);
            partialDonationComponents.add(component);
        } else {
            // Add to existing partial
            int remaining = ingredient.stack() - partialDonationItem.getCount();
            int toTake = Math.min(remaining, actualAmount);
            if (toTake <= 0) return false;
            partialDonationItem.grow(toTake);

            // Track component
            // Try to merge with existing components
            boolean merged = false;
            for (ItemStack existing : partialDonationComponents) {
                if (ItemStack.isSameItemSameComponents(existing, carried)) {
                    existing.grow(toTake);
                    merged = true;
                    break;
                }
            }
            if (!merged && toTake > 0) {
                partialDonationComponents.add(carried.copyWithCount(toTake));
            }
            carried.shrink(toTake);
        }

        // SDV: if partial reaches required count, complete the deposit
        if (partialDonationItem.getCount() >= ingredient.stack()) {
            // Complete the deposit
            data.markSlotComplete(uuid, bundleId, ingredientIndex);

            // SDV parity: multiplayer chat
            ItemStack displayItem = BundleItemResolver.displayStack(ingredient);
            Component itemName = displayItem.isEmpty() ? Component.literal("???") : displayItem.getHoverName();
            broadcastBundleDonateMessage(player, itemName);

            // Return any excess to player
            int excess = partialDonationItem.getCount() - ingredient.stack();
            if (excess > 0) {
                ItemStack returnStack = partialDonationItem.copyWithCount(excess);
                if (!player.getInventory().add(returnStack)) {
                    player.drop(returnStack, false);
                }
            }

            resetPartialDonation();

            checkBundleCompletion(player, bundleId, def, data);
            BundleSyncPayload.sendFarmSync(player);
        }

        return true;
    }

    /**
     * SDV parity: right-click on partial donation slot → retrieve 1 item to cursor.
     */
    public void retrieveOneFromPartial(ServerPlayer player, int bundleId) {
        if (readOnly) return;
        if (partialDonationItem == null || partialBundleId != bundleId) return;
        if (partialDonationComponents.isEmpty()) return;

        ItemStack cursor = this.getCarried();
        ItemStack firstComponent = partialDonationComponents.get(0);
        ItemStack oneItem = firstComponent.copyWithCount(1);

        if (cursor.isEmpty()) {
            this.setCarried(oneItem);
        } else if (ItemStack.isSameItemSameComponents(cursor, oneItem) && cursor.getCount() < cursor.getMaxStackSize()) {
            cursor.grow(1);
        } else {
            return; // Can't merge with current cursor item
        }

        firstComponent.shrink(1);
        if (firstComponent.isEmpty()) {
            partialDonationComponents.remove(0);
        }

        // Update partial total
        int newTotal = 0;
        for (ItemStack comp : partialDonationComponents) {
            newTotal += comp.getCount();
        }
        if (newTotal <= 0) {
            resetPartialDonation();
        } else {
            partialDonationItem.setCount(newTotal);
        }
    }

    /**
     * SDV parity: ReturnPartialDonations — return all partial items to player.
     * Called when closing the bundle page or the menu.
     *
     * @param toCursor if true, first item goes to cursor (SDV: to_hand parameter)
     */
    public void returnAllPartials(Player player, boolean toCursor) {
        if (partialDonationComponents.isEmpty()) {
            resetPartialDonation();
            return;
        }

        for (ItemStack component : partialDonationComponents) {
            if (component.isEmpty()) continue;
            ItemStack remainder = component.copy();
            if (toCursor && this.getCarried().isEmpty()) {
                this.setCarried(remainder.split(remainder.getMaxStackSize()));
                toCursor = false;
            }
            if (!remainder.isEmpty()) {
                player.getInventory().add(remainder);
                if (!remainder.isEmpty()) player.drop(remainder, false);
            }
        }
        resetPartialDonation();
    }

    /**
     * SDV parity: ResetPartialDonation — clear all partial donation state.
     */
    private void resetPartialDonation() {
        partialDonationComponents.clear();
        partialDonationItem = null;
        partialBundleId = -1;
        partialIngredientIndex = -1;
    }

    /** Whether there is an active partial donation. */
    public boolean hasPartialDonation() {
        return partialDonationItem != null;
    }

    /** The bundle ID of the current partial donation, or -1. */
    public int getPartialBundleId() { return partialBundleId; }

    /** The ingredient index of the current partial donation, or -1. */
    public int getPartialIngredientIndex() { return partialIngredientIndex; }

    /** The current partial stack count, or 0. */
    public int getPartialCount() {
        return partialDonationItem != null ? partialDonationItem.getCount() : 0;
    }

    /**
     * SDV parity: on menu close, return partial donations to player.
     */
    @Override
    public void removed(@Nonnull Player player) {
        super.removed(player);
        if (!player.level().isClientSide()) {
            returnAllPartials(player, false);
        }
    }

    // ═══════════════════════════════════════════════════════════════════
    //  Bundle Completion Helper
    // ═══════════════════════════════════════════════════════════════════

    private void checkBundleCompletion(Player player, int bundleId, BundleDefinition def, CommunityCenterSavedData data) {
        java.util.UUID uuid = player.getUUID();
        if (data.isBundleComplete(uuid, bundleId)) {
            if (def.areaId() == 6 && player instanceof ServerPlayer sp) {
                data.markBundleAllSlotsComplete(uuid, bundleId);
                data.markAreaComplete(uuid, 6);
                com.stardew.craft.communitycenter.AbandonedJojaMart.finishBundle(sp);
                return;
            }
            com.stardew.craft.StardewCraft.LOGGER.info("[REWARD-DEBUG] Bundle {} COMPLETE! Setting reward available.", bundleId);
            data.setRewardAvailable(uuid, bundleId, true);
            data.markBundleAllSlotsComplete(uuid, bundleId);

            if (player.level() instanceof ServerLevel sl) {
                net.minecraft.core.BlockPos ccOrigin = com.stardew.craft.interior.PlayerInteriorAllocator.get(sl).getCCOrigin(uuid);
                com.stardew.craft.communitycenter.JunimoNotePlacer.afterDonation(sl, uuid, ccOrigin);
            }

            // SDV: multiplayer "Bundle" complete message
            if (player instanceof ServerPlayer sp) {
                broadcastBundleCompleteMessage(sp);
            }

            boolean allDone = true;
            for (BundleDefinition bd
                    : StardewCommunityCenterVariantRegistry.area(uuid, def.areaId())) {
                if (!data.isBundleComplete(uuid, bd.bundleId())) {
                    allDone = false;
                    break;
                }
            }
            if (allDone) {
                data.markAreaComplete(uuid, def.areaId());
                onAreaComplete(player, def.areaId(), def.color());
            } else {
                spawnBundleCarrierJunimo(player, def.areaId(), def.color());
            }
        }
    }

    // ═══════════════════════════════════════════════════════════════════
    //  Multiplayer Chat Messages (SDV parity)
    // ═══════════════════════════════════════════════════════════════════

    /**
     * SDV: Game1.multiplayer.globalChatInfoMessage("BundleDonate", playerName, itemName)
     * Broadcasts to online farm members.
     */
    private void broadcastBundleDonateMessage(ServerPlayer player, Component itemName) {
        Component msg = Component.translatable("stardewcraft.chat.bundleDonate",
                com.stardew.craft.player.PlayerDisplayName.get(player), itemName);
        for (ServerPlayer sp : CommunityCenterOwnership.onlineFarmers(player)) {
            sp.sendSystemMessage(msg);
        }
    }

    /**
     * SDV: Game1.multiplayer.globalChatInfoMessage("Bundle")
     * Broadcasts bundle completion to online farm members.
     */
    private void broadcastBundleCompleteMessage(ServerPlayer player) {
        Component msg = Component.translatable("stardewcraft.chat.bundleComplete",
                com.stardew.craft.player.PlayerDisplayName.get(player));
        for (ServerPlayer sp : CommunityCenterOwnership.onlineFarmers(player)) {
            sp.sendSystemMessage(msg);
        }
    }
}
