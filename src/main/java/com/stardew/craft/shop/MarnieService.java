package com.stardew.craft.shop;

import com.stardew.craft.animal.runtime.LivestockShop;
import com.stardew.craft.entity.npc.StardewNpcEntity;
import com.stardew.craft.farm.FarmInstanceRegistry;
import com.stardew.craft.mail.MailService;
import com.stardew.craft.player.PlayerDataManager;
import com.stardew.craft.player.SkillType;
import com.stardew.craft.time.StardewTimeManager;
import com.stardew.craft.network.payload.OpenShopScreenPayload;
import com.stardew.craft.network.payload.OpenMarnieMenuPayload;
import com.stardew.craft.player.PlayerStardewDataAPI;
import com.stardew.craft.network.payload.OpenMarnieMenuPayload.Access;
import com.stardew.craft.network.payload.OpenObjectDialoguePayload;
import com.stardew.craft.book.BookDefinition;
import com.stardew.craft.book.BookService;
import com.stardew.craft.core.ModDimensions;
import com.stardew.craft.gingerisland.ResortVisitors;
import com.stardew.craft.interior.InteriorRegionRegistry;
import com.stardew.craft.npc.runtime.NpcSpawnManager;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import com.stardew.craft.port.net.neoforged.neoforge.network.PacketDistributor;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Server-side handler for Marnie's animal shop interactions.
 * SDV parity: Marnie shows a question dialog with "Supplies" / "Purchase Animals" / "Leave".
 * - Supplies → opens the "AnimalShop" item shop (hay, milk pail, shears, etc.)
 * - Purchase Animals → opens the animal purchase screen
 */
@SuppressWarnings("null")
public final class MarnieService {
    private record CounterMenu(long expires, Access access) {}
    private static final java.util.Map<ServerPlayer, CounterMenu> OPEN_MENUS = new java.util.WeakHashMap<>();

    // Counter area: player must be inside this AABB to trigger shop.
    // Coordinates from user: (-90,36,22) to (-85,34,25)
    private static final int COUNTER_MIN_X = -90;
    private static final int COUNTER_MAX_X = -85;
    private static final int COUNTER_MIN_Y = 34;
    private static final int COUNTER_MAX_Y = 36;
    private static final int COUNTER_MIN_Z = 22;
    private static final int COUNTER_MAX_Z = 25;

    private MarnieService() {}

    /** Farmer.AddMissedMailAndRecipes sends tomorrow's notice to the qualifying farmer's team. */
    public static void scheduleAutoGrabberNotice(ServerPlayer player) {
        scheduleAutoGrabberNotice(player.server, player.getUUID());
    }

    public static void scheduleAutoGrabberNotice(MinecraftServer server, UUID farmer) {
        String notice = "marnieAutoGrabber";
        var sender = PlayerDataManager.getPlayerData(farmer);
        if (sender.getRawSkillLevel(SkillType.FARMING) < 10 || MailService.hasOrWillReceiveMail(sender, notice)) return;
        var farm = FarmInstanceRegistry.get(server).getFarmForPlayer(farmer);
        var recipients = farm == null ? List.of(farmer) : farm.getAllFarmers();
        int today = StardewTimeManager.get().getAbsoluteDay();
        for (var id : recipients) {
            var data = PlayerDataManager.getPlayerData(id);
            if (MailService.hasOrWillReceiveMail(data, notice)) continue;
            var recipient = server.getPlayerList().getPlayer(id);
            if (recipient == null) data.addMailForTomorrow(notice, today);
            else MailService.addMailForTomorrow(recipient, notice, today);
        }
    }

    private static final ShopCounterFront CUSTOMER_AREA = new ShopCounterFront(COUNTER_MIN_X, COUNTER_MIN_Y,
            COUNTER_MIN_Z, COUNTER_MAX_X, COUNTER_MAX_Y, COUNTER_MAX_Z);

    public static boolean isPlayerAtCounter(ServerPlayer player) {
        return CUSTOMER_AREA.contains(player);
    }

    public static boolean tendingCounter(StardewNpcEntity marnie) {
        var pos = marnie.blockPosition();
        return pos.getY() == 34 && pos.getZ() == 21 && (pos.getX() == -87 || pos.getX() == -88);
    }

