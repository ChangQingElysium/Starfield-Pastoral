package com.stardew.craft.menu;

import com.stardew.craft.port.PortEntities;
import com.stardew.craft.inventory.InventoryTrashPolicy;
import com.stardew.craft.item.SpecificBaitItem;
import com.stardew.craft.item.artisan.SmokedFishItem;
import com.stardew.craft.item.cosmetic.StardewCosmeticSlot;
import com.stardew.craft.npc.runtime.VanillaGiftTasteResolver;
import com.stardew.craft.player.PlayerDataManager;
import com.stardew.craft.sound.ModSounds;
import com.stardew.craft.specialorder.SpecialOrderContextTagService;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

import java.util.List;
import java.util.Set;

public final class DyePotsMenu extends AbstractContainerMenu {
    public static final SdvItemGrabLayout LAYOUT = SdvItemGrabLayout.inventoryOnly(102);
    public static final int POT_COUNT = 6;
    private static final List<Set<String>> COLORS = List.of(
            Set.of("color_red", "color_salmon", "color_dark_red", "color_pink"),
            Set.of("color_orange", "color_dark_orange", "color_dark_brown", "color_brown", "color_copper"),
            Set.of("color_yellow", "color_dark_yellow", "color_gold", "color_sand"),
            Set.of("color_green", "color_dark_green", "color_lime", "color_yellow_green", "color_jade"),
            Set.of("color_blue", "color_dark_blue", "color_dark_cyan", "color_light_cyan", "color_cyan", "color_aquamarine"),
            Set.of("color_purple", "color_dark_purple", "color_dark_pink", "color_pale_violet_red", "color_poppyseed", "color_iridium"));
    private final SimpleContainer pots = new SimpleContainer(POT_COUNT);
    private final BlockPos station;
    private final Player owner;
    private long fullSoundAt = -1;

    public DyePotsMenu(int id, Inventory inventory) { this(id, inventory, null); }

    public DyePotsMenu(int id, Inventory inventory, BlockPos station) {
        super(ModMenuTypes.DYE_POTS.get(), id);
        this.station = station;
        owner = inventory.player;
        for (int i = 0; i < POT_COUNT; i++) {
            addSlot(new Slot(pots, i, 25 + i * 18, 57) {
                @Override public int getMaxStackSize() { return 1; }
                @Override public boolean mayPlace(ItemStack stack) { return potIndex(stack) == getContainerSlot(); }
            });
        }
        for (int i = 0; i < 36; i++) {
            addSlot(new Slot(inventory, i < 27 ? i + 9 : i - 27, LAYOUT.playerSlotX(i), LAYOUT.playerSlotY(i)));
        }
    }

    public static boolean isWearingDyeable(ServerPlayer farmer) {
        var data = PlayerDataManager.getPlayerData(farmer);
        return TailoringDye.accepts(StardewCosmeticSlot.SHIRT.equipped(data))
                || TailoringDye.accepts(StardewCosmeticSlot.PANTS.equipped(data));
    }

    public static int potIndex(ItemStack item) {
        if (!InventoryTrashPolicy.canTrash(item)) return -1;
        var tags = TailoringRecipes.tags(item);
        ItemStack ingredient;
        if (item.getItem() instanceof SmokedFishItem fish) ingredient = new ItemStack(fish.getSourceItem());
        else if (item.getItem() instanceof SpecificBaitItem) ingredient = SpecificBaitItem.getTargetFishStack(item);
        else ingredient = SpecialOrderContextTagService.colorSource(item);
        if (ingredient != item && !ingredient.isEmpty()) tags.addAll(VanillaGiftTasteResolver.contextTags(ingredient));
        for (int i = 0; i < COLORS.size(); i++) {
            if (!java.util.Collections.disjoint(COLORS.get(i), tags)) return i;
        }
        return -1;
    }

