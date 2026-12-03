package com.stardew.craft.npc.runtime;

import com.google.gson.JsonObject;
import com.stardew.craft.gingerisland.ParcelOverflowMenu;
import com.stardew.craft.npc.data.NpcDataRegistry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.items.ItemHandlerHelper;
import net.neoforged.neoforge.items.wrapper.PlayerMainInvWrapper;

final class NpcGiftReturns {
    private static final String PENDING = "StardewCraftNpcGiftReturns";

    private NpcGiftReturns() {}

    // Dialogue.getCurrentDialogue creates a fresh, base-quality item from the selected reply.
    static void deliver(ServerPlayer player, String npcId, String reply, ItemStack gift) {
        var tastes = NpcDataRegistry.tastes().get(npcId);
        if (tastes == null || !(tastes.get("returned_gifts") instanceof JsonObject returns)) return;
        String token = VanillaGiftTasteResolver.objectToken(gift);
        String key = "stardewcraft.npc." + npcId + ".acceptgift_(o)" + token;
        if (!key.equals(reply) && !("$s" + key).equals(reply)) return;
        if (!returns.has(token) || !returns.get(token).isJsonPrimitive()) return;
        var id = ResourceLocation.tryParse(returns.get(token).getAsString());
        if (id != null) deliver(player, id);
    }

    static void deliver(ServerPlayer player, ResourceLocation id) {
        var item = BuiltInRegistries.ITEM.getOptional(id);
        if (item.isEmpty()) return;
        var award = item.get().getDefaultInstance();
        if (player.getMainHandItem().isEmpty()) {
            player.setItemInHand(InteractionHand.MAIN_HAND, award);
            return;
        }
        var remainder = ItemHandlerHelper.insertItemStacked(new PlayerMainInvWrapper(player.getInventory()), award, false);
        if (remainder.isEmpty()) return;

        var data = player.getPersistentData();
        var persisted = data.getCompound(Player.PERSISTED_NBT_TAG);
        var queue = persisted.getList(PENDING, Tag.TAG_STRING);
        queue.add(StringTag.valueOf(id.toString()));
        persisted.put(PENDING, queue);
        data.put(Player.PERSISTED_NBT_TAG, persisted);
    }

    // The dialogue owns the screen until it closes. Keep any undelivered items across logout.
    static void openPending(ServerPlayer player) {
        var data = player.getPersistentData();
        if (!data.contains(Player.PERSISTED_NBT_TAG, Tag.TAG_COMPOUND)) return;
        var persisted = data.getCompound(Player.PERSISTED_NBT_TAG);
        if (!persisted.contains(PENDING) || !player.isAlive() || player.containerMenu != player.inventoryMenu) return;
        ListTag queue = persisted.getList(PENDING, Tag.TAG_STRING);
        if (queue.isEmpty() || com.stardew.craft.cutscene.server.ServerCutsceneTracker.isActive(player.getUUID())) return;
        var id = ResourceLocation.tryParse(queue.getString(0));
        if (id == null) return;
        var item = BuiltInRegistries.ITEM.getOptional(id);
        if (item.isEmpty()) return;
        var award = item.get().getDefaultInstance();
        var menu = new SimpleMenuProvider((syncId, inv, viewer) -> new ParcelOverflowMenu(syncId, inv, award), award.getHoverName());
        if (player.openMenu(menu).isPresent()) {
            queue.remove(0);
            if (queue.isEmpty()) persisted.remove(PENDING);
        }
    }
}