    static boolean inRanch(StardewNpcEntity marnie) {
        return marnie != null && "marnie_ranch".equals(InteriorRegionRegistry.fixedInteriorIdAt(marnie.blockPosition()));
    }

    public static boolean useCounter(ServerPlayer player, BlockPos pos) {
        if (!isPlayerAtCounter(player)) return false;
        if (ShopMoneyBoxBlock.isRanchBox(player.serverLevel(), pos)) pos = pos.below();
        if (pos.getY() != 34 || pos.getZ() != 22
                || pos.getX() < -89 || pos.getX() > -86
                || !player.level().getBlockState(pos).is(com.stardew.craft.block.ModBlocks.SPRUCE_COUNTER.get())) return false;
        var level = player.serverLevel();
        var marnie = NpcSpawnManager.getTrackedNpc(level, "marnie");
        if (marnie != null && tendingCounter(marnie)) {
            handleMarnieInteraction(player, marnie);
            return true;
        }
        boolean inRanch = inRanch(marnie);
        if (!inRanch && ResortVisitors.visitingToday(level, "marnie")) {
            openMenu(player, Access.MONEY_BOX);
        } else if (BookService.hasRead(player, BookDefinition.byRegistryName("book_animal_catalogue"))) {
            openMenu(player, Access.CATALOGUE);
        } else if (!inRanch && StardewTimeManager.get().getCurrentDay() % 7 == 2) {
            PacketDistributor.sendToPlayer(player, new OpenObjectDialoguePayload(
                    Component.translatable("stardewcraft.npc.marnie.counter.absent")));
        } else {
            return false;
        }
        return true;
    }

    /**
     * Step 1: Send the question dialog to the client.
     */
    public static InteractionResult handleMarnieInteraction(ServerPlayer player, StardewNpcEntity marnie) {
        marnie.setYRot(0f);
        marnie.setYHeadRot(0f);

        openMenu(player, Access.STAFFED);
        return InteractionResult.SUCCESS;
    }

    private static void openMenu(ServerPlayer player, Access access) {
        OPEN_MENUS.put(player, new CounterMenu(player.server.getTickCount() + 6000L, access));
        PacketDistributor.sendToPlayer(player, new OpenMarnieMenuPayload(com.stardew.craft.pet.PetManagement.unlocked(player), access));
    }

    /**
     * Step 2: Handle the player's choice from the question dialog.
     * Called from MarnieMenuChoicePayload.
     */
    public static void handleChoice(ServerPlayer player, int choice) {
        var menu = OPEN_MENUS.remove(player);
        if (menu == null || menu.expires() < player.server.getTickCount() || !isPlayerAtCounter(player)) return;
        if (menu.access() == Access.MONEY_BOX && choice != 0) return;
        switch (choice) {
            case 0 -> openSupplies(player, menu.access() != Access.MONEY_BOX);
            case 1 -> openAnimalPurchase(player);
            case 3 -> {
                if (com.stardew.craft.pet.PetManagement.unlocked(player)) {
                    com.stardew.craft.pet.PetManagement.openShop(player);
                }
            }
            // 2 = Leave, do nothing
        }
    }

    private static void openSupplies(ServerPlayer player, boolean showOwner) {
        ShopRegistry.ShopDefinition shop = ShopRegistry.get("AnimalShop");
        if (shop == null) return;

        int money = PlayerStardewDataAPI.getMoney(player);
        List<ShopItemEntry> items = ShopRegistry.getFilteredItemsForPlayer("AnimalShop", shop, player);

        String dialogue = shop.ownerDialogue();
        if (showOwner && "stardewcraft.shop.animalshop.dialogue".equals(dialogue)
                && player.getRandom().nextDouble() < .0001) {
            dialogue = "stardewcraft.shop.animalshop.dialogue.rare";
        }
        OpenShopScreenPayload payload = new OpenShopScreenPayload(
            "AnimalShop", money, items,
            showOwner ? shop.ownerNpcId() : "", showOwner ? dialogue : "",
            new ArrayList<>(shop.acceptedSellTypes())
        );
        PacketDistributor.sendToPlayer(player, payload);
    }

    private static void openAnimalPurchase(ServerPlayer player) {
        LivestockShop.openForPlayer(player);
    }
}
