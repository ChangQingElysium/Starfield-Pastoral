package com.stardew.craft.npc.runtime;

import com.stardew.craft.block.decor.MarniePortraitBlock;
import com.stardew.craft.cutscene.network.CutsceneAnchorPayload;
import com.stardew.craft.cutscene.server.EventSeenData;
import com.stardew.craft.item.ModItems;
import com.stardew.craft.player.PlayerDataManager;
import net.minecraft.server.level.ServerPlayer;
import com.stardew.craft.port.net.neoforged.neoforge.network.PacketDistributor;

public final class LeahPaintingLesson {
    public static final String EVENT = "leah_forest_painting";
    public static final String PORTRAIT = "leah_lesson_portrait";
    private static final String RECEIVED = "stardewcraft:leah_first_painting_received";

    private LeahPaintingLesson() {}

    public static void choose(ServerPlayer player, int style) {
        if (style < 0 || style > 2) return;
        var level = player.serverLevel();
        var seen = EventSeenData.get(level);
        seen.addWorldState("m_painting" + style);
        int displayed = MarniePortraitBlock.selected(seen);
        MarniePortraitBlock.install(level, displayed);
        PacketDistributor.sendToPlayer(player, new CutsceneAnchorPayload(PORTRAIT, displayed, 0, 0));
    }

    public static void prize(ServerPlayer player, boolean skipped) {
        var data = PlayerDataManager.getPlayerData(player);
        if (data.hasMailFlag(RECEIVED)) return;
        if (!skipped || !player.getInventory().contains(ModItems.FIRST_PAINTING.toStack())) {
            NpcGiftReturns.deliver(player, ModItems.FIRST_PAINTING.getId());
        }
        data.addMailFlag(RECEIVED);
    }
}
