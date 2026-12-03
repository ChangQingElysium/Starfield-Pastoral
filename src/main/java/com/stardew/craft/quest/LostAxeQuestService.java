package com.stardew.craft.quest;

import com.stardew.craft.StardewCraft;
import com.stardew.craft.core.ModDimensions;
import com.stardew.craft.item.ModItems;
import com.stardew.craft.network.ItemPickupHudPacket;
import com.stardew.craft.player.PlayerDataEventHandler;
import com.stardew.craft.player.PlayerDataManager;
import com.stardew.craft.player.PlayerStardewData;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import com.stardew.craft.port.net.neoforged.fml.common.EventBusSubscriber;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;

/** World pickup for vanilla story quest #100, Robin's Lost Axe. */
@EventBusSubscriber(modid = StardewCraft.MODID)
public final class LostAxeQuestService {
    public static final String QUEST_ID = "100";
    public static final String PICKED_UP_FLAG = "foundRobinAxe";
    public static final BlockPos AXE_POS = new BlockPos(-81, 64, 120);

    private LostAxeQuestService() {
    }

    @SubscribeEvent
    public static void onRightClickBlock(PlayerInteractEvent.RightClickBlock event) {
        if (!(event.getEntity() instanceof ServerPlayer player)
                || event.getHand() != InteractionHand.MAIN_HAND
                || !ModDimensions.STARDEW_VALLEY.equals(player.level().dimension())
                || !isAxeSurface(event.getPos())
                || !canPickUp(player)) {
            return;
        }

        ItemStack axe = new ItemStack(ModItems.LOST_AXE.get());
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.SUCCESS);
        if (!player.getInventory().add(axe.copy())) {
            player.displayClientMessage(net.minecraft.network.chat.Component.translatable("stardewcraft.snail.inventory_full"), true);
            return;
        }

        PlayerStardewData data = PlayerDataManager.getPlayerData(player);
        data.addMailFlag(PICKED_UP_FLAG);
        PlayerDataEventHandler.syncPlayerData(player, data);
        ItemPickupHudPacket.sendTo(player, axe, 1, false);
        StardewQuestEvents.fireItemReceived(player, "stardewcraft:lost_axe", 1);
    }

    public static boolean canPickUp(ServerPlayer player) {
        PlayerStardewData data = PlayerDataManager.getPlayerData(player);
        QuestManager quests = data.getQuestManager();
        return quests.hasQuest(QUEST_ID)
                && !quests.isQuestCompleted(QUEST_ID)
                && !data.hasMailFlag(PICKED_UP_FLAG)
                && player.getInventory().countItem(ModItems.LOST_AXE.get()) == 0;
    }

    private static boolean isAxeSurface(BlockPos clicked) {
        return AXE_POS.equals(clicked) || AXE_POS.below().equals(clicked);
    }
}
