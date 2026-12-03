package com.stardew.craft.communitycenter.reward;

import com.stardew.craft.mail.MailService;
import com.stardew.craft.communitycenter.state.CCStoryFlags;
import com.stardew.craft.communitycenter.state.CommunityCenterOwnership;
import com.stardew.craft.npc.data.NpcDataRegistry;
import com.stardew.craft.npc.runtime.NpcFriendshipDataManager;
import com.stardew.craft.npc.runtime.NpcInteractionService;
import com.stardew.craft.player.PlayerDataManager;
import com.stardew.craft.player.PlayerStardewData;
import com.stardew.craft.time.StardewTimeManager;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

import java.util.UUID;

/**
 * Bulletin Board (area 5) reward — all-village friendship boost.
 * <p>
 * SDV parity (CommunityCenter.cs:744 + LetterViewerMenu.cs:231–242):
 * <ol>
 *   <li>Area complete → schedule mail "ccBulletinThankYou" for next day.</li>
 *   <li>When the player <em>opens</em> the letter → +500 friendship to every
 *       non-datable villager already known to that player; set flag "ccBulletinThankYouReceived" so the
 *       boost only applies once.</li>
 * </ol>
 */
public final class BulletinReward {

    /** SDV: Game1.player.changeFriendship(500, n) */
    public static final int FRIENDSHIP_BOOST = 500;
    private static final String MAIL_THANK_YOU = "ccBulletinThankYou";
    private static final String FLAG_THANK_YOU_RECEIVED = "ccBulletinThankYouReceived";

    private BulletinReward() {}

    /**
     * Called by the dispatcher the moment area 5 is marked complete.
     * SDV: CommunityCenter.cs:744 — addMailForTomorrow("ccBulletinThankYou").
     */
    public static void onAreaComplete(ServerPlayer player) {
        int today = StardewTimeManager.get().getAbsoluteDay();
        for (UUID farmer : CommunityCenterOwnership.farmers(player.getUUID())) {
            var data = PlayerDataManager.get().getOrCreateData(farmer);
            if (hasLetterOrReward(data)) continue;
            var online = player.server.getPlayerList().getPlayer(farmer);
            if (online != null) MailService.addMailForTomorrow(online, MAIL_THANK_YOU, today);
            else data.addMailForTomorrow(MAIL_THANK_YOU, today);
        }
    }

    /** Recover a missing letter for a farmmate joining after completion or loading an old save. */
    public static void recoverLetter(ServerPlayer player, int today) {
        if (hasLetterOrReward(PlayerDataManager.getPlayerData(player))) return;
        for (UUID farmer : CommunityCenterOwnership.farmers(player.getUUID())) {
            var data = PlayerDataManager.get().getData(farmer);
            if (data == null) continue;
            Integer queued = data.queuedMailFlagDay(CCStoryFlags.CC_BULLETIN);
            if (data.hasMailFlag(CCStoryFlags.CC_BULLETIN) || (queued != null && queued < today)) {
                MailService.addMailForTomorrow(player, MAIL_THANK_YOU, today - 1);
                return;
            }
        }
    }

    private static boolean hasLetterOrReward(PlayerStardewData data) {
        return MailService.hasOrWillReceiveMail(data, MAIL_THANK_YOU)
                || data.hasMailFlag(FLAG_THANK_YOU_RECEIVED);
    }

    /**
     * Called by {@link MailService#openNextMail(ServerPlayer)} when the player
     * opens the {@code ccBulletinThankYou} letter.
     * <p>
     * SDV: LetterViewerMenu.cs:231 — ForEachVillager(n => if (!n.datable) changeFriendship(500, n));
     */
    public static void onThankYouLetterOpened(ServerPlayer player, ServerLevel level) {
        PlayerStardewData data = PlayerDataManager.getPlayerData(player);
        // SDV guard: only trigger once per save (ccBulletinThankYouReceived)
        if (data.hasMailFlag(FLAG_THANK_YOU_RECEIVED)) return;

        NpcFriendshipDataManager mgr = NpcFriendshipDataManager.get(level);
        UUID uuid = player.getUUID();

        int boosted = 0;
        int amount = com.stardew.craft.book.BookPowerEffects.applyFriendshipGain(data, FRIENDSHIP_BOOST);
        for (var entry : NpcDataRegistry.capabilities().entrySet()) {
            String npcId = entry.getKey();
            if (entry.getValue().datable()) continue;
            var state = mgr.get(uuid, npcId);
            if (state == null || state.isDivorced()
                    || (state.firstMetDayKey() == Integer.MAX_VALUE && state.points() == 0)) continue;
            if ("dwarf".equals(npcId) && !com.stardew.craft.shop.DwarfService.canUnderstandDwarves(player)) continue;
            int gain = state.isMarried() ? (int) (amount * .66F) : amount;
            state.addPoints(gain, NpcInteractionService.getMaxFriendshipPointsFor(npcId, state));
            boosted++;
        }
        mgr.setDirty();

        data.addMailFlag(FLAG_THANK_YOU_RECEIVED);
        PlayerDataManager.get().setDirty();

        com.stardew.craft.StardewCraft.LOGGER.info(
            "[CC-REWARD] Bulletin thank-you opened by {}: +{} friendship to {} non-datable villagers",
            player.getName().getString(), FRIENDSHIP_BOOST, boosted);
    }

    public static boolean isBulletinThankYouMail(String mailId) {
        return MAIL_THANK_YOU.equals(mailId);
    }
}
