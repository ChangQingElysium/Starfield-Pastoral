package com.stardew.craft.shop;

import com.stardew.craft.port.PortEntities;
import com.stardew.craft.block.ModBlocks;
import com.stardew.craft.core.ModDimensions;
import com.stardew.craft.npc.runtime.NpcFriendshipDataManager;
import com.stardew.craft.sewer.KrobusUnsealEffectService;
import com.stardew.craft.entity.npc.StardewNpcEntity;
import com.stardew.craft.network.payload.OpenNpcDialogueScreenPayload;
import com.stardew.craft.network.payload.OpenShopScreenPayload;
import com.stardew.craft.player.PlayerDataEventHandler;
import com.stardew.craft.player.PlayerDataManager;
import com.stardew.craft.player.PlayerStardewData;
import com.stardew.craft.player.PlayerStardewDataAPI;
import com.stardew.craft.quest.QuestManager;
import com.stardew.craft.sewer.SewerStoryFlags;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import com.stardew.craft.port.net.neoforged.neoforge.network.PacketDistributor;

import java.util.Set;
import java.util.Collections;
import java.util.WeakHashMap;
import java.util.ArrayList;
import java.util.List;

@SuppressWarnings("null")
public final class ShadowShopService {
    public static final String SHOP_ID = "ShadowShop";
    private static final String DARK_TALISMAN_QUEST_ID = "28";
    private static final String DARK_TALISMAN_DIALOGUE = "stardewcraft.npc.krobus.dark_talisman";

    // Bound to this live player connection, so a box menu cannot survive move-out as a staffed purchase.
    private static final Set<ServerPlayer> BOX_CUSTOMERS =
            Collections.newSetFromMap(new WeakHashMap<>());

    private ShadowShopService() {
    }

    public static InteractionResult handleKrobusInteraction(ServerPlayer player, StardewNpcEntity krobus) {
        krobus.facePlayerTemporarily(player, 60, () -> openShadowShop(player));
        return InteractionResult.SUCCESS;
    }

    public static boolean tryHandleDarkTalisman(ServerPlayer player, StardewNpcEntity krobus) {
        QuestManager questManager = QuestManager.of(player);
        if (questManager == null || !questManager.hasQuest(DARK_TALISMAN_QUEST_ID)) {
            return false;
        }

        PlayerStardewData data = PlayerDataManager.getPlayerData(player);
        if (data == null || data.hasMailFlag(SewerStoryFlags.KROBUS_UNSEAL)) {
            return false;
        }

        questManager.removeQuest(DARK_TALISMAN_QUEST_ID, player);
        data.addMailFlag(SewerStoryFlags.KROBUS_UNSEAL);
        PlayerDataEventHandler.syncPlayerData(player, data);
        boolean inSewer = KrobusUnsealEffectService.isInSewer(krobus);
        if (inSewer) KrobusUnsealEffectService.armAfterDialogue(player, krobus);
        String line = inSewer ? DARK_TALISMAN_DIALOGUE : DARK_TALISMAN_DIALOGUE + "_elsewhere";

        krobus.facePlayerTemporarily(player, 60, () -> com.stardew.craft.npc.runtime.NpcInteractionService.sendDialogue(player,
            new OpenNpcDialogueScreenPayload("krobus", line, NpcFriendshipDataManager.get(player.serverLevel()).getPointsForNpc(player.getUUID(), "krobus"))));
        return true;
    }

    static boolean canUseBox(ServerPlayer player) {
        var level = player.serverLevel();
        var stand = KrobusCashBoxBlock.STAND;
        return level.dimension() == ModDimensions.STARDEW_VALLEY
                && player.isAlive() && !player.isSpectator() && PortEntities.canInteractWithBlock(player, stand, 0)
                && level.getBlockState(stand).is(ModBlocks.KROBUS_CASH_BOX.get())
                && NpcFriendshipDataManager.get(level).spouseOwner("krobus") != null;
    }

    public static boolean canTrade(ServerPlayer player) {
        if (BOX_CUSTOMERS.contains(player)
                || NpcFriendshipDataManager.get(player.serverLevel()).spouseOwner("krobus") != null) {
            return canUseBox(player);
        }
        return true;
    }

    public static void openShadowShop(ServerPlayer player) {
        openShadowShop(player, false);
    }

    static void openShadowShop(ServerPlayer player, boolean unattended) {
        ShopRegistry.ShopDefinition shop = ShopRegistry.get(SHOP_ID);
        if (shop == null) return;

        if (unattended) BOX_CUSTOMERS.add(player);
        else BOX_CUSTOMERS.remove(player);
        int money = PlayerStardewDataAPI.getMoney(player);
        List<ShopItemEntry> items = ShopRegistry.getFilteredItemsForPlayer(SHOP_ID, shop, player);

        OpenShopScreenPayload payload = new OpenShopScreenPayload(
            SHOP_ID, money, items,
            unattended ? "" : shop.ownerNpcId(),
            unattended ? "stardewcraft.shop.shadowshop.away" : shop.ownerDialogue(),
            new ArrayList<>(shop.acceptedSellTypes())
        );
        PacketDistributor.sendToPlayer(player, payload);
    }
}
