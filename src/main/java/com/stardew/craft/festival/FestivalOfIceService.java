package com.stardew.craft.festival;

import com.stardew.craft.port.PortItemStacks;
import com.stardew.craft.server.ServerScopedState;
import com.stardew.craft.core.ModDimensions;
import com.stardew.craft.cutscene.server.ServerCutsceneTracker;
import com.stardew.craft.item.ModItems;
import com.stardew.craft.item.tool.FishingRodItem;
import com.stardew.craft.network.payload.FestivalMusicStatePayload;
import com.stardew.craft.network.payload.IceFishingCutsceneStatePayload;
import com.stardew.craft.network.payload.IceFishingHudStatePayload;
import com.stardew.craft.network.payload.OpenFestivalConfirmPayload;
import com.stardew.craft.player.PlayerDataEventHandler;
import com.stardew.craft.player.PlayerStardewDataAPI;
import com.stardew.craft.player.PlayerDisplayName;
import com.stardew.craft.sound.ModSounds;
import com.stardew.craft.time.StardewTimeManager;
import com.stardew.craft.warp.ModTeleport;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import com.stardew.craft.festival.IceFishingRound.Phase;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundSource;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import com.stardew.craft.port.net.neoforged.neoforge.network.PacketDistributor;

import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static com.stardew.craft.npc.NpcIds.canonical;

public final class FestivalOfIceService {
    public static final String FESTIVAL_ID = "winter8";
    private static final String TEMPORARY_ROD_OWNER = "winter8_ice_fishing";
    public static final String TRAVELING_MERCHANT_TARGET_ID = "festival_of_ice_traveling_merchant";

    private static final String OVERLAY_ID = "Forest-IceFestival";
    private static final String MAIN_EVENT_CUTSCENE_ID = "festival_of_ice_main_event";
    private static final String END_CUTSCENE_ID = "festival_of_ice_award";
    private static final String ICE_FISHING_SCOREBOARD_OBJECTIVE = "sdvIceFish";
    private static final String ICE_FESTIVAL_WIN_FLAG = "Ice Festival";

    private static final String TAG_PARTICIPATING = "stardewcraft_festival_of_ice_participating";
    private static final String TAG_MUSIC_SYNCED = "stardewcraft_festival_of_ice_music_synced";

    private static final float SOUTH_YAW = 0.0F;

    // Clear arrival space inside the shipped festival venue, independent of the approach direction.
    private static final Vec3 SAFE_ENTRY_RETURN = new Vec3(-115.5D, 64.0D, 40.5D);
    private static final AABB ENTRY_EXIT_BOUNDS = inclusiveBox(new BlockPos(-187, 95, 13), new BlockPos(-61, 61, 82)).expandTowards(0.0D, -1.0D, 0.0D);
    static final BlockPos TRAVELING_MERCHANT_INTERACTION_POS = new BlockPos(-128, 65, 54);
    private static final BlockPos PLAYER_CONTEST_POS = new BlockPos(-110, 64, 57);
    // 原版 Event.caughtFish (winter8)：仅 who.TilePoint.X < 79 且 Y < 43 的鱼计分。
    // 原版主事件把所有参赛者 warp 到 tile (71,35)，对应本项目 PLAYER_CONTEST_POS(-110,57)，按 1:1 换算：
    // tile X<79 -> blockX < -110+(79-71) = -102；tile Y<43 -> blockZ < 57+(43-35) = 65。
    private static final int ICE_FISHING_SCORE_MAX_X_EXCLUSIVE = PLAYER_CONTEST_POS.getX() + (79 - 71);
    private static final int ICE_FISHING_SCORE_MAX_Z_EXCLUSIVE = PLAYER_CONTEST_POS.getZ() + (43 - 35);
    private static final AABB TEMP_ROD_CLEANUP_BOUNDS = AABB.ofSize(
        new Vec3(-110.0D, 64.0D, 57.0D), 48.0D, 10.0D, 48.0D);

    private static final ActiveFestivalConfirmState CONFIRM_STATE = new ActiveFestivalConfirmState(FestivalOfIceService::onPlayerConfirmed);
    private static final Set<UUID> EXIT_VOTES = CONFIRM_STATE.votes(OpenFestivalConfirmPayload.Action.EXIT);
    private static final Set<UUID> EXIT_VOTE_PARTICIPANTS = CONFIRM_STATE.voteParticipants(OpenFestivalConfirmPayload.Action.EXIT);
    private static final Set<UUID> START_VOTES = CONFIRM_STATE.votes(OpenFestivalConfirmPayload.Action.FESTIVAL_OF_ICE_START);
    private static final Set<UUID> START_VOTE_PARTICIPANTS = CONFIRM_STATE.voteParticipants(OpenFestivalConfirmPayload.Action.FESTIVAL_OF_ICE_START);
    private static final Set<UUID> LEWIS_DIALOGUE_SEEN = ServerScopedState.track("FestivalOfIceService.LEWIS_DIALOGUE_SEEN", new LinkedHashSet<>());
    private static final Set<UUID> DEBUG_PRIZE_CLAIMS = ServerScopedState.track("FestivalOfIceService.DEBUG_PRIZE_CLAIMS", new LinkedHashSet<>());
    private static final String STASH = "stardewcraft_ice_fishing_stash";
    private static final String PENDING_PRIZE = "stardewcraft_ice_fishing_prize_year";
    private static final ResourceLocation PRIZE_ID = new ResourceLocation("stardewcraft", "ice_fishing");
    private static final Map<UUID, Vec3> LAST_OUTSIDE_ENTRY = ServerScopedState.track("FestivalOfIceService.LAST_OUTSIDE_ENTRY", new LinkedHashMap<>());
    private static final Map<UUID, Vec3> LAST_INSIDE_ENTRY = ServerScopedState.track("FestivalOfIceService.LAST_INSIDE_ENTRY", new LinkedHashMap<>());

    private static boolean debugRequested;
    private static IceFishingRound round = new IceFishingRound();
    private static FestivalSessionState boundSession;
    private static ServerLevel cleanedInactiveLevel;
    private static int iceFishingHudSyncTicks;

