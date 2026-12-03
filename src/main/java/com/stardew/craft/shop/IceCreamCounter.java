package com.stardew.craft.shop;

import com.stardew.craft.port.PortEntities;
import com.stardew.craft.block.ModBlocks;
import com.stardew.craft.entity.npc.StardewNpcEntity;
import com.stardew.craft.network.payload.OpenShopScreenPayload;
import com.stardew.craft.player.PlayerStardewDataAPI;
import com.stardew.craft.time.StardewTimeManager;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.InteractionResult;
import com.stardew.craft.port.net.neoforged.neoforge.network.PacketDistributor;

import java.util.List;

public final class IceCreamCounter {
    private static final String SHOP = "IceCreamStand";
    // Town's IceCreamStand tile faces the one-cell aisle occupied by the vendor.
    public static final BlockPos COUNTER = new BlockPos(100, 64, 47);
    private static final ShopCounterFront CUSTOMERS = ShopCounterFront.southOf(COUNTER, 1, 3);
    private static final AABB AISLE = new AABB(100, 64, 44, 101, 66, 47);

    private IceCreamCounter() {}

    public static boolean isShop(String id) {
        return SHOP.equals(id) || "stardewcraft:ice_cream_stand".equals(id);
    }

    private static boolean atCounter(ServerPlayer player) {
        var level = player.serverLevel();
        return CUSTOMERS.contains(player) && player.isAlive() && !player.isSpectator()
                && PortEntities.canInteractWithBlock(player, COUNTER, 0) && level.getBlockState(COUNTER).is(ModBlocks.ICE_CREAM_STAND.get());
    }

    private static StardewNpcEntity vendor(ServerPlayer player) {
        return player.serverLevel().getEntitiesOfClass(StardewNpcEntity.class, AISLE,
                npc -> npc.isAlive() && AISLE.contains(npc.position())).stream().findFirst().orElse(null);
    }

    public static boolean canBuy(ServerPlayer player) {
        return atCounter(player) && StardewTimeManager.get().getCurrentSeason() == 1 && vendor(player) != null;
    }

    public static boolean canServe(ServerPlayer player, StardewNpcEntity npc) {
        return CUSTOMERS.contains(player) && AISLE.contains(npc.position()) && npc.isAlive()
                && StardewTimeManager.get().getCurrentSeason() == 1 && atCounter(player);
    }

    public static void interact(ServerPlayer player) {
        if (!atCounter(player)) return;
        if (StardewTimeManager.get().getCurrentSeason() != 1) {
            player.displayClientMessage(Component.translatable("stardewcraft.shop.ice_cream.not_summer"), false);
            return;
        }
        var owner = vendor(player);
        if (owner == null) {
            player.displayClientMessage(Component.translatable("stardewcraft.shop.ice_cream.come_back_later"), false);
            return;
        }
        open(player, owner);
    }

    public static InteractionResult open(ServerPlayer player, StardewNpcEntity owner) {
        var shop = ShopRegistry.get(SHOP);
        if (shop == null) return InteractionResult.PASS;
        PacketDistributor.sendToPlayer(player, new OpenShopScreenPayload(SHOP,
                PlayerStardewDataAPI.getMoney(player), ShopRegistry.getFilteredItemsForPlayer(SHOP, shop, player),
                owner.getNpcId(), "", List.of()));
        return InteractionResult.SUCCESS;
    }
}
