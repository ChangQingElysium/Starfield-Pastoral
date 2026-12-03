package com.stardew.craft.item.cosmetic;

import com.stardew.craft.port.PortItemData;
import com.stardew.craft.cutscene.server.ServerCutsceneTracker;
import com.stardew.craft.gingerisland.ParcelOverflowMenu;
import com.stardew.craft.item.ModItems;
import com.stardew.craft.player.PlayerDataManager;
import com.stardew.craft.network.payload.EmilyOutfitWindow;
import net.minecraft.nbt.CompoundTag;
import com.stardew.craft.port.net.neoforged.neoforge.network.PacketDistributor;
import com.stardew.craft.port.net.minecraft.core.component.DataComponents;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import com.stardew.craft.port.net.minecraft.world.item.component.DyedItemColor;
import net.minecraftforge.items.ItemHandlerHelper;
import net.minecraftforge.items.wrapper.PlayerMainInvWrapper;

import java.util.ArrayList;
import java.util.List;

/** The four personal rewards from awardFestivalPrize emilyClothes (event 3917601). */
public final class EmilyClothingGift {
    public static final String EVENT = "emily_handmade_outfit";
    public static final int PIECES = 4;
    private static final String RECEIVED = "receivedEmilyMagicClothes";
    private static final String OVERFLOW = "StardewCraftEmilyClothingRemainder";

    private EmilyClothingGift() {}

    public static ItemStack piece(int index) {
        return switch (index) {
            case 0 -> ModItems.EMILYS_MAGIC_BOOTS.get().getDefaultInstance();
            case 1 -> ModItems.EMILYS_MAGIC_HAT.get().getDefaultInstance();
            case 2 -> ModItems.EMILYS_MAGIC_SHIRT.get().getDefaultInstance();
            case 3 -> {
                var pants = ModItems.GENIE_PANTS.get().getDefaultInstance();
                PortItemData.set(pants, DataComponents.DYED_COLOR, new DyedItemColor(0x008fef, true));
                yield pants;
            }
            default -> throw new IllegalArgumentException("Invalid outfit piece " + index);
        };
    }

    private static CompoundTag begin(ServerPlayer player) {
        var nbt = player.getPersistentData();
        var record = nbt.getCompound(Player.PERSISTED_NBT_TAG);
        var data = PlayerDataManager.getPlayerData(player);
        if (!record.getBoolean(RECEIVED)) {
            if (!data.hasMailFlag(RECEIVED) && !record.contains(OVERFLOW)) {
                record.putInt(OVERFLOW, (1 << PIECES) - 1);
            }
            record.putBoolean(RECEIVED, true);
            nbt.put(Player.PERSISTED_NBT_TAG, record);
            data.addMailFlag(RECEIVED);
        }
        return record;
    }

    /** Older standalone reward cues use the same receipt as the farmhouse scene. */
    public static void award(ServerPlayer player) {
        if (player.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG).getBoolean(RECEIVED)
                || PlayerDataManager.getPlayerData(player).hasMailFlag(RECEIVED)) return;
        var record = begin(player);
        int remaining = record.getInt(OVERFLOW);
        var inventory = new PlayerMainInvWrapper(player.getInventory());
        for (int i = 0; i < PIECES; i++) {
            if ((remaining & (1 << i)) != 0 && ItemHandlerHelper.insertItemStacked(inventory, piece(i), false).isEmpty()) {
                remaining &= ~(1 << i);
            }
        }
        record.putInt(OVERFLOW, remaining);
    }

    public static void award(ServerPlayer player, long session) {
        if (!ServerCutsceneTracker.isPlaying(player, session, EVENT)) return;
        begin(player);
        collect(player, session, -1);
    }

    public static void collect(ServerPlayer player, long session, int selected) {
        if (selected < -1 || selected >= PIECES || !ServerCutsceneTracker.isPlaying(player, session, EVENT)) return;
        var record = player.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG);
        if (!record.getBoolean(RECEIVED)) return;
        int mask = record.getInt(OVERFLOW);
        if (player.inventoryMenu.getCarried().isEmpty()) {
            var backpack = new PlayerMainInvWrapper(player.getInventory());
            // Farmer.addItemsByMenuIfNecessary tries the last item first.
            for (int i = PIECES - 1; i >= 0; i--) {
                if ((mask & (1 << i)) == 0 || selected >= 0 && selected != i) continue;
                if (ItemHandlerHelper.insertItemStacked(backpack, piece(i), false).isEmpty()) mask &= ~(1 << i);
            }
            record.putInt(OVERFLOW, mask);
            player.inventoryMenu.broadcastChanges();
        }
        PacketDistributor.sendToPlayer(player, new EmilyOutfitWindow(session, mask));
    }

    public static boolean received(ServerPlayer player) {
        var record = player.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG);
        return record.getBoolean(RECEIVED) && record.getInt(OVERFLOW) == 0;
    }

    /** The scene owns the client screen until it ends. Undelivered pieces survive logout. */
    public static void openPending(ServerPlayer player) {
        var nbt = player.getPersistentData();
        if (!nbt.contains(Player.PERSISTED_NBT_TAG)) return;
        var persisted = nbt.getCompound(Player.PERSISTED_NBT_TAG);
        int remaining = persisted.getInt(OVERFLOW);
        if (remaining == 0 || !player.isAlive() || player.containerMenu != player.inventoryMenu
                || ServerCutsceneTracker.isActive(player.getUUID())) return;
        List<ItemStack> overflow = new ArrayList<>(PIECES);
        for (int i = 0; i < PIECES; i++) {
            if ((remaining & (1 << i)) != 0) overflow.add(piece(i));
        }
        var provider = new SimpleMenuProvider((id, inventory, viewer) -> {
            var menu = new ParcelOverflowMenu(id, inventory);
            for (int slot = 0; slot < overflow.size(); slot++) menu.getContainer().setItem(slot, overflow.get(slot));
            return menu;
        }, ModItems.EMILYS_MAGIC_SHIRT.get().getDescription());
        if (player.openMenu(provider).isPresent()) persisted.remove(OVERFLOW);
    }
}