    static {
        // Same state a fresh server process starts with; memory only, the world is already gone.
        com.stardew.craft.server.ServerScopedState.onStop("FestivalOfIceService.session", () -> {
            clearFestivalState();
            cleanedInactiveLevel = null;
        });
    }

    private FestivalOfIceService() {
    }

    public static void tick(ServerLevel level) {
        if (level == null) {
            return;
        }
        if (!isActiveFestivalOfIceDay() && !FestivalService.isDebugActiveFestival(FESTIVAL_ID) && !debugRequested) {
            if (cleanedInactiveLevel != level) {
                clearRuntimeState(level);
                cleanedInactiveLevel = level;
            }
            return;
        }
        cleanedInactiveLevel = null;
        bindRound(level);
        if (boundSession != null && boundSession.phase() == FestivalSessionPhase.MAIN_EVENT
            && boundSession.iceFishing() == null && !onlineParticipants(level).isEmpty()) {
            finishFestival(level);
            return;
        }
        syncFestivalInteractions(level);
        tickIceFishingContest(level);
        syncParticipantMusic(level);
        for (ServerPlayer player : level.players()) {
            tickPlayer(level, player);
        }
        advanceCompletedCutscene(level);
    }

    public static void startDebugFestival(ServerLevel level) {
        if (level == null) {
            return;
        }
        clearFestivalState();
        FestivalService.setDebugActiveFestival(FESTIVAL_ID);

        debugRequested = true;
        CONFIRM_STATE.clearAll();
        for (ServerPlayer player : level.players()) {
            player.getPersistentData().putBoolean(TAG_PARTICIPATING, true);
            syncFestivalMusic(player, FestivalMusicStatePayload.CHRISTMAS_THEME);
            player.getPersistentData().putBoolean(TAG_MUSIC_SYNCED, true);
        }
        syncFestivalInteractions(level);
        FestivalOfIceNpcService.requestDebugStart(level);
    }

    public static void restoreDebugFestival(ServerLevel level) {
        FestivalService.clearDebugActiveFestival(FESTIVAL_ID);
        if (level != null) {
            for (ServerPlayer player : level.players()) {
                returnContestEquipment(player);
                player.getPersistentData().putBoolean(TAG_PARTICIPATING, false);
                clearClientStateIfNeeded(player);
            }
            removeFestivalInteractions(level);
            removeDroppedTemporaryFishingRods(level);
            clearIceFishingScoreboard(level);
            restoreNpcs(level);
        }
        clearFestivalState();
    }

    public static void onMapOverlayApplied(ServerLevel level) {
        syncFestivalInteractions(level);
    }

    public static void requestDebugNpcs(ServerLevel level) {
        debugRequested = true;
        FestivalOfIceNpcService.requestDebugStart(level);
    }

    public static void restoreNpcs(ServerLevel level) {
        debugRequested = false;
        FestivalOfIceNpcService.restore(level);
    }

    public static String debugNpcStatus(ServerLevel level) {
        return FestivalOfIceNpcService.debugStatus(level);
    }

    public static boolean controlsNpc(String npcId) {
        return FestivalOfIceNpcService.controlsNpc(npcId);
    }

    public static boolean isParticipant(ServerPlayer player) {
        return FestivalService.isVenueParticipant(player, FESTIVAL_ID, TAG_PARTICIPATING);
    }

    public static void onPlayerLogin(ServerPlayer player) {
        if (player == null || !(player.level() instanceof ServerLevel level)) {
            return;
        }
        if (isParticipant(player)) {
            bindRound(level);
            if (boundSession != null && round.phase == Phase.AWARD_CUTSCENE
                && round.winners.containsKey(player.getUUID()) && !boundSession.hasRewardClaim(PRIZE_ID, player.getUUID())) {
                player.getPersistentData().putInt(PENDING_PRIZE, boundSession.year());
            }
        }
        if (!isFishingContestActive(player)) returnContestEquipment(player);
        if (!isParticipant(player) || round.phase != Phase.AWARD_CUTSCENE || !round.winners.containsKey(player.getUUID())) {
            deliverPendingPrize(player);
        }
        if (!isActiveFestivalOfIceDay() && !FestivalService.isDebugActiveFestival(FESTIVAL_ID)) {
            clearClientStateIfNeeded(player);
            return;
        }
        if (isParticipant(player)) {
            player.getPersistentData().putBoolean(TAG_PARTICIPATING, true);

            syncFestivalMusic(player, currentFestivalMusicTrack());
            player.getPersistentData().putBoolean(TAG_MUSIC_SYNCED, true);
            if (isFishingContestActive(player)) {
                equipContestRod(player);
            }
            syncIceFishingHud(player, isFishingContestActive(player));
            if (FestivalCutsceneBarrier.needsPlayback(player.getUUID(), round.cast, round.done)) {
                if (round.phase == Phase.INTRO_CUTSCENE) {
                    ActiveFestivalHandlers.startCutsceneOrRecover(player, MAIN_EVENT_CUTSCENE_ID);
                } else if (round.phase == Phase.AWARD_CUTSCENE) {
                    sendCutsceneState(player);
                    ActiveFestivalHandlers.startCutsceneOrRecover(player, END_CUTSCENE_ID);
                }
            }
            return;
        }
        clearClientStateIfNeeded(player);
    }

    public static void onPlayerLogout(ServerPlayer player) {
        if (player == null) {
            return;
        }
        CONFIRM_STATE.clearPlayer(player.getUUID());
        if (!EXIT_VOTE_PARTICIPANTS.isEmpty()) {
            checkExitVote(player.serverLevel());
        }
        if (!START_VOTE_PARTICIPANTS.isEmpty()) {
            checkStartVote(player.serverLevel());
        }
    }

    public static void markFestivalDialogueSeen(ServerPlayer player, String npcId) {
        if (player != null && "lewis".equals(canonical(npcId))) {
            LEWIS_DIALOGUE_SEEN.add(player.getUUID());
        }
    }

    public static String resolveDialogueKey(ServerPlayer player, String npcId) {
        return FestivalOfIceNpcService.resolveDialogueKey(player, npcId);
    }

