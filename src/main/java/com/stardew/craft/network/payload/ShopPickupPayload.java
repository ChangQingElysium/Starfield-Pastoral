package com.stardew.craft.network.payload;

import com.stardew.craft.inventory.FarmBackpack;

import com.stardew.craft.StardewCraft;
import com.stardew.craft.shop.ShopPendingPickupData;
import net.minecraft.core.registries.BuiltInRegistries;
import com.stardew.craft.port.net.minecraft.network.RegistryFriendlyByteBuf;
import com.stardew.craft.port.net.minecraft.network.codec.ByteBufCodecs;
import com.stardew.craft.port.net.minecraft.network.codec.StreamCodec;
import com.stardew.craft.port.net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import com.stardew.craft.port.net.neoforged.neoforge.network.handling.IPayloadContext;

import java.util.List;

/**
 * Client → Server: player has closed the shop screen (or placed heldItem into a slot).
 * The server grants only items already recorded in the persistent purchase escrow.
 */
@SuppressWarnings("null")
public record ShopPickupPayload(
    String itemId,
    int    quantity,
    int    targetSlot  // ≥0 = place in this specific inventory slot; -1 = auto (first available)
) implements CustomPacketPayload {

    public static final Type<ShopPickupPayload> TYPE =
        new Type<>(new ResourceLocation(StardewCraft.MODID, "shop_pickup"));

    public static final StreamCodec<RegistryFriendlyByteBuf, ShopPickupPayload> STREAM_CODEC =
        StreamCodec.composite(
            ByteBufCodecs.STRING_UTF8, ShopPickupPayload::itemId,
            ByteBufCodecs.INT,         ShopPickupPayload::quantity,
            ByteBufCodecs.INT,         ShopPickupPayload::targetSlot,
            ShopPickupPayload::new
        );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    static void recordValidatedPurchase(ServerPlayer player, String itemId, int quantity) {
        recordValidatedPurchase(player, "", itemId, quantity);
    }

    static void recordValidatedPurchase(ServerPlayer player, String shopId, String itemId, int quantity) {
        recordValidatedPurchase(player, shopId, itemId, quantity, 0);
    }

    static void recordValidatedPurchase(ServerPlayer player, String shopId, String itemId, int quantity, int purchaseStack) {
        if (player == null || itemId == null || itemId.isEmpty() || quantity <= 0) return;
        ResourceLocation id = ResourceLocation.tryParse(itemId);
        if (id == null) return;
        Item item = BuiltInRegistries.ITEM.get(id);
        if (item == null || item == Items.AIR) return;

        int remaining = quantity;
        var prototype = com.stardew.craft.gingerisland.ResortBar.stockStack(shopId, new ItemStack(item));
        if (com.stardew.craft.gingerisland.QiGemShop.SHOP_ID.equals(shopId)
                && com.stardew.craft.shop.PierreStocklist.ITEM.equals(itemId)) {
            com.stardew.craft.shop.PierreStocklist.acquired(player, prototype);
        }
        prototype = com.stardew.craft.item.UpholsteredSeatItem.stockStack(prototype, purchaseStack);
        int maxStackSize = prototype.getMaxStackSize();
        ShopPendingPickupData data = ShopPendingPickupData.get(player.server);
        while (remaining > 0) {
            int count = Math.min(remaining, maxStackSize);
            data.add(player.getUUID(), prototype.copyWithCount(count));
            remaining -= count;
        }
    }

    public static void handle(ShopPickupPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (!(context.player() instanceof ServerPlayer player)) return;
            if (payload.itemId() == null || payload.itemId().isEmpty()) return;
            if (payload.itemId().startsWith("recipe:")) return;
            if (payload.itemId().startsWith("wallpaper:") || payload.itemId().startsWith("flooring:")) return;
            if (FarmBackpack.locked(player, payload.targetSlot())) return;
            ResourceLocation rl;
            try { rl = new ResourceLocation(payload.itemId()); }
            catch (Exception ignored) { return; }

            List<ItemStack> claimed = ShopPendingPickupData.get(player.server)
                .take(player.getUUID(), rl, payload.quantity());
            if (claimed.isEmpty()) return;

            int targetSlot = payload.targetSlot();
            boolean firstStack = true;
            for (ItemStack stack : claimed) {
                if (firstStack && targetSlot >= 0 && targetSlot < FarmBackpack.capacity(player)) {
                    ItemStack existing = player.getInventory().getItem(targetSlot);
                    if (existing.isEmpty()) {
                        player.getInventory().setItem(targetSlot, stack);
                    } else if (ItemStack.isSameItemSameTags(existing, stack)
                            && existing.getCount() < existing.getMaxStackSize()) {
                        int canAdd = existing.getMaxStackSize() - existing.getCount();
                        int toAdd = Math.min(canAdd, stack.getCount());
                        existing.grow(toAdd);
                        if (toAdd < stack.getCount()) {
                            ItemStack leftover = stack.copyWithCount(stack.getCount() - toAdd);
                            if (!player.getInventory().add(leftover)) player.drop(leftover, false);
                        }
                    } else if (!player.getInventory().add(stack)) {
                        player.drop(stack, false);
                    }
                } else if (!player.getInventory().add(stack)) {
                    player.drop(stack, false);
                }

                firstStack = false;
            }
            player.getInventory().setChanged();
            player.inventoryMenu.broadcastChanges();
        });
    }

    public static void deliverAllPending(ServerPlayer player) {
        if (player == null) return;
        List<ItemStack> pending = ShopPendingPickupData.get(player.server).takeAll(player.getUUID());
        if (pending.isEmpty()) return;
        for (ItemStack stack : pending) {
            if (!player.getInventory().add(stack)) player.drop(stack, false);
        }
        player.getInventory().setChanged();
        player.inventoryMenu.broadcastChanges();
    }
}
