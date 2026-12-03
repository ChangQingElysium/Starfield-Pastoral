package com.stardew.craft.npc.runtime;

import com.stardew.craft.blockentity.FridgeBlockEntity;
import com.stardew.craft.core.ModDimensions;
import com.stardew.craft.cutscene.server.EventSeenData;
import com.stardew.craft.farm.FarmInstanceRegistry;
import com.stardew.craft.farm.SpouseResidence;
import com.stardew.craft.mail.MailService;
import com.stardew.craft.player.PlayerDataManager;
import com.stardew.craft.time.StardewTimeManager;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.items.ItemHandlerHelper;
import net.neoforged.neoforge.items.wrapper.InvWrapper;

/** Farm/3912125, the six DayStarted mail triggers and FarmHouse/3912132. */
public final class ElliottReadingTour {
    public static final String EVENT = "elliott_reading_tour";

    private ElliottReadingTour() {}

    public static void depart(ServerPlayer spouse) {
        var level = spouse.serverLevel();
        if (EventSeenData.get(level).hasSeen(spouse.getUUID(), EVENT)) return;
        var topics = NpcDialogueEventData.get(spouse.server);
        topics.activate(spouse.getUUID(), "ElliottGone1", 0);
        topics.activate(spouse.getUUID(), "elliottGone", 6);
        int today = StardewTimeManager.get().getAbsoluteDay();
        var runtime = NpcRuntimeDataManager.get(level);
        runtime.getOrCreate("elliott").setAwayDays(today + 1, today + 6);
        runtime.setDirty();
    }

    public static void deliverMorningLetter(ServerPlayer player) {
        var seen = EventSeenData.get(player.serverLevel());
        if (!seen.hasSeen(player.getUUID(), "3912125")) return;
        var mail = PlayerDataManager.getPlayerData(player);
        var topics = NpcDialogueEventData.get(player.server);
        for (int n = 1; n <= 6; n++) {
            String stage = Integer.toString(3912125 + n);
            if (seen.hasSeen(player.getUUID(), stage)) continue;
            if (n > 1 && !mail.hasMailFlag("elliottLetter" + (n - 1)) || topics.isActive(player.getUUID(), "ElliottGone" + n)) return;
            String id = "elliottLetter" + n;
            MailService.addMail(player, id);
            if (mail.hasMailFlag(id) || mail.getMailbox().contains(id)) seen.markSeen(player.getUUID(), stage);
            return;
        }
    }

    public static void openedLetter(ServerPlayer player, String letter) {
        if (!letter.matches("elliottLetter[1-6]")) return;
        int n = letter.charAt(letter.length() - 1) - '0';
        NpcDialogueEventData.get(player.server).activate(player.getUUID(), "ElliottGone" + (n + 1), 0);
        if (n != 2) return;
        var valley = player.server.getLevel(ModDimensions.STARDEW_VALLEY);
        var farm = FarmInstanceRegistry.get(player.server).getFarmForPlayer(player.getUUID());
        var home = valley == null ? null : SpouseResidence.ofResident(valley, farm, player.getUUID());
        if (home == null) return;
        // Authored kitchen refrigerator, relative to this resident's main house or cabin.
        if (valley.getBlockEntity(home.position(6, 1, 1)) instanceof FridgeBlockEntity fridge) {
            var cakes = BuiltInRegistries.ITEM.get(ResourceLocation.fromNamespaceAndPath("stardewcraft", "crab_cakes"));
            ItemHandlerHelper.insertItemStacked(new InvWrapper(fridge), cakes.getDefaultInstance(), false);
        }
    }
}