    public static void onPlayerConfirmed(ServerPlayer player, OpenFestivalConfirmPayload.Action action, boolean confirmed) {
        if (player == null || action == null) {
            return;
        }
        if (action == OpenFestivalConfirmPayload.Action.ENTER) {
            if (confirmed) {
                enterFestival(player);
            }
            return;
        }
        if (action == OpenFestivalConfirmPayload.Action.FESTIVAL_OF_ICE_START) {
            if (confirmed) {
                castStartVote(player);
            } else {
                START_VOTES.remove(player.getUUID());
            }
            return;
        }
        if (action != OpenFestivalConfirmPayload.Action.EXIT) {
            return;
        }

        if (!isParticipant(player)) {
            return;
        }
        if (confirmed) {
            castExitVote(player);
        } else {
            EXIT_VOTES.remove(player.getUUID());
        }
    }

    public static boolean tryOpenPierreFestivalShop(ServerPlayer player) {
        return false;
    }

    public static boolean openTravelingMerchantShop(ServerPlayer player) {
        return ActiveFestivalShop.ICE.open(player);
    }

    public static boolean ownsForestArrival() {
        return FestivalService.isDebugActiveFestival(FESTIVAL_ID) || FestivalService.getActiveFestivalToday()
                .filter(f -> FESTIVAL_ID.equals(f.id()) && FestivalService.currentTimeOfDay() >= f.startTime()
                        && FestivalService.currentTimeOfDay() < f.endTime()).isPresent();
    }

    public static boolean isFishingHole(BlockPos pos) {
        return IceFestivalForest.current().isHole(pos);
    }

    static int elapsedFishingTicks() {
        return IceFishingRound.DURATION_TICKS - round.remainingTicks;
    }

    static boolean fishingNow() {
        return round.phase == Phase.FISHING;
    }

    private static void moveToContestStation(ServerPlayer player, ServerLevel level) {
        int slot = new java.util.ArrayList<>(round.scores.keySet()).indexOf(player.getUUID());
        Vec3 p = IceFestivalForest.current().farmer(slot);
        ModTeleport.to(player, level, p.x, p.y, p.z, 180.0F, 0.0F);
    }

    public static boolean isMainEventActive() {
        return round.phase != Phase.FREE;
    }

    public static boolean tryStartMainEvent(ServerPlayer player) {
        if (player == null || !isParticipant(player) || round.phase != Phase.FREE
            || !LEWIS_DIALOGUE_SEEN.contains(player.getUUID())) {
            return false;
        }
        if (START_VOTES.contains(player.getUUID())) {
            List<ServerPlayer> voters = onlineVoteParticipants(player.serverLevel(), START_VOTE_PARTICIPANTS);
            int voteCount = voteCount(voters, START_VOTES);
            player.displayClientMessage(Component.translatable("message.stardewcraft.festival.ice_fishing.start_vote_waiting", voteCount, voters.size()), true);
            return true;
        }
        CONFIRM_STATE.reprompt(player, OpenFestivalConfirmPayload.Action.FESTIVAL_OF_ICE_START);
        return true;
    }

    public static void onCutsceneCompleted(ServerPlayer player, String eventId) {
        if (player == null || eventId == null) {
            return;
        }
        if (MAIN_EVENT_CUTSCENE_ID.equals(eventId) && round.phase == Phase.INTRO_CUTSCENE
            && round.cast.contains(player.getUUID())) {
            if (round.done.add(player.getUUID())) FestivalWorldData.get(player.serverLevel()).setDirty();
        }
        if (END_CUTSCENE_ID.equals(eventId) && round.phase == Phase.AWARD_CUTSCENE
            && round.cast.contains(player.getUUID())) {
            if (round.done.add(player.getUUID())) FestivalWorldData.get(player.serverLevel()).setDirty();
        }
    }

    private static void advanceCompletedCutscene(ServerLevel level) {
        if (round.phase == Phase.INTRO_CUTSCENE
            && FestivalCutsceneBarrier.ready(level, round.cast, round.done, FestivalOfIceService::isParticipant)) {
            beginIceFishingContest(level);
        } else if (round.phase == Phase.AWARD_CUTSCENE
            && FestivalCutsceneBarrier.ready(level, round.cast, round.done, FestivalOfIceService::isParticipant)) {
            finishFestival(level);
        }
    }

    public static boolean canStartFishingCast(ServerPlayer player) {
        if (!isFishingContestActive(player)) {
            return true;
        }
        return round.phase == Phase.FISHING && round.remainingTicks > 0;
    }

    public static boolean isFishingContestActive(ServerPlayer player) {
        return player != null && round.phase == Phase.FISHING && round.scores.containsKey(player.getUUID()) && isParticipant(player);
    }

    public static boolean isUsableFishingContestRod(ServerPlayer player, ItemStack rodStack) {
        if (!isFishingContestActive(player)) {
            return rodStack != null && !rodStack.isEmpty() && rodStack.getItem() instanceof FishingRodItem;
        }
        return FishingRodItem.isFairTemporaryRod(rodStack, TEMPORARY_ROD_OWNER);
    }

    public static void onFishingCatch(ServerPlayer player, BlockPos bobber, boolean fish) {
        if (player == null || !isFishingContestActive(player)) {
            return;
        }
        if (!fish || round.remainingTicks <= 0 || !IceFestivalForest.current().isHole(bobber)) {
            return;
        }
        BlockPos catchPos = player.blockPosition();
        if (catchPos.getX() >= ICE_FISHING_SCORE_MAX_X_EXCLUSIVE || catchPos.getZ() >= ICE_FISHING_SCORE_MAX_Z_EXCLUSIVE) {
            return;
        }
        round.scores.computeIfPresent(player.getUUID(), (id, score) -> score + 1);
        FestivalWorldData.get(player.serverLevel()).setDirty();
        player.playNotifySound(ModSounds.NEW_ARTIFACT.get(), SoundSource.PLAYERS, 1.0F, 1.0F);
        syncIceFishingHud(player, true);
        for (var other : onlineContestants(player.serverLevel()))
            if (other != player) syncIceFishingHud(other, true);
    }

