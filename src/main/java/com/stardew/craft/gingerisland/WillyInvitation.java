package com.stardew.craft.gingerisland;

import com.stardew.craft.api.v1.farm.StardewFarmPersistentData;
import com.stardew.craft.communitycenter.state.CCStoryFlags;
import com.stardew.craft.farm.FarmInstanceRegistry;
import com.stardew.craft.mail.MailService;
import com.stardew.craft.player.PlayerDataManager;
import com.stardew.craft.player.PlayerStardewData;
import com.stardew.craft.time.StardewTimeManager;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import java.util.UUID;

/** The route unlock belongs to the completing farm; opening the actual letter is personal. */
public final class WillyInvitation {
    public static final String LETTER = "willyBackRoomInvitation";
    private static final String RECORDED = "willyBoatCompletionAssigned";
    private static final StardewFarmPersistentData.Key KEY = StardewFarmPersistentData.register(
            ResourceLocation.fromNamespaceAndPath("stardewcraft", "willy_invitation"), 1);

    private WillyInvitation() {}

    private static UUID memberKey(MinecraftServer server, UUID player) {
        var registry = FarmInstanceRegistry.get(server);
        var farm = registry.getFarmForPlayer(player);
        return farm != null && farm.isFarmer(player) ? registry.getRegistryKey(farm) : null;
    }

    public static void onRouteCompleted(ServerPlayer player) {
        onRouteCompleted(player.server, player.getUUID());
    }

    public static void onRouteCompleted(MinecraftServer server, UUID farmer) {
        record(server, farmer, PlayerDataManager.get().getOrCreateData(farmer),
                StardewTimeManager.get().getAbsoluteDay() + 1);
    }

    private static void record(MinecraftServer server, UUID player, PlayerStardewData data, int firstMorning) {
        UUID owner = memberKey(server, player);
        if (owner == null) return;
        if (StardewFarmPersistentData.read(server, owner, KEY).isEmpty()) {
            CompoundTag tag = new CompoundTag();
            tag.putInt("FirstMorning", firstMorning);
            StardewFarmPersistentData.write(server, owner, KEY, tag);
        }
        data.addMailFlag(RECORDED);
    }

    /** Old worlds only stored a personal completion flag. Attribute it once at a day boundary. */
    public static void recoverOldCompletionsAtDawn(MinecraftServer server, int today) {
        PlayerDataManager.get().getAllPlayerData().forEach((player, data) -> {
            if (!data.hasMailFlag(RECORDED) && (data.hasMailFlag(CCStoryFlags.CC_IS_COMPLETE)
                    || data.isQueuedMailFlagDue(CCStoryFlags.CC_IS_COMPLETE, today)
                    || CCStoryFlags.finishedJojaRoute(data)))
                record(server, player, data, today);
        });
    }

    private static boolean due(ServerPlayer player, int today) {
        UUID owner = memberKey(player.server, player.getUUID());
        return owner != null && StardewFarmPersistentData.read(player.server, owner, KEY)
                .map(value -> today >= value.payload().getInt("FirstMorning")).orElse(false);
    }

    public static void deliverIfDue(ServerPlayer player, int today) {
        var data = PlayerDataManager.getPlayerData(player);
        // An already-delivered invitation proves an old world's first morning has passed.
        if (!data.hasMailFlag(RECORDED)
                && (data.hasMailFlag(CCStoryFlags.CC_IS_COMPLETE) || CCStoryFlags.finishedJojaRoute(data))
                && (data.hasMailFlag(LETTER) || data.getMailbox().contains(LETTER)))
            record(player.server, player.getUUID(), data, today);
        if (!MailService.hasOrWillReceiveMail(player, LETTER) && due(player, today))
            MailService.addMail(player, LETTER);
    }

    static boolean canEnter(ServerPlayer player) {
        return PlayerDataManager.getPlayerData(player).hasMailFlag(LETTER)
                && due(player, StardewTimeManager.get().getAbsoluteDay());
    }

    static void unlockForCommand(ServerPlayer player) {
        int today = StardewTimeManager.get().getAbsoluteDay();
        UUID owner = memberKey(player.server, player.getUUID());
        if (owner == null) return;
        var data = PlayerDataManager.getPlayerData(player);
        if (!due(player, today)) {
            var tag = new CompoundTag();
            tag.putInt("FirstMorning", today);
            StardewFarmPersistentData.write(player.server, owner, KEY, tag);
        }
        data.addMailFlag(RECORDED);
        data.addMailFlag(LETTER);
    }
}
