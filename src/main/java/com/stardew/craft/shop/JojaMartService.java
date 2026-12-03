package com.stardew.craft.shop;

import com.stardew.craft.entity.npc.StardewNpcEntity;
import com.stardew.craft.network.payload.OpenShopScreenPayload;
import com.stardew.craft.player.PlayerStardewDataAPI;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import com.stardew.craft.port.net.neoforged.neoforge.network.PacketDistributor;

import java.util.ArrayList;
import java.util.List;

/**
 * Joja 超市商店 — 右键女收银员（joja_cashier）打开 SDV Shops.json "Joja" 商店界面。
 * 1.25x 非会员溢价在 {@link ShopRegistry#getFilteredItemsForPlayer} 内应用。

 */
@SuppressWarnings("null")
public final class JojaMartService {

    // The register occupies x=105, z=-23..-21. The checkout aisle runs along its east face.
    private static final ShopCounterFront CUSTOMERS = new ShopCounterFront(106, 44, -23, 108, 46, -21);

    private JojaMartService() {}

    public static InteractionResult handleJojaInteraction(ServerPlayer player, StardewNpcEntity cashier) {
        if (com.stardew.craft.communitycenter.state.CommunityCenterOwnership.hasReopened(player)) return InteractionResult.PASS;
        if (!CUSTOMERS.contains(player)) {
            com.stardew.craft.network.ObjectDialogueService.show(player, "stardewcraft.shop.jojamart.dialogue");
            return InteractionResult.SUCCESS;
        }
        cashier.facePlayerTemporarily(player, 20, null);

        ShopRegistry.ShopDefinition shop = ShopRegistry.get("JojaMart");
        if (shop == null) return InteractionResult.PASS;

        int money = PlayerStardewDataAPI.getMoney(player);
        List<ShopItemEntry> items = ShopRegistry.getFilteredItemsForPlayer("JojaMart", shop, player);

        // SDV parity: Joja 超市的 ShopMenu Owners = "AnyOrNone"（Portrait: ""、Dialogues: []），
        // 界面无 NPC 头像、无问候对话 —— 故意传空字符串。
        OpenShopScreenPayload payload = new OpenShopScreenPayload(
            "JojaMart", money, items,
            "", "",
            new ArrayList<>(shop.acceptedSellTypes())
        );
        PacketDistributor.sendToPlayer(player, payload);
        return InteractionResult.SUCCESS;
    }
}