    public static String debugStatus(ServerLevel level) {
        boolean overlayApplied = level != null && FestivalMapOverlayManager.isApplied(level, OVERLAY_ID);
        int participants = level == null ? 0 : onlineParticipants(level).size();
        return "Festival of Ice: overlay=" + OVERLAY_ID
            + ", overlayApplied=" + overlayApplied
            + ", debug=" + FestivalService.isDebugActiveFestival(FESTIVAL_ID)
            + ", debugRequested=" + debugRequested
            + ", participants=" + participants
            + ", timeFreeze=" + FestivalService.isVenueClockPaused(FESTIVAL_ID)
            + ", npcActors=confirmed"
            + ", shop=travelingMerchant@" + IceFestivalForest.current().merchant.toShortString()
            + ", iceFishing=" + round.phase
            + ", ticks=" + round.remainingTicks;
    }

    public static void tickNpcActors(ServerLevel level) {
        if (level == null) {
            return;
        }
        boolean overlayApplied = FestivalMapOverlayManager.isApplied(level, OVERLAY_ID);
        boolean activeDay = isActiveFestivalOfIceDay();
        boolean debugActive = debugRequested && overlayApplied;
        boolean venueActive = activeDay
            && overlayApplied
            && hasCurrentSessionParticipant(level);
        boolean fishingStage = round.phase == Phase.INTRO_CUTSCENE
            || round.phase == Phase.FISHING
            || round.phase == Phase.AWARD_CUTSCENE;
        FestivalOfIceNpcService.tick(level, venueActive || debugActive, fishingStage);
    }

    private static void enterFestival(ServerPlayer player) {
        if (player == null) {
            return;
        }
        if (!FestivalService.isActiveFestivalEntryOpen(player.serverLevel(), FESTIVAL_ID)) {
            return;
        }
        if (FestivalService.openActiveFestival(player, FESTIVAL_ID).isEmpty()) {
            return;
        }
        player.getPersistentData().putBoolean(TAG_PARTICIPATING, true);
        player.getPersistentData().putBoolean(TAG_MUSIC_SYNCED, false);

        syncFestivalMusic(player, FestivalMusicStatePayload.CHRISTMAS_THEME);
        player.getPersistentData().putBoolean(TAG_MUSIC_SYNCED, true);
        LAST_INSIDE_ENTRY.put(player.getUUID(), SAFE_ENTRY_RETURN);
        moveToLastInsideEntry(player.serverLevel(), player);
    }

    private static void castStartVote(ServerPlayer player) {
        if (player == null || !isParticipant(player) || round.phase != Phase.FREE) {
            return;
        }
        List<ServerPlayer> online = onlineParticipants(player.serverLevel());
        CONFIRM_STATE.castVote(
                OpenFestivalConfirmPayload.Action.FESTIVAL_OF_ICE_START,
                player.getUUID(),
                online.stream().map(ServerPlayer::getUUID).toList());
        checkStartVote(player.serverLevel());
    }

    private static void checkStartVote(ServerLevel level) {
        List<ServerPlayer> voters = onlineVoteParticipants(level, START_VOTE_PARTICIPANTS);
        int voteCount = voteCount(voters, START_VOTES);
        if (voters.isEmpty() || voteCount >= voters.size()) {
            startOpeningCutscene(level);
            return;
        }
        for (ServerPlayer participant : voters) {
            if (!START_VOTES.contains(participant.getUUID())) {
                CONFIRM_STATE.prompt(participant,
                        OpenFestivalConfirmPayload.Action.FESTIVAL_OF_ICE_START);
            }
            participant.displayClientMessage(Component.translatable(
                    "message.stardewcraft.festival.ice_fishing.start_vote_waiting",
                    voteCount, voters.size()), true);
        }
    }

    private static void startOpeningCutscene(ServerLevel level) {
        List<ServerPlayer> participants = onlineParticipants(level);
        if (level == null || participants.isEmpty()) {
            finishFestival(level);
            return;
        }
        if (!participants.stream().allMatch(participant ->
                ServerCutsceneTracker.canStartEvent(
                        participant, MAIN_EVENT_CUTSCENE_ID))) {
            START_VOTES.clear();
            START_VOTE_PARTICIPANTS.clear();
            for (ServerPlayer participant : participants) {
                participant.displayClientMessage(Component.translatable(
                        "message.stardewcraft.festival.ice.unavailable"), true);
            }
            return;
        }
        setSessionPhase(level, FestivalSessionPhase.MAIN_EVENT);
        bindRound(level);
        round = new IceFishingRound();
        var entrants = participants.stream().map(ServerPlayer::getUUID).toList();
        entrants.forEach(id -> round.scores.put(id, 0));
        round.stage(Phase.INTRO_CUTSCENE, entrants);
        if (boundSession != null) boundSession.setIceFishing(round);
        FestivalWorldData.get(level).setDirty();
        START_VOTES.clear();
        START_VOTE_PARTICIPANTS.clear();
        broadcastFestivalMusic(level, FestivalMusicStatePayload.NONE);
        tickNpcActors(level);
        for (ServerPlayer participant : participants) {
            moveToContestStation(participant, level);
            participant.setDeltaMovement(Vec3.ZERO);
            ActiveFestivalHandlers.startCutsceneOrRecover(
                    participant, MAIN_EVENT_CUTSCENE_ID);
        }
    }

    private static void beginIceFishingContest(ServerLevel level) {
        List<ServerPlayer> participants = onlineContestants(level);
        if (level == null || participants.isEmpty()) {
            finishFestival(level);
            return;
        }
        round.phase = Phase.FISHING;
        round.remainingTicks = IceFishingRound.DURATION_TICKS;
        iceFishingHudSyncTicks = 0;
        FestivalWorldData.get(level).setDirty();
        broadcastFestivalMusic(level, FestivalMusicStatePayload.FALL_FEST);
        for (ServerPlayer participant : participants) {
            ServerCutsceneTracker.clear(participant);
            moveToContestStation(participant, level);
            equipContestRod(participant);
            syncIceFishingHud(participant, true);
        }
    }

