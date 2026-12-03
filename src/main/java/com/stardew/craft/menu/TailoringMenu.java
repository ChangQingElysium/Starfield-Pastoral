package com.stardew.craft.menu;

import com.stardew.craft.port.PortEntities;
import com.stardew.craft.block.ModBlocks;
import com.stardew.craft.inventory.InventoryTrashPolicy;
import com.stardew.craft.item.ModItems;
import com.stardew.craft.item.cosmetic.StardewPantsItem;
import com.stardew.craft.item.cosmetic.StardewShirtItem;
import com.stardew.craft.item.equipment.StardewBootsItem;
import java.util.List;
import com.stardew.craft.player.PlayerDataManager;
import com.stardew.craft.sound.ModSounds;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.DataSlot;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

/** Each farmer uses a private feed and spool, including when another farmer uses the same table. */
public final class TailoringMenu extends AbstractContainerMenu {
    public static final int SEW_TICKS = 30;
    public static final SdvItemGrabLayout LAYOUT = SdvItemGrabLayout.inventoryOnly(102);
    private final SimpleContainer ingredients = new SimpleContainer(2);
    private final Player owner;
    private final BlockPos station;
    private final DataSlot remaining = DataSlot.standalone();
    private final DataSlot known = DataSlot.standalone();
    private final DataSlot feminine = DataSlot.standalone();
    private TailoringRecipes.Recipe recipe;
    private TailoringDye dye;
    private boolean customColor;
    private long finishAt;

    public TailoringMenu(int id, Inventory inventory) {
        this(id, inventory, null);
    }

    public TailoringMenu(int id, Inventory inventory, BlockPos station) {
        super(ModMenuTypes.TAILORING.get(), id);
        owner = inventory.player;
        this.station = station;
        addIngredientSlot(0, 14, 78);
        addIngredientSlot(1, 114, 30);
        for (int index = 0; index < 36; index++) {
            int inventorySlot = index < 27 ? index + 9 : index - 27;
            addSlot(new Slot(inventory, inventorySlot, LAYOUT.playerSlotX(index), LAYOUT.playerSlotY(index)));
        }
        addDataSlot(remaining);
        addDataSlot(known);
        addDataSlot(feminine);
        if (owner instanceof ServerPlayer farmer) {
            feminine.set(PlayerDataManager.getPlayerData(farmer).isMale() ? 0 : 1);
        }
        ingredients.addListener(container -> updateRecipe());
    }

    private void addIngredientSlot(int index, int x, int y) {
        addSlot(new Slot(ingredients, index, x, y) {
            @Override public boolean mayPlace(ItemStack stack) { return acceptsIngredient(index, stack); }
        });
    }

    public boolean fixedColorInFeed() {
        var feed = ingredients.getItem(0);
        return (feed.getItem() instanceof StardewShirtItem || feed.getItem() instanceof StardewPantsItem)
                && !TailoringDye.accepts(feed);
    }

    public int remainingTicks() { return remaining.get(); }
    public boolean knownResult() { return bootTransfer() || dyeing() || known.get() != 0; }

    private boolean bootTransfer() {
        return ingredients.getItem(0).getItem() instanceof StardewBootsItem
                && ingredients.getItem(1).getItem() instanceof StardewBootsItem;
    }

    private boolean dyeing() {
        return (customColor || dye != null) && TailoringDye.accepts(ingredients.getItem(0));
    }

    private ItemStack sewn(String id) {
        var item = TailoringRecipes.result(id);
        if (item == null) return ItemStack.EMPTY;
        var stack = new ItemStack(item);
        return dye != null && TailoringDye.accepts(stack) ? dye.apply(stack, true) : stack;
    }

    private List<String> outputs() {
        return recipe == null ? List.of() : recipe.outputs(feminine.get() != 0);
    }

    private void updateRecipe() {
        dye = TailoringDye.from(ingredients.getItem(1));
        customColor = TailoringDye.opensPicker(ingredients.getItem(1));
        recipe = TailoringRecipes.match(ingredients.getItem(0), ingredients.getItem(1));
        if (owner instanceof ServerPlayer farmer) {
            var ids = outputs();
            known.set(ids.size() == 1 && PlayerDataManager.getPlayerData(farmer)
                    .hasMailFlag("tailored_" + com.stardew.craft.port.PortJava.getFirst(ids)) ? 1 : 0);
        }
    }

    public boolean acceptsIngredient(int slot, ItemStack item) {
        if (!InventoryTrashPolicy.canTrash(item) && !item.is(ModItems.LUCKY_PURPLE_SHORTS.get())) return false;
        ItemStack other = ingredients.getItem(1 - slot);
        if (other.isEmpty()) return item.getItem() instanceof StardewBootsItem
                || (slot == 0 ? TailoringDye.accepts(item) || TailoringRecipes.feedItem(item)
                        : TailoringDye.isSpool(item) || TailoringRecipes.spoolItem(item));
        if (item.getItem() instanceof StardewBootsItem && other.getItem() instanceof StardewBootsItem) return true;
        if (TailoringDye.accepts(slot == 0 ? item : other) && TailoringDye.isSpool(slot == 0 ? other : item)) return true;
        return slot == 0 ? TailoringRecipes.match(item, other) != null : TailoringRecipes.match(other, item) != null;
    }