    public boolean full() {
        for (int i = 0; i < POT_COUNT; i++) if (pots.getItem(i).isEmpty()) return false;
        return true;
    }

    @Override
    public void clicked(int index, int button, ClickType action, Player player) {
        if (player != owner) return;
        if (index < 0 || index >= POT_COUNT) {
            super.clicked(index, button, action, player);
            return;
        }
        if (action == ClickType.QUICK_MOVE) {
            quickMoveStack(player, index);
            return;
        }
        if (button != 0 || action != ClickType.PICKUP) return;
        ItemStack held = getCarried(), old = pots.getItem(index);
        if (!held.isEmpty() && potIndex(held) != index) return;
        if (held.isEmpty() || ItemStack.isSameItemSameTags(held, old)) {
            if (old.isEmpty() || !held.isEmpty() && held.getCount() >= held.getMaxStackSize()) return;
            pots.removeItemNoUpdate(index);
            if (held.isEmpty()) setCarried(old);
            else held.grow(1);
        } else {
            pots.setItem(index, held.split(1));
            if (!old.isEmpty()) {
                if (!held.isEmpty()) {
                    if (!player.level().isClientSide) player.getInventory().placeItemBackInInventory(held);
                }
                setCarried(old);
            }
        }
        slosh(player);
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        if (player != owner || index < 0 || index >= slots.size()) return ItemStack.EMPTY;
        var slot = getSlot(index);
        var stack = slot.getItem();
        if (stack.isEmpty()) return ItemStack.EMPTY;
        var before = stack.copy();
        if (index < POT_COUNT) {
            if (!moveItemStackTo(stack, POT_COUNT, slots.size(), false)) return ItemStack.EMPTY;
        } else {
            int pot = potIndex(stack);
            if (pot < 0 || !pots.getItem(pot).isEmpty()) return ItemStack.EMPTY;
            pots.setItem(pot, stack.split(1));
        }
        if (stack.isEmpty()) slot.set(ItemStack.EMPTY);
        else slot.setChanged();
        slosh(player);
        return before;
    }

    private void slosh(Player player) {
        if (player instanceof ServerPlayer farmer) {
            farmer.playNotifySound(ModSounds.QUICK_SLOSH.get(), SoundSource.PLAYERS, 1, 1);
            fullSoundAt = full() ? player.level().getGameTime() + 4 : -1;
        }
    }

    @Override public void broadcastChanges() {
        if (fullSoundAt >= 0 && owner instanceof ServerPlayer farmer && farmer.level().getGameTime() >= fullSoundAt) {
            fullSoundAt = -1;
            farmer.playNotifySound(ModSounds.NEW_ARTIFACT.get(), SoundSource.PLAYERS, 1, 1);
        }
        super.broadcastChanges();
    }

    @Override
    public boolean clickMenuButton(Player player, int button) {
        if (button != 0 || !(player instanceof ServerPlayer farmer) || player != owner || player.containerMenu != this
                || !stillValid(player) || !full() || !getCarried().isEmpty() || !isWearingDyeable(farmer)) return false;
        var payment = new java.util.ArrayList<ItemStack>(POT_COUNT);
        for (int i = 0; i < POT_COUNT; i++) payment.add(pots.removeItem(i, 1));
        if (!ClothingDyeMenu.openWorn(farmer)) {
            for (var item : payment) farmer.getInventory().placeItemBackInInventory(item);
            return false;
        }
        farmer.playNotifySound(ModSounds.GLUG.get(), SoundSource.PLAYERS, 1, 1);
        return true;
    }

    @Override public boolean stillValid(Player player) {
        return owner == player && (station == null || player.level().getBlockState(station).is(com.stardew.craft.block.ModBlocks.EMILY_DYE_POTS.get())
                && PortEntities.canInteractWithBlock(player, station, 4.0));
    }

    @Override public void removed(Player player) {
        super.removed(player);
        if (!player.level().isClientSide) clearContainer(player, pots);
    }
}