    private static void tickIceFishingContest(ServerLevel level) {
        if (round.phase != Phase.FISHING) {
            return;
        }
        List<ServerPlayer> participants = onlineContestants(level);
        if (participants.isEmpty()) {
            return;
        }
        for (ServerPlayer participant : participants) {
            PlayerStardewDataAPI.restoreEnergy(participant, PlayerStardewDataAPI.getMaxEnergy(participant));
        }
        iceFishingHudSyncTicks--;
        if (iceFishingHudSyncTicks <= 0) {
            iceFishingHudSyncTicks = 20;
            for (ServerPlayer participant : participants) {
                syncIceFishingHud(participant, true);
            }
        }
        round.remainingTicks--;
        FestivalOfIceNpcService.catchSounds(level, elapsedFishingTicks());
        FestivalWorldData.get(level).setDirty();
        if (round.remainingTicks > 0) {
            return;
        }
        round.remainingTicks = 0;
        var fishing = com.stardew.craft.fishing.server.FishingSessionManager.get(level.getServer());
        for (ServerPlayer participant : participants) {
            fishing.cancel(participant);
        }
        level.playSound(null, PLAYER_CONTEST_POS, ModSounds.WHISTLE.get(), SoundSource.PLAYERS, 1.0F, 1.0F);
        endIceFishingContest(level);
    }

    private static void endIceFishingContest(ServerLevel level) {
        List<ServerPlayer> participants = onlineContestants(level);
        round.stage(Phase.AWARD_CUTSCENE, participants.stream().map(ServerPlayer::getUUID).toList());
        int best = participants.stream().mapToInt(p -> round.scores.get(p.getUUID())).max().orElse(0);
        for (ServerPlayer participant : participants) {
            if (best >= IceFishingRound.MIN_WINNING_SCORE && round.scores.get(participant.getUUID()) == best) {
                round.winners.put(participant.getUUID(), PlayerDisplayName.get(participant));
                if (boundSession != null) {
                    participant.getPersistentData().putInt(PENDING_PRIZE, boundSession.year());
                    com.stardew.craft.npc.runtime.NpcDialogueEventData.get(participant.server)
                        .activate(participant.getUUID(), "wonIceFishing");
                }
            }
        }
        FestivalWorldData.get(level).setDirty();
        clearIceFishingScoreboard(level);
        broadcastFestivalMusic(level, FestivalMusicStatePayload.EVENT1);
        for (ServerPlayer participant : participants) {
            returnContestEquipment(participant);
            syncIceFishingHud(participant, false);
            sendCutsceneState(participant);
            moveToContestStation(participant, level);
            participant.setDeltaMovement(Vec3.ZERO);
            ActiveFestivalHandlers.startCutsceneOrRecover(
                    participant, END_CUTSCENE_ID);
        }
    }

    private static Component winnerDialogue() {
        if (round.winners.isEmpty()) return Component.translatable("event.festival_of_ice.award.winner.willy");
        var winner = round.winners.keySet().iterator().next();
        return Component.translatable(round.winners.size() == 1 ? "event.festival_of_ice.award.winner.player"
                : "event.festival_of_ice.award.winner.players",
            Component.literal(String.join(", ", round.winners.values())), round.scores.get(winner));
    }

    private static void sendCutsceneState(ServerPlayer participant) {
        PacketDistributor.sendToPlayer(participant, new IceFishingCutsceneStatePayload(
            round.winners.containsKey(participant.getUUID()), !round.winners.isEmpty(),
            Component.Serializer.toJson(winnerDialogue())
        ));
    }

    public static void claimCutscenePrize(ServerPlayer player) {
        if (round.phase == Phase.AWARD_CUTSCENE && round.winners.containsKey(player.getUUID()) && isParticipant(player)) {
            if (FestivalService.isDebugActiveFestival(FESTIVAL_ID)) {
                if (DEBUG_PRIZE_CLAIMS.add(player.getUUID())) giveIcePrize(player);
                return;
            }
            if (boundSession == null) return;
            player.getPersistentData().putInt(PENDING_PRIZE, boundSession.year());
            deliverPendingPrize(player);
        }
    }

    private static void deliverPendingPrize(ServerPlayer player) {
        var stored = player.getPersistentData();
        if (!stored.contains(PENDING_PRIZE, Tag.TAG_INT)) return;
        int year = stored.getInt(PENDING_PRIZE);
        stored.remove(PENDING_PRIZE);
        var level = player.server.getLevel(ModDimensions.STARDEW_VALLEY);
        if (level != null) {
            var world = FestivalWorldData.get(level);
            var session = world.getSession(FESTIVAL_ID).filter(s -> s.year() == year).orElse(null);
            if (session != null) {
                if (!session.addRewardClaim(PRIZE_ID, player.getUUID())) return;
                world.setDirty();
            }
        }
        giveIcePrize(player);
    }

    private static void giveIcePrize(ServerPlayer player) {
        var data = PlayerStardewDataAPI.getData(player);
        if (data.hasMailFlag(ICE_FESTIVAL_WIN_FLAG)) {
            giveOrDrop(player, new ItemStack(ModItems.PRIZE_TICKET.get()));
        } else {
            data.addMailFlag(ICE_FESTIVAL_WIN_FLAG);
            PlayerDataEventHandler.syncPlayerData(player, data);
            giveOrDrop(player, new ItemStack(ModItems.SAILORS_CAP.get()));
            giveOrDrop(player, new ItemStack(ModItems.DRESSED_SPINNER.get()));
            giveOrDrop(player, new ItemStack(ModItems.BARBED_HOOK.get()));
            giveOrDrop(player, new ItemStack(ModItems.MAGNET.get()));
        }
        player.inventoryMenu.broadcastChanges();
    }

    private static void giveOrDrop(ServerPlayer player, ItemStack stack) {
        if (stack == null || stack.isEmpty()) {
            return;
        }
        player.getInventory().add(stack);
        if (!stack.isEmpty()) player.drop(stack, false);
    }

