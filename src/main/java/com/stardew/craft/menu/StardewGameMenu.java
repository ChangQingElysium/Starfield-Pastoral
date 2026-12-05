package com.stardew.craft.menu;

import com.stardew.craft.network.payload.EquipmentActionPayload;
import net.minecraft.server.level.ServerPlayer;
import com.stardew.craft.communitycenter.network.OpenBundleViewerPayload;
import com.stardew.craft.communitycenter.state.CCStoryFlags;
import com.stardew.craft.player.PlayerDataEventHandler;
import com.stardew.craft.player.PlayerDataManager;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.inventory.DataSlot;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

/**
 * Server-authoritative container behind the Stardew-style game menu.
 *
 * <p>The screen is free to draw these slots with Stardew assets, but all inventory
 * interaction stays on Minecraft's normal {@link Slot}/{@link AbstractContainerMenu}
 * path so other inventory mods can recognize it.</p>
 */
@SuppressWarnings("null")
public final class StardewGameMenu extends AbstractContainerMenu {
    public static final int MAIN_INVENTORY_SLOT_COUNT = 27;
    public static final int HOTBAR_SLOT_COUNT = 9;
    public static final int PLAYER_SLOT_COUNT = MAIN_INVENTORY_SLOT_COUNT + HOTBAR_SLOT_COUNT;

    public static final int VIEW_ROOM = 10;
    public static final int JUNGLE_JUNIMO = 16;
    public static final String JUNGLE_FLAG = "activatedJungleJunimo";
    private final DataSlot skillsReturn = DataSlot.standalone();

    // Ordered projects light up immediately, before tomorrow's mail becomes effective.
    private final DataSlot orderedRooms = DataSlot.standalone();

    public boolean orderedRoom(int area) {
        return (orderedRooms.get() & (1 << area)) != 0;
    }

    public void returnToSkills() {
        skillsReturn.set(1);
        broadcastChanges();
    }

    public boolean consumeSkillsReturn() {
        if (skillsReturn.get() == 0) return false;
        skillsReturn.set(0);
        return true;
    }

    @Override
    public boolean clickMenuButton(Player player, int button) {
        if (!(player instanceof ServerPlayer sp) || !getCarried().isEmpty()) return false;
        if (button >= VIEW_ROOM && button < VIEW_ROOM + 6) {
            OpenBundleViewerPayload.open(sp, button - VIEW_ROOM);
            return true;
        }
        if (button != JUNGLE_JUNIMO) return false;
        var data = PlayerDataManager.getPlayerData(sp);
        if (!CCStoryFlags.finishedCommunityCenter(data) || data.hasMailFlag(CCStoryFlags.JOJA_MEMBER)
                || data.hasMailFlag(JUNGLE_FLAG)) return false;
        data.addMailFlag(JUNGLE_FLAG);
        PlayerDataEventHandler.syncPlayerData(sp, data);
        return true;
    }

    public StardewGameMenu(int containerId, Inventory playerInventory) {
        super(ModMenuTypes.STARDEW_GAME_MENU.get(), containerId);

        addDataSlot(skillsReturn);
        addDataSlot(orderedRooms);
        if (playerInventory.player instanceof ServerPlayer sp) {
            int rooms = 0;
            for (int area = 0; area < 6; area++)
                if (CCStoryFlags.farmHasOrWillHave(sp, CCStoryFlags.areaFlag(area))) rooms |= 1 << area;
            orderedRooms.set(rooms);
        }

        // The screen assigns the final visual positions after it knows its GUI scale.
        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 9; col++) {
                addSlot(new Slot(playerInventory, col + row * 9 + 9, 0, 0));
            }
        }
        for (int col = 0; col < 9; col++) {
            addSlot(new Slot(playerInventory, col, 0, 0));
        }
    }

    /** Converts a vanilla player-inventory index (0..35) to this menu's slot index. */
    public static int menuSlotForInventoryIndex(int inventoryIndex) {
        if (inventoryIndex < 0 || inventoryIndex >= PLAYER_SLOT_COUNT) {
            return -1;
        }
        return inventoryIndex < HOTBAR_SLOT_COUNT
                ? MAIN_INVENTORY_SLOT_COUNT + inventoryIndex
                : inventoryIndex - HOTBAR_SLOT_COUNT;
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        if (index < 0 || index >= slots.size()) {
            return ItemStack.EMPTY;
        }

        Slot slot = slots.get(index);
        if (!slot.hasItem()) {
            return ItemStack.EMPTY;
        }

        ItemStack source = slot.getItem();
        ItemStack original = source.copy();
        if (player instanceof ServerPlayer serverPlayer
                && EquipmentActionPayload.tryQuickEquip(serverPlayer, source)) {
            if (source.isEmpty()) {
                slot.setByPlayer(ItemStack.EMPTY);
            } else {
                slot.setChanged();
            }
            slot.onTake(player, source);
            broadcastChanges();
            return original;
        }

        boolean moved;
        if (index < MAIN_INVENTORY_SLOT_COUNT) {
            moved = moveItemStackTo(source, MAIN_INVENTORY_SLOT_COUNT, PLAYER_SLOT_COUNT, false);
        } else {
            moved = moveItemStackTo(source, 0, MAIN_INVENTORY_SLOT_COUNT, false);
        }
        if (!moved) {
            return ItemStack.EMPTY;
        }

        if (source.isEmpty()) {
            slot.setByPlayer(ItemStack.EMPTY);
        } else {
            slot.setChanged();
        }
        slot.onTake(player, source);
        return original;
    }

    @Override
    public boolean stillValid(Player player) {
        return true;
    }
}
