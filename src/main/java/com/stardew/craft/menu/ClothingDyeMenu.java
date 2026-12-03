package com.stardew.craft.menu;

import com.stardew.craft.port.PortItemData;
import com.stardew.craft.item.cosmetic.StardewCosmeticItem;
import com.stardew.craft.item.cosmetic.StardewCosmeticSlot;
import com.stardew.craft.network.payload.EquipmentActionPayload;
import com.stardew.craft.player.PlayerDataManager;
import com.stardew.craft.port.net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.DataSlot;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import com.stardew.craft.port.net.minecraft.world.item.component.DyedItemColor;

/** The sewing machine owns one loose garment. The pots display copies of the farmer's worn garments. */
public final class ClothingDyeMenu extends AbstractContainerMenu {
    private static final StardewCosmeticSlot[] PARTS = {StardewCosmeticSlot.SHIRT, StardewCosmeticSlot.PANTS};
    private final SimpleContainer garments = new SimpleContainer(PARTS.length);
    private final DataSlot worn = DataSlot.standalone();
    private final Player owner;

    public ClothingDyeMenu(int id, Inventory inventory) {
        super(ModMenuTypes.CLOTHING_DYE.get(), id);
        owner = inventory.player;
        for (int part = 0; part < PARTS.length; part++) {
            addSlot(new Slot(garments, part, 0, 0) {
                @Override public boolean isActive() { return false; }
                @Override public boolean mayPlace(ItemStack stack) { return false; }
                @Override public boolean mayPickup(Player player) { return false; }
            });
        }
        addDataSlot(worn);
    }

    static boolean openLoose(ServerPlayer farmer, ItemStack garment) {
        int part = ((StardewCosmeticItem) garment.getItem()).getCosmeticSlot() == StardewCosmeticSlot.SHIRT ? 0 : 1;
        return farmer.openMenu(new SimpleMenuProvider((id, inventory, player) -> {
            var menu = new ClothingDyeMenu(id, inventory);
            menu.garments.setItem(part, garment);
            return menu;
        }, Component.translatable("gui.stardewcraft.tailoring.Character_DyeColor"))).isPresent();
    }

    static boolean openWorn(ServerPlayer farmer) {
        var data = PlayerDataManager.getPlayerData(farmer);
        if (!TailoringDye.accepts(PARTS[0].equipped(data)) && !TailoringDye.accepts(PARTS[1].equipped(data))) return false;
        return farmer.openMenu(new SimpleMenuProvider((id, inventory, player) -> {
            var menu = new ClothingDyeMenu(id, inventory);
            menu.worn.set(1);
            for (int part = 0; part < PARTS.length; part++) {
                var item = PARTS[part].equipped(data);
                if (TailoringDye.accepts(item)) menu.garments.setItem(part, item);
            }
            return menu;
        }, Component.translatable("gui.stardewcraft.tailoring.Character_DyeColor"))).isPresent();
    }

    public boolean dyeingWorn() { return worn.get() == 1; }
    public ItemStack garment(int part) { return garments.getItem(part); }

    /** The native button packet carries two VarInts and checks the active container ID. */
    public static int colorButton(int part, int rgb) { return part << 24 | rgb & 0xFFFFFF; }

    @Override
    public boolean clickMenuButton(Player player, int button) {
        int part = button >>> 24;
        if (!(player instanceof ServerPlayer farmer) || player != owner || farmer.containerMenu != this || part >= PARTS.length) return false;
        var before = garment(part);
        if (!TailoringDye.accepts(before)) return false;
        var updated = before.copyWithCount(1);
        PortItemData.set(updated, DataComponents.DYED_COLOR, new DyedItemColor(button & 0xFFFFFF, true));
        if (dyeingWorn()) {
            var data = PlayerDataManager.getPlayerData(farmer);
            if (!ItemStack.isSameItemSameTags(before, PARTS[part].equipped(data))) return false;
            PARTS[part].equip(data, updated);
            EquipmentActionPayload.syncEquipment(farmer, data);
        }
        garments.setItem(part, updated);
        return true;
    }

    @Override public boolean stillValid(Player player) { return player == owner; }
    @Override public ItemStack quickMoveStack(Player player, int index) { return ItemStack.EMPTY; }
    @Override public void clicked(int slot, int button, ClickType type, Player player) { }

    @Override
    public void removed(Player player) {
        super.removed(player);
        if (!player.level().isClientSide && !dyeingWorn()) clearContainer(player, garments);
    }
}