    private static void finishFestival(ServerLevel level) {
        List<ServerPlayer> participants = onlineParticipants(level);
        setSessionPhase(level, FestivalSessionPhase.ENDING);

        if (!participants.isEmpty()) {
            FestivalService.applyExitTime(level, FESTIVAL_ID);
        }
        for (ServerPlayer participant : participants) {
            if (FestivalService.isDebugActiveFestival(FESTIVAL_ID) && round.winners.containsKey(participant.getUUID())
                && DEBUG_PRIZE_CLAIMS.add(participant.getUUID())) giveIcePrize(participant);
            deliverPendingPrize(participant);
            returnContestEquipment(participant);
            participant.getPersistentData().putBoolean(TAG_PARTICIPATING, false);
            clearClientStateIfNeeded(participant);
            FestivalHomecoming.sendHome(participant, FESTIVAL_ID);
        }
        if (level != null) {
            removeFestivalInteractions(level);
            removeDroppedTemporaryFishingRods(level);
            clearIceFishingScoreboard(level);
            restoreNpcs(level);
            FestivalService.endFestival(level, FESTIVAL_ID);
        }
        clearFestivalState();
        if (!participants.isEmpty()) {
            FestivalService.syncExitClock();
        }
    }

    private static void castExitVote(ServerPlayer player) {
        if (player == null || !isParticipant(player)) {
            return;
        }
        if (EXIT_VOTE_PARTICIPANTS.isEmpty()) {
            EXIT_VOTE_PARTICIPANTS.addAll(onlineParticipants(player.serverLevel()).stream().map(ServerPlayer::getUUID).toList());
        }
        EXIT_VOTES.retainAll(EXIT_VOTE_PARTICIPANTS);
        EXIT_VOTES.add(player.getUUID());
        checkExitVote(player.serverLevel());
    }

    private static void checkExitVote(ServerLevel level) {
        List<ServerPlayer> voters = onlineVoteParticipants(level, EXIT_VOTE_PARTICIPANTS);
        int voteCount = voteCount(voters, EXIT_VOTES);
        if (voters.isEmpty()) {
            CONFIRM_STATE.clearVote(OpenFestivalConfirmPayload.Action.EXIT);
            return;
        }
        if (voteCount >= voters.size()) {
            finishFestival(level);
        }
    }

    private static void tickPlayer(ServerLevel level, ServerPlayer player) {
        if (player == null || player.isSpectator() || player.level().dimension() != ModDimensions.STARDEW_VALLEY) {
            return;
        }
        boolean insideEntry = ENTRY_EXIT_BOUNDS.contains(player.position());
        if (insideEntry) {
            LAST_INSIDE_ENTRY.put(player.getUUID(), player.position());
        } else {
            LAST_OUTSIDE_ENTRY.put(player.getUUID(), player.position());
        }

        if (isParticipant(player)) {
            if (!insideEntry) {
                CONFIRM_STATE.prompt(player, OpenFestivalConfirmPayload.Action.EXIT);
                moveToLastInsideEntry(level, player);
            }
            return;
        }

        if (!insideEntry) {
            return;
        }
        if (!FestivalService.isActiveFestivalEntryOpen(level, FESTIVAL_ID)) {
            player.displayClientMessage(blockedEntryMessage(level), true);
            moveToLastOutsideEntry(level, player);
            return;
        }
        CONFIRM_STATE.prompt(player, OpenFestivalConfirmPayload.Action.ENTER);
        moveToLastOutsideEntry(level, player);
    }

    private static Component blockedEntryMessage(ServerLevel level) {
        String key = FestivalService.isActiveFestivalEntryClosedForToday(level, FESTIVAL_ID)
            ? "message.stardewcraft.festival.ended"
            : "message.stardewcraft.festival.ice.setup";
        return Component.translatable(key);
    }

    private static void moveToLastOutsideEntry(ServerLevel level, ServerPlayer player) {
        Vec3 target = LAST_OUTSIDE_ENTRY.get(player.getUUID());
        if (target == null || ENTRY_EXIT_BOUNDS.contains(target)) {
            target = FestivalBoundaryReturn.pushOutside(ENTRY_EXIT_BOUNDS, player.position());
        }
        Vec3 safeTarget = FestivalBoundaryReturn.findSafeOutside(player, ENTRY_EXIT_BOUNDS, target);
        if (safeTarget != null) {
            target = safeTarget;
        }
        ModTeleport.to(player, level, target.x, target.y, target.z, player.getYRot(), player.getXRot());
        player.setDeltaMovement(Vec3.ZERO);
        player.fallDistance = 0.0F;
        LAST_OUTSIDE_ENTRY.put(player.getUUID(), target);
    }

    private static void moveToLastInsideEntry(ServerLevel level, ServerPlayer player) {
        Vec3 target = LAST_INSIDE_ENTRY.get(player.getUUID());
        if (target == null || !ENTRY_EXIT_BOUNDS.contains(target)) {
            target = FestivalBoundaryReturn.pushInside(ENTRY_EXIT_BOUNDS, player.position());
        }
        Vec3 fallback = SAFE_ENTRY_RETURN;
        Vec3 safeTarget = FestivalBoundaryReturn.findSafeInside(player, ENTRY_EXIT_BOUNDS, target, fallback);
        if (safeTarget != null) {
            target = safeTarget;
        }
        ModTeleport.to(player, level, target.x, target.y, target.z, player.getYRot(), player.getXRot());
        player.setDeltaMovement(Vec3.ZERO);
        player.fallDistance = 0.0F;
        LAST_INSIDE_ENTRY.put(player.getUUID(), target);
    }