    public boolean multipleResults() { return outputs().size() > 1; }

    public boolean validRecipe() {
        if (fixedColorInFeed()) return false;
        if (bootTransfer() || dyeing()) return true;
        var ids = outputs();
        return !ids.isEmpty() && ids.stream().allMatch(id -> TailoringRecipes.result(id) != null);
    }

    public ItemStack preview() {
        ItemStack left = ingredients.getItem(0);
        if (dyeing()) return customColor ? left.copyWithCount(1) : dye.apply(left, false);
        if (bootTransfer()) return ((StardewBootsItem) left.getItem()).withStatsFrom(left, ingredients.getItem(1));
        var ids = outputs();
        if (ids.isEmpty()) return ItemStack.EMPTY;
        return sewn(com.stardew.craft.port.PortJava.getFirst(ids));
    }

    public boolean fitsInventory() {
        if (owner.getInventory().getFreeSlot() >= 0) return true;
        if (multipleResults() || !validRecipe()) return false;
        return owner.getInventory().getSlotWithRemainingSpace(preview()) >= 0;
    }

    @Override
    public boolean clickMenuButton(Player player, int id) {
        if (id != 0 || owner != player || remaining.get() != 0 || !stillValid(player)
                || !getCarried().isEmpty() || !validRecipe()) return false;
        if (!fitsInventory()) {
            player.displayClientMessage(net.minecraft.network.chat.Component.translatable("stardewcraft.forge.no_room"), true);
            return false;
        }
        remaining.set(SEW_TICKS);
        finishAt = owner.level().getGameTime() + SEW_TICKS;
        return true;
    }

    @Override
    public void broadcastChanges() {
        if (remaining.get() > 0 && owner instanceof ServerPlayer farmer) {
            remaining.set((int)Math.max(0L, finishAt - owner.level().getGameTime()));
            if (remaining.get() == 0 && stillValid(farmer) && validRecipe() && getCarried().isEmpty() && fitsInventory()) {
                if (customColor && dyeing()) {
                    var garment = ingredients.removeItem(0, 1);
                    var spool = ingredients.removeItem(1, 1);
                    if (ClothingDyeMenu.openLoose(farmer, garment)) {
                        farmer.playNotifySound(ModSounds.COIN.get(), SoundSource.PLAYERS, 1, 1);
                    } else {
                        farmer.getInventory().placeItemBackInInventory(garment);
                        farmer.getInventory().placeItemBackInInventory(spool);
                    }
                    return;
                }
                ItemStack result;
                boolean spendRight = recipe == null || recipe.SpendRightItem();
                if (bootTransfer() || dyeing()) {
                    result = preview();
                } else {
                    var ids = outputs();
                    String selected = ids.get(ids.size() == 1 ? 0 : farmer.getRandom().nextInt(ids.size()));
                    result = sewn(selected);
                    PlayerDataManager.getPlayerData(farmer).addMailFlag("tailored_" + selected);
                }
                ingredients.removeItem(0, 1);
                if (spendRight) ingredients.removeItem(1, 1);
                setCarried(result);
                farmer.playNotifySound(ModSounds.COIN.get(), SoundSource.PLAYERS, 1, 1);
            }
        }
        super.broadcastChanges();
    }

    @Override
    public void clicked(int index, int button, ClickType type, Player player) {
        if (player == owner && remaining.get() == 0) super.clicked(index, button, type, player);
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        if (owner != player || remaining.get() > 0 || index < 0 || index >= slots.size()) return ItemStack.EMPTY;
        Slot slot = getSlot(index);
        ItemStack stack = slot.getItem();
        if (stack.isEmpty()) return ItemStack.EMPTY;
        ItemStack before = stack.copy();
        if (index < 2) {
            if (!moveItemStackTo(stack, 2, slots.size(), true)) return ItemStack.EMPTY;
        } else {
            // Prefer the feed when empty. Dual-purpose ingredients can also enter the spool.
            boolean feedFirst = ingredients.getItem(0).isEmpty();
            int first = feedFirst ? 0 : 1, second = 1 - first;
            if (!(acceptsIngredient(first, stack) && moveItemStackTo(stack, first, first + 1, false))
                    && !(acceptsIngredient(second, stack) && moveItemStackTo(stack, second, second + 1, false))) {
                return ItemStack.EMPTY;
            }
        }
        if (stack.isEmpty()) slot.setByPlayer(ItemStack.EMPTY);
        else slot.setChanged();
        slot.onTake(player, stack);
        return before;
    }

    @Override
    public boolean stillValid(Player player) {
        if (station == null) return true;
        var state = player.level().getBlockState(station);
        return (state.is(ModBlocks.EMILY_SEWING_MACHINE.get()) || state.is(ModBlocks.SEWING_MACHINE.get()))
                && PortEntities.canInteractWithBlock(player, station, 4.0);
    }

    @Override
    public void removed(Player player) {
        super.removed(player);
        if (!player.level().isClientSide) clearContainer(player, ingredients);
    }
}
