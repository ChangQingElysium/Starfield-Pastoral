package com.stardew.craft.festival.squid;

import com.stardew.craft.port.PortItemStacks;
import com.stardew.craft.menu.ModMenuTypes;
import com.stardew.craft.network.ItemPickupHudPacket;
import com.stardew.craft.network.payload.HoldUpItemPayload;
import com.stardew.craft.player.PlayerStardewDataAPI;
import net.minecraft.nbt.ListTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

import java.util.List;

/** One personal prize parcel. Receipts and remaining stacks are saved in the same player record. */
public final class SquidFestRewards extends AbstractContainerMenu {
    private static final int SLOTS = 12;
    private final SimpleContainer parcel = new SimpleContainer(SLOTS);

    public SquidFestRewards(int id, Inventory inventory) {
        super(ModMenuTypes.SQUID_FEST_REWARDS.get(), id);
        if (inventory.player instanceof ServerPlayer player) {
            var saved = PlayerStardewDataAPI.getData(player).getSquidFestParcel();
            for (int i = 0; i < Math.min(saved.size(), SLOTS); i++) {
                parcel.setItem(i, PortItemStacks.parseOptional(player.level().registryAccess(), saved.getCompound(i)));
            }
        }
        for (int i = 0; i < SLOTS; i++) {
            addSlot(new Slot(parcel, i, 0, 0) {
                @Override public boolean mayPlace(ItemStack stack) { return false; }
                @Override public boolean mayPickup(Player player) { return false; }
            });
        }
        for (int i = 0; i < 36; i++) addSlot(new Slot(inventory, (i + 9) % 36, 0, 0));
    }

    static void pack(ServerPlayer player, List<ItemStack> rewards) {
        var saved = new ListTag();
        for (var reward : rewards) if (!reward.isEmpty()) saved.add(com.stardew.craft.port.PortItemStacks.save(reward, player.level().registryAccess()));
        PlayerStardewDataAPI.getData(player).setSquidFestParcel(saved);
    }

    static void open(ServerPlayer player) {
        if (!(player.containerMenu instanceof SquidFestRewards)) {
            player.openMenu(new SimpleMenuProvider((id, inventory, viewer) -> new SquidFestRewards(id, inventory),
                    Component.translatable("stardewcraft.squid_fest.booth.get_rewards")));
        }
    }

    @Override public boolean stillValid(Player player) { return true; }

    @Override public void clicked(int slot, int button, ClickType type, Player player) {
        if (slot >= 0 && slot < SLOTS) {
            if ((type == ClickType.PICKUP || type == ClickType.QUICK_MOVE) && getCarried().isEmpty())
                quickMoveStack(player, slot);
            return;
        }
        super.clicked(slot, button, type, player);
    }

    @Override public ItemStack quickMoveStack(Player player, int slot) {
        if (!(player instanceof ServerPlayer server) || slot < 0 || slot >= SLOTS) return ItemStack.EMPTY;
        var stack = parcel.getItem(slot);
        if (stack.isEmpty()) return ItemStack.EMPTY;
        var before = stack.copy();
        player.getInventory().add(stack);
        int taken = before.getCount() - stack.getCount();
        if (taken > 0) {
            pack(server, com.stardew.craft.port.PortItemStacks.items(parcel));
            ItemPickupHudPacket.sendTo(server, before, taken, false);
            HoldUpItemPayload.sendTo(server, before);
            broadcastChanges();
            if (parcel.isEmpty()) server.closeContainer();
        }
        return ItemStack.EMPTY;
    }

    @Override public void removed(Player player) {
        super.removed(player);
        if (!(player instanceof ServerPlayer server) || server.hasDisconnected() || parcel.isEmpty()) return;
        // ItemGrabMenu.superEssential leaves uncollected prizes at the player's feet on a normal close.
        for (int i = 0; i < SLOTS; i++) {
            var stack = parcel.getItem(i);
            if (stack.isEmpty()) continue;
            var drop = new ItemEntity(server.serverLevel(), server.getX(), server.getY() + 0.1, server.getZ(),
                    stack.copy(), 0, 0, 0);
            drop.setTarget(server.getUUID());
            drop.setDefaultPickUpDelay();
            if (server.serverLevel().addFreshEntity(drop)) parcel.removeItemNoUpdate(i);
        }
        pack(server, com.stardew.craft.port.PortItemStacks.items(parcel));
    }
}