    private static void equipContestRod(ServerPlayer player) {
        var inventory = player.getInventory();
        if (inventory.items.stream().anyMatch(s -> FishingRodItem.isFairTemporaryRod(s, TEMPORARY_ROD_OWNER))
            || inventory.offhand.stream().anyMatch(s -> FishingRodItem.isFairTemporaryRod(s, TEMPORARY_ROD_OWNER))) return;
        var stored = player.getPersistentData();
        if (!stored.contains(STASH, Tag.TAG_COMPOUND)) {
            var stash = new CompoundTag();
            stash.putInt("Selected", inventory.selected);
            if (!inventory.items.get(0).isEmpty()) stash.put("Item", com.stardew.craft.port.PortItemStacks.save(inventory.items.get(0), player.level().registryAccess()));
            if (!inventory.offhand.get(0).isEmpty()) stash.put("Offhand", com.stardew.craft.port.PortItemStacks.save(inventory.offhand.get(0), player.level().registryAccess()));
            stored.put(STASH, stash);
            inventory.items.set(0, ItemStack.EMPTY);
            inventory.offhand.set(0, ItemStack.EMPTY);
        }
        var rod = new ItemStack(ModItems.FISHING_ROD.get());
        FishingRodItem.configureFairTemporaryRod(rod, TEMPORARY_ROD_OWNER, ItemStack.EMPTY, new ItemStack(ModItems.DRESSED_SPINNER.get()));
        // A replacement rod may be needed after reconnecting. Preserve anything now in slot zero.
        var displaced = inventory.items.set(0, rod);
        if (!displaced.isEmpty()) giveOrDrop(player, displaced);
        inventory.selected = 0;
        inventory.setChanged();
    }

    private static void returnContestEquipment(ServerPlayer player) {
        removeTemporaryFishingRods(player);
        var stored = player.getPersistentData();
        if (!stored.contains(STASH, Tag.TAG_COMPOUND)) return;
        var stash = stored.getCompound(STASH);
        var inventory = player.getInventory();
        var main = stash.contains("Item") ? PortItemStacks.parse(player.level().registryAccess(), stash.get("Item")) : Optional.of(ItemStack.EMPTY);
        var offhand = stash.contains("Offhand") ? PortItemStacks.parse(player.level().registryAccess(), stash.get("Offhand")) : Optional.of(ItemStack.EMPTY);
        // Do not partially return a stash with an unavailable item or component.
        if (main.isEmpty() || offhand.isEmpty()) return;
        if (!main.get().isEmpty()) {
            if (inventory.items.get(0).isEmpty()) inventory.items.set(0, main.get());
            else giveOrDrop(player, main.get());
        }
        if (!offhand.get().isEmpty()) {
            if (inventory.offhand.get(0).isEmpty()) inventory.offhand.set(0, offhand.get());
            else giveOrDrop(player, offhand.get());
        }
        inventory.selected = com.stardew.craft.port.PortJava.clamp(stash.getInt("Selected"), 0, 8);
        inventory.setChanged();
        stored.remove(STASH);
    }

    private static void removeTemporaryFishingRods(ServerPlayer player) {
        var inventory = player.getInventory();
        if (inventory.clearOrCountMatchingItems(
            stack -> FishingRodItem.isFairTemporaryRod(stack, TEMPORARY_ROD_OWNER), -1,
            player.inventoryMenu.getCraftSlots()) > 0) inventory.setChanged();
    }

    private static void removeDroppedTemporaryFishingRods(ServerLevel level) {
        for (ItemEntity itemEntity : level.getEntitiesOfClass(ItemEntity.class, TEMP_ROD_CLEANUP_BOUNDS)) {
            if (FishingRodItem.isFairTemporaryRod(itemEntity.getItem(), TEMPORARY_ROD_OWNER)) {
                itemEntity.discard();
            }
        }
    }

    /** A saved round from an older world can still own the vanilla sidebar. */
    private static void clearIceFishingScoreboard(ServerLevel level) {
        var board = level.getScoreboard();
        var old = board.getObjective(ICE_FISHING_SCOREBOARD_OBJECTIVE);
        if (old != null) board.removeObjective(old);
    }

    private static List<ServerPlayer> onlineParticipants(ServerLevel level) {
        if (level == null) {
            return List.of();
        }
        return level.players().stream().filter(FestivalOfIceService::isParticipant).toList();
    }

    private static List<ServerPlayer> onlineContestants(ServerLevel level) {
        return onlineParticipants(level).stream().filter(p -> !p.hasDisconnected() && round.scores.containsKey(p.getUUID())).toList();
    }

    private static void bindRound(ServerLevel level) {
        if (FestivalService.isDebugActiveFestival(FESTIVAL_ID)) return;
        var session = currentSession(level).orElse(null);
        if (session == boundSession) return;
        clearFestivalState();
        boundSession = session;
        if (session != null && session.phase() == FestivalSessionPhase.MAIN_EVENT && session.iceFishing() != null) {
            round = session.iceFishing();
        }
    }

    private static List<ServerPlayer> onlineVoteParticipants(ServerLevel level, Set<UUID> participantIds) {
        if (level == null) {
            return List.of();
        }
        if (participantIds.isEmpty()) {
            return onlineParticipants(level);
        }
        return level.players().stream()
            .filter(player -> participantIds.contains(player.getUUID()))
            .filter(FestivalOfIceService::isParticipant)
            .toList();
    }

    private static int voteCount(List<ServerPlayer> voters, Set<UUID> votes) {
        int count = 0;
        for (ServerPlayer voter : voters) {
            if (votes.contains(voter.getUUID())) {
                count++;
            }
        }
        return count;
    }

    private static boolean isActiveFestivalOfIceDay() {
        return FestivalService.getActiveFestivalToday()
            .filter(definition -> FESTIVAL_ID.equalsIgnoreCase(definition.id()))
            .isPresent();
    }

    private static boolean hasCurrentSessionParticipant(ServerLevel level) {
        return currentSession(level)
            .map(session -> !session.participants().isEmpty())
            .orElse(false);
    }

    private static Optional<FestivalSessionState> currentSession(ServerLevel level) {
        if (level == null) {
            return Optional.empty();
        }
        StardewTimeManager time = StardewTimeManager.get();
        return FestivalWorldData.get(level).getSession(FESTIVAL_ID)
            .filter(session -> session.year() == time.getCurrentYear()
                && session.season() == time.getCurrentSeason()
                && session.day() == time.getCurrentDay())
            .filter(session -> session.phase() != FestivalSessionPhase.ENDING
                && session.phase() != FestivalSessionPhase.RESTORING_MAP
                && session.phase() != FestivalSessionPhase.CLOSED);
    }

    private static void setSessionPhase(ServerLevel level, FestivalSessionPhase phase) {
        FestivalDefinition definition = FestivalRegistry.get(FESTIVAL_ID).orElse(null);
        if (level == null || definition == null) {
            return;
        }
        StardewTimeManager time = StardewTimeManager.get();
        FestivalWorldData data = FestivalWorldData.get(level);
        FestivalSessionState session = data.getOrCreateSession(
            definition,
            time.getCurrentYear(),
            time.getCurrentSeason(),
            time.getCurrentDay()
        );
        session.setPhase(phase);
        data.setDirty();
    }

    private static void clearRuntimeState(ServerLevel level) {
        if (level != null) {
            for (ServerPlayer player : level.players()) {
                returnContestEquipment(player);
                clearClientStateIfNeeded(player);
            }
            removeFestivalInteractions(level);
            removeDroppedTemporaryFishingRods(level);
            clearIceFishingScoreboard(level);
            restoreNpcs(level);
        }
        clearFestivalState();
    }

    private static void syncFestivalInteractions(ServerLevel level) {
        if (level == null || level.dimension() != ModDimensions.STARDEW_VALLEY) {
            return;
        }
        if (!FestivalMapOverlayManager.isApplied(level, OVERLAY_ID)) {
            return;
        }
        if (!FestivalService.isDebugActiveFestival(FESTIVAL_ID) && !hasCurrentSessionParticipant(level)) {
            return;
        }
        if (level.getGameTime() % 20 != 0) return;
        FestivalInteractionBlocks.remove(level, TRAVELING_MERCHANT_INTERACTION_POS, TRAVELING_MERCHANT_TARGET_ID);
        if (round.phase == Phase.FREE) IceFestivalMerchant.refresh(level);
        else IceFestivalMerchant.clear(level);
    }

    private static void removeFestivalInteractions(ServerLevel level) {
        if (level == null || level.dimension() != ModDimensions.STARDEW_VALLEY) {
            return;
        }
        IceFestivalMerchant.clear(level);
        FestivalInteractionBlocks.remove(level, TRAVELING_MERCHANT_INTERACTION_POS, TRAVELING_MERCHANT_TARGET_ID);
    }

    private static void clearFestivalState() {
        CONFIRM_STATE.clearAll();
        LAST_OUTSIDE_ENTRY.clear();
        LAST_INSIDE_ENTRY.clear();
        EXIT_VOTES.clear();
        EXIT_VOTE_PARTICIPANTS.clear();
        START_VOTES.clear();
        START_VOTE_PARTICIPANTS.clear();
        LEWIS_DIALOGUE_SEEN.clear();
        DEBUG_PRIZE_CLAIMS.clear();
        round = new IceFishingRound();
        boundSession = null;
        iceFishingHudSyncTicks = 0;
        debugRequested = false;
    }

    private static void syncParticipantMusic(ServerLevel level) {
        if (level == null) {
            return;
        }
        for (ServerPlayer player : level.players()) {
            boolean shouldPlay = isParticipant(player);
            boolean synced = player.getPersistentData().getBoolean(TAG_MUSIC_SYNCED);
            if (shouldPlay && !synced) {
                syncFestivalMusic(player, currentFestivalMusicTrack());
                player.getPersistentData().putBoolean(TAG_MUSIC_SYNCED, true);
            } else if (!shouldPlay && synced) {
                clearClientStateIfNeeded(player);
            }
        }
    }

    private static String currentFestivalMusicTrack() {
        return switch (round.phase) {
            case INTRO_CUTSCENE -> FestivalMusicStatePayload.NONE;
            case FISHING -> FestivalMusicStatePayload.FALL_FEST;
            case AWARD_CUTSCENE -> FestivalMusicStatePayload.EVENT1;
            case FREE -> FestivalMusicStatePayload.CHRISTMAS_THEME;
        };
    }

    private static void broadcastFestivalMusic(ServerLevel level, String track) {
        for (ServerPlayer participant : onlineParticipants(level)) {
            syncFestivalMusic(participant, track);
            participant.getPersistentData().putBoolean(TAG_MUSIC_SYNCED, true);
        }
    }

    private static void syncFestivalMusic(ServerPlayer player, String track) {
        if (player != null) {
            PacketDistributor.sendToPlayer(player, new FestivalMusicStatePayload(track));
        }
    }

    private static void syncIceFishingHud(ServerPlayer player, boolean active) {
        if (player == null) {
            return;
        }
        int count = round.scores.getOrDefault(player.getUUID(), 0);
        PacketDistributor.sendToPlayer(player, new IceFishingHudStatePayload(
            active,
            Math.max(0, round.remainingTicks * 50),
            count,
            active ? onlineContestants(player.serverLevel()).stream()
                .map(p -> new IceFishingHudStatePayload.Standing(PlayerDisplayName.get(p), round.scores.get(p.getUUID())))
                .toList() : List.of()
        ));
    }

    private static void clearClientStateIfNeeded(ServerPlayer player) {
        if (player == null) {
            return;
        }
        boolean hadState = player.getPersistentData().getBoolean(TAG_PARTICIPATING);
        if (player.getPersistentData().getBoolean(TAG_MUSIC_SYNCED)) {
            syncFestivalMusic(player, FestivalMusicStatePayload.RELEASE);
        }
        syncIceFishingHud(player, false);
        player.getPersistentData().putBoolean(TAG_MUSIC_SYNCED, false);
        if (hadState) {
            player.getPersistentData().putBoolean(TAG_PARTICIPATING, false);
        }
    }

    private static AABB inclusiveBox(BlockPos first, BlockPos second) {
        int minX = Math.min(first.getX(), second.getX());
        int minY = Math.min(first.getY(), second.getY());
        int minZ = Math.min(first.getZ(), second.getZ());
        int maxX = Math.max(first.getX(), second.getX());
        int maxY = Math.max(first.getY(), second.getY());
        int maxZ = Math.max(first.getZ(), second.getZ());
        return new AABB(minX, minY, minZ, maxX + 1.0D, maxY + 1.0D, maxZ + 1.0D);
    }

}
