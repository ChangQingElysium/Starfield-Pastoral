package com.stardew.craft.festival;

import com.stardew.craft.server.ServerScopedState;
import static com.stardew.craft.npc.NpcIds.canonical;
import com.stardew.craft.core.ModDimensions;
import com.stardew.craft.cutscene.server.ServerCutsceneTracker;
import com.stardew.craft.festival.client.FlowerDanceCutsceneClientState;
import com.stardew.craft.festival.client.FlowerDanceCutsceneClientState.Partner;
import com.stardew.craft.network.payload.FlowerDanceCutsceneStatePayload;
import com.stardew.craft.network.payload.FestivalHudStatePayload;
import com.stardew.craft.network.payload.FestivalMusicStatePayload;
import com.stardew.craft.network.payload.OpenFlowerDancePlayerAskPayload;
import com.stardew.craft.network.payload.OpenFlowerDancePlayerInvitePayload;
import com.stardew.craft.network.payload.OpenFestivalConfirmPayload;
import com.stardew.craft.network.payload.OpenFlowerDanceInvitePayload;
import com.stardew.craft.player.PlayerStardewDataAPI;
import com.stardew.craft.time.StardewTimeManager;
import com.stardew.craft.warp.ModTeleport;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

public final class FlowerDanceService {
    public static final String FESTIVAL_ID = "spring24";
    private static final String OVERLAY_ID = "Forest-FlowerFestival";
    private static final String MAIN_EVENT_CUTSCENE_ID = "flower_dance_main_event";
    private static final AABB ENTRY_TRIGGER_BOUNDS = inclusiveBox(new BlockPos(-56, 80, 3), new BlockPos(-283, 58, 157)).expandTowards(0.0D, -1.0D, 0.0D);
    // spring24 set-up "farmer 76 17 1": inside the ribboned arrival pen on the east bank, facing the south opening.
    private static final BlockPos ENTRY_POS = new BlockPos(-195, 64, 115);
    private static final float SOUTH_YAW = 0.0F;
    // Customers stand on the path south of the counter (Forest-FlowerFestival (27..30,37) -> -223..-220, z 130).
    static final AABB PIERRE_SHOP_ZONE = inclusiveBox(new BlockPos(-224, 63, 131), new BlockPos(-219, 59, 132));
    private static final Set<String> DANCEABLE_NPC_IDS = Set.of(
        "abigail", "alex", "elliott", "emily", "haley", "harvey",
        "leah", "maru", "penny", "sam", "sebastian", "shane"
    );
    private static final Set<String> FEMALE_DANCEABLE_NPC_IDS = Set.of(
        "abigail", "emily", "haley", "leah", "maru", "penny"
    );
    private static final List<DefaultDancePair> DEFAULT_DANCE_PAIRS = List.of(
        new DefaultDancePair("emily", "shane"),
        new DefaultDancePair("haley", "alex"),
        new DefaultDancePair("maru", "harvey"),
        new DefaultDancePair("leah", "elliott"),
        new DefaultDancePair("penny", "sam"),
        new DefaultDancePair("abigail", "sebastian")
    );

    private static final String TAG_PARTICIPATING = "stardewcraft_flower_dance_participating";
    private static final String TAG_HUD_HIDDEN = "stardewcraft_flower_dance_hud_hidden";

    private static final ActiveFestivalConfirmState CONFIRM_STATE = new ActiveFestivalConfirmState(FlowerDanceService::onPlayerConfirmed);
    private static final Map<UUID, Vec3> LAST_OUTSIDE_ENTRY = ServerScopedState.track("FlowerDanceService.LAST_OUTSIDE_ENTRY", new LinkedHashMap<>());
    private static final Map<UUID, Vec3> LAST_INSIDE_ENTRY = ServerScopedState.track("FlowerDanceService.LAST_INSIDE_ENTRY", new LinkedHashMap<>());
    private static FlowerDanceRound round = new FlowerDanceRound();
    private static FestivalSessionState boundSession;
    private static ServerLevel cleanedInactiveLevel;
    private static final Map<UUID, DanceAsk> pendingAsks = ServerScopedState.track("FlowerDanceService.pendingAsks", new LinkedHashMap<>());
    private static final Map<UUID, PendingPlayerInvite> PENDING_PLAYER_INVITES = ServerScopedState.track("FlowerDanceService.PENDING_PLAYER_INVITES", new LinkedHashMap<>());
    private static final Set<UUID> START_DANCE_VOTES = CONFIRM_STATE.votes(OpenFestivalConfirmPayload.Action.START_DANCE);
    private static final Set<UUID> START_DANCE_VOTE_PARTICIPANTS = CONFIRM_STATE.voteParticipants(OpenFestivalConfirmPayload.Action.START_DANCE);
    private static final Set<UUID> EXIT_VOTES = CONFIRM_STATE.votes(OpenFestivalConfirmPayload.Action.EXIT);
    private static final Set<UUID> EXIT_VOTE_PARTICIPANTS = CONFIRM_STATE.voteParticipants(OpenFestivalConfirmPayload.Action.EXIT);
    private static MainEventPhase mainEventPhase = MainEventPhase.FREE;

    static {
        // Same state a fresh server process starts with; memory only, the world is already gone.
        com.stardew.craft.server.ServerScopedState.onStop("FlowerDanceService.session", () -> {
            resetVisit();
            CONFIRM_STATE.clearAll();
            cleanedInactiveLevel = null;
        });
    }

    private FlowerDanceService() {
    }

    public static void tick(ServerLevel level) {
        if (level == null) {
            return;
        }
        boolean activeDay = isActiveFlowerDanceDay();
        if (!activeDay) {
            if (cleanedInactiveLevel != level) {
                clearRuntimeState(level);
                cleanedInactiveLevel = level;
            }
            return;
        }
        cleanedInactiveLevel = null;
        bindVisit(level);
        if (boundSession != null && (boundSession.unreadableFlowerDance()
            || (boundSession.phase() == FestivalSessionPhase.MAIN_EVENT && round.maleCast.isEmpty()))
            && hasOnlineParticipant(level)) {
            finishFestival(level);
            return;
        }
        // proposals have no time limit (FarmerTeam): they end on an answer, a cancel or a departure
        tickMainEvent(level);
        for (ServerPlayer player : level.players()) {
            tickPlayer(level, player);
        }
        advanceCompletedCutscene(level);
    }

    public static void tickNpcActors(ServerLevel level) {
        if (level == null) {
            return;
        }
        boolean activeDay = isActiveFlowerDanceDay();
        if (!activeDay) {
            FlowerDanceNpcService.tick(level, false);
            return;
        }
        boolean overlayApplied = FestivalMapOverlayManager.isApplied(level, OVERLAY_ID);
        boolean venueActive = overlayApplied
            && (FestivalService.isActiveFestivalEntryOpen(level, FESTIVAL_ID) || hasOnlineParticipant(level))
            && (mainEventPhase != MainEventPhase.MAIN_EVENT || !round.staged);
        FlowerDanceNpcService.tick(level, venueActive);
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
        if (action == OpenFestivalConfirmPayload.Action.START_DANCE) {
            if (!isParticipant(player)) {
                return;
            }
            if (confirmed) {
                castStartDanceVote(player);
            } else {
                START_DANCE_VOTES.remove(player.getUUID());
                player.displayClientMessage(Component.translatable("message.stardewcraft.festival.flower_dance.start_cancelled"), true);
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
            player.displayClientMessage(Component.translatable("message.stardewcraft.festival.exit_vote_cancelled"), true);
        }
    }

    public static boolean isParticipant(ServerPlayer player) {
        return FestivalService.isVenueParticipant(player, FESTIVAL_ID, TAG_PARTICIPATING);
    }

    public static boolean canAskNpcToDance(String npcId) {
        return DANCEABLE_NPC_IDS.contains(canonical(npcId));
    }

    public static boolean hasDancePartner(ServerPlayer player) {
        return player != null && round.partners.containsKey(player.getUUID());
    }

    public static boolean isMainEventCutsceneActive() {
        return mainEventPhase == MainEventPhase.MAIN_EVENT;
    }

    public static boolean tryStartMainEvent(ServerPlayer player) {
        if (player == null || !isParticipant(player)) {
            return false;
        }
        if (mainEventPhase == MainEventPhase.MAIN_EVENT || mainEventPhase == MainEventPhase.ENDING) {
            return true;
        }
        promptStartDance(player);
        return true;
    }

    /**
     * Debug only (stardew festival flowerdance force [partner]): enter the venue, optionally take a villager
     * partner, and start the main event at once, skipping the entry prompt and the start vote.
     */
    public static boolean debugForceDance(ServerPlayer player, String partnerNpc) {
        if (player == null) return false;
        if (!isParticipant(player)) enterFestival(player);
        if (!isParticipant(player) || mainEventPhase != MainEventPhase.FREE) return false;
        if (partnerNpc != null && !partnerNpc.isBlank() && !hasDancePartner(player)) {
            setNpcDancePartner(player, partnerNpc);
        }
        startMainEventCutscene(player.serverLevel());
        return mainEventPhase == MainEventPhase.MAIN_EVENT;
    }

    public static boolean tryOpenPlayerDanceAsk(ServerPlayer sender, ServerPlayer target) {
        // Farmer.checkAction: the question is offered only while the asker has no partner; the target's
        // state is checked when the proposal arrives (FarmerTeam: a busy farmer answers Proposal_PlayerBusy).
        if (!canOpenPlayerDanceAsk(sender, target) || hasDancePartner(sender)) {
            return false;
        }
        var ask = openAsk(sender, Partner.player(target.getUUID()));
        PacketDistributor.sendToPlayer(sender, new OpenFlowerDancePlayerAskPayload(
                ask.id(), target.getUUID(), com.stardew.craft.player.PlayerDisplayName.get(target)));
        return true;
    }

    public static boolean canOpenPlayerDanceAsk(ServerPlayer sender, ServerPlayer target) {
        return mainEventPhase == MainEventPhase.FREE && sender != null
            && target != null
            && !sender.getUUID().equals(target.getUUID())
            && isParticipant(sender)
            && isParticipant(target);
    }

    public static void handlePlayerDanceAskResponse(ServerPlayer sender, UUID askId, boolean confirmed) {
        var targetPartner = consumeAsk(sender, askId, Partner.Kind.PLAYER);
        if (targetPartner == null || !confirmed) {
            return;
        }
        ServerPlayer target = sender.server.getPlayerList().getPlayer(targetPartner.playerId());
        if (!canOpenPlayerDanceAsk(sender, target)) {
            sender.displayClientMessage(Component.translatable("message.stardewcraft.festival.flower_dance.player_invite_unavailable"), true);
            return;
        }
        if (hasDancePartner(sender)) {
            return;
        }
        if (hasDancePartner(target) || hasPendingPlayerInvite(target.getUUID())) {
            sender.displayClientMessage(Component.translatable("message.stardewcraft.festival.flower_dance.player_busy",
                    com.stardew.craft.player.PlayerDisplayName.get(target)), true);
            return;
        }

        cancelPendingPlayerInvitesFor(sender.getUUID());
        UUID inviteId = UUID.randomUUID();
        PendingPlayerInvite invite = new PendingPlayerInvite(inviteId, sender.getUUID(), target.getUUID(), sender.serverLevel().getGameTime());
        PENDING_PLAYER_INVITES.put(inviteId, invite);
        PacketDistributor.sendToPlayer(target, new OpenFlowerDancePlayerInvitePayload(
                inviteId, com.stardew.craft.player.PlayerDisplayName.get(sender)));
        // PendingProposalDialog: the asker waits, and may cancel, until the other farmer answers
        PacketDistributor.sendToPlayer(sender, new com.stardew.craft.network.payload.FlowerDanceProposalPayload(inviteId, true));
    }

    /** The asker cancels from the waiting window: the proposal is withdrawn and the other farmer's question closes. */
    public static void cancelPlayerDanceProposal(ServerPlayer sender, UUID inviteId) {
        if (sender == null || inviteId == null) return;
        PendingPlayerInvite invite = PENDING_PLAYER_INVITES.get(inviteId);
        if (invite == null || !sender.getUUID().equals(invite.senderId())) return;
        PENDING_PLAYER_INVITES.remove(inviteId);
        closeProposal(sender.server, invite);
    }

    private static boolean hasPendingPlayerInvite(UUID playerId) {
        return PENDING_PLAYER_INVITES.values().stream()
            .anyMatch(invite -> playerId.equals(invite.senderId()) || playerId.equals(invite.targetId()));
    }

    private static void closeProposal(net.minecraft.server.MinecraftServer server, PendingPlayerInvite invite) {
        if (server == null) return;
        var close = new com.stardew.craft.network.payload.FlowerDanceProposalPayload(invite.inviteId(), false);
        for (UUID id : new UUID[]{invite.senderId(), invite.targetId()}) {
            ServerPlayer player = server.getPlayerList().getPlayer(id);
            if (player != null) PacketDistributor.sendToPlayer(player, close);
        }
    }

    public static void handlePlayerDanceInviteResponse(ServerPlayer target, UUID inviteId, boolean accepted) {
        if (target == null || inviteId == null) {
            return;
        }
        PendingPlayerInvite invite = PENDING_PLAYER_INVITES.get(inviteId);
        if (invite == null || !target.getUUID().equals(invite.targetId())) {
            target.displayClientMessage(Component.translatable("message.stardewcraft.festival.flower_dance.player_invite_expired"), true);
            return;
        }
        PENDING_PLAYER_INVITES.remove(inviteId);
        closeProposal(target.server, invite);           // the asker's waiting window closes with the answer
        ServerPlayer sender = target.server.getPlayerList().getPlayer(invite.senderId());
        if (!canOpenPlayerDanceAsk(sender, target)) {
            target.displayClientMessage(Component.translatable("message.stardewcraft.festival.flower_dance.player_invite_unavailable"), true);
            return;
        }
        if (!accepted) {
            sender.displayClientMessage(Component.translatable("message.stardewcraft.festival.flower_dance.player_invite_rejected",
                    com.stardew.craft.player.PlayerDisplayName.get(target)), true);
            return;
        }
        if (hasDancePartner(sender) || hasDancePartner(target)) {
            sender.displayClientMessage(Component.translatable("message.stardewcraft.festival.flower_dance.player_invite_unavailable"), true);
            target.displayClientMessage(Component.translatable("message.stardewcraft.festival.flower_dance.player_invite_unavailable"), true);
            return;
        }
        round.partners.put(sender.getUUID(), Partner.player(target.getUUID()));
        round.partners.put(target.getUUID(), Partner.player(sender.getUUID()));
        changed(sender.serverLevel());
        cancelPendingPlayerInvitesFor(sender.getUUID());
        cancelPendingPlayerInvitesFor(target.getUUID());
        sender.displayClientMessage(Component.translatable("message.stardewcraft.festival.flower_dance.player_invite_accepted",
                com.stardew.craft.player.PlayerDisplayName.get(target)), true);
        target.displayClientMessage(Component.translatable("message.stardewcraft.festival.flower_dance.player_partner_set",
                com.stardew.craft.player.PlayerDisplayName.get(sender)), true);
    }

    public static void onPlayerLogout(ServerPlayer player) {
        if (player == null) {
            return;
        }
        UUID playerId = player.getUUID();
        Partner departing = Partner.player(playerId);
        pendingAsks.entrySet().removeIf(entry -> entry.getKey().equals(playerId) || entry.getValue().target().equals(departing));
        if (isParticipant(player) && mainEventPhase == MainEventPhase.FREE && player.server.isRunning()) {
            var partner = round.partners.get(playerId);
            if (partner != null && partner.kind() == Partner.Kind.PLAYER) {
                round.partners.remove(playerId);
                round.partners.remove(partner.playerId());
                changed(player.serverLevel());
            }
        }
        cancelPendingPlayerInvitesFor(playerId);
        CONFIRM_STATE.clearPlayer(playerId);
        LAST_OUTSIDE_ENTRY.remove(playerId);
        LAST_INSIDE_ENTRY.remove(playerId);
        if (!START_DANCE_VOTE_PARTICIPANTS.isEmpty()) {
            checkStartDanceVote(player.serverLevel());
        }
        if (!EXIT_VOTE_PARTICIPANTS.isEmpty()) {
            checkExitVote(player.serverLevel());
        }
    }

    public static void onPlayerLogin(ServerPlayer player) {
        if (player == null || !(player.level() instanceof ServerLevel level)) {
            return;
        }
        if (!isActiveFlowerDanceDay()) {
            clearFlowerDanceClientStateIfNeeded(player);
            return;
        }
        if (!isParticipant(player)) {
            clearFlowerDanceClientStateIfNeeded(player);
            return;
        }

        bindVisit(level);
        player.getPersistentData().putBoolean(TAG_PARTICIPATING, true);
        forceSyncHud(player, true);
        if (mainEventPhase == MainEventPhase.MAIN_EVENT && FestivalCutsceneBarrier.needsPlayback(
            player.getUUID(), round.maleCast.keySet(), round.completed)) {
            PacketDistributor.sendToPlayer(player, cutsceneState());
            ActiveFestivalHandlers.startCutsceneOrRecover(
                    player, MAIN_EVENT_CUTSCENE_ID);
        }
    }

    private static void clearFlowerDanceClientStateIfNeeded(ServerPlayer player) {
        boolean hadFlowerDanceState = player.getPersistentData().getBoolean(TAG_PARTICIPATING)
            || player.getPersistentData().getBoolean(TAG_HUD_HIDDEN);
        if (!hadFlowerDanceState) {
            return;
        }
        player.getPersistentData().putBoolean(TAG_PARTICIPATING, false);
        forceSyncHud(player, false);
    }

    public static boolean hasFestivalDialogueSeen(ServerPlayer player, String npcId) {
        if (player == null) {
            return false;
        }
        Set<String> seen = round.greetings.get(player.getUUID());
        return seen != null && seen.contains(canonical(npcId));
    }

    public static void markFestivalDialogueSeen(ServerPlayer player, String npcId) {
        if (player == null || npcId == null || npcId.isBlank()) {
            return;
        }
        if (!isParticipant(player)) return;
        bindVisit(player.serverLevel());
        if (round.greetings.computeIfAbsent(player.getUUID(), ignored -> new LinkedHashSet<>()).add(canonical(npcId))) changed(player.serverLevel());
    }

    public static boolean tryOpenNpcDanceInvite(ServerPlayer player, String npcId) {
        if (player == null || !isParticipant(player) || !canAskNpcToDance(npcId)) {
            return false;
        }
        if (!hasFestivalDialogueSeen(player, npcId)) {
            return false;
        }
        // Event.cs: an ex-spouse never offers the dance question.
        var friendship = com.stardew.craft.npc.runtime.NpcFriendshipDataManager.get(player.serverLevel())
                .get(player.getUUID(), canonical(npcId));
        if (friendship != null && friendship.isDivorced()) {
            return false;
        }
        // Event.checkAction: with a partner already, the villager just talks (no question, no message)
        if (hasDancePartner(player) || mainEventPhase != MainEventPhase.FREE) return false;
        var ask = openAsk(player, Partner.npc(canonical(npcId)));
        PacketDistributor.sendToPlayer(player, new OpenFlowerDanceInvitePayload(ask.id(), ask.target().npcId()));
        return true;
    }

    private record DanceAsk(UUID id, Partner target) {}

    private static DanceAsk openAsk(ServerPlayer player, Partner partner) {
        var ask = new DanceAsk(UUID.randomUUID(), partner);
        pendingAsks.put(player.getUUID(), ask);
        return ask;
    }

    private static Partner consumeAsk(ServerPlayer player, UUID askId, Partner.Kind kind) {
        if (player == null || mainEventPhase != MainEventPhase.FREE || !isParticipant(player)) return null;
        var ask = pendingAsks.get(player.getUUID());
        if (ask == null || !ask.id().equals(askId) || ask.target().kind() != kind) return null;
        pendingAsks.remove(player.getUUID());
        return ask.target();
    }

    public static String consumeNpcOffer(ServerPlayer player, UUID askId) {
        var partner = consumeAsk(player, askId, Partner.Kind.NPC);
        return partner == null ? "" : partner.npcId();
    }

    public static boolean isNpcDancePartnerTaken(ServerPlayer viewer, String npcId) {
        var npc = Partner.npc(canonical(npcId));
        for (var entry : round.partners.entrySet()) {
            if (!entry.getValue().equals(npc)) continue;
            var dancer = viewer.server.getPlayerList().getPlayer(entry.getKey());
            if (dancer != null && !dancer.hasDisconnected() && isParticipant(dancer)) return true;
        }
        return false;
    }

    public static boolean setNpcDancePartner(ServerPlayer player, String npcId) {
        if (mainEventPhase != MainEventPhase.FREE || player == null || !isParticipant(player) || hasDancePartner(player) || !canAskNpcToDance(npcId) || isNpcDancePartnerTaken(player, npcId)) {
            return false;
        }
        var partner = Partner.npc(canonical(npcId));
        // An absent farmer keeps their invitation until an eligible guest takes the vacant place.
        round.partners.values().removeIf(partner::equals);
        round.partners.put(player.getUUID(), partner);
        changed(player.serverLevel());
        cancelPendingPlayerInvitesFor(player.getUUID());
        return true;
    }

    public static boolean claimDanceFriendship(ServerPlayer player, String npcId) {
        if (!Partner.npc(canonical(npcId)).equals(round.partners.get(player.getUUID()))) return false;
        if (FestivalService.isDebugActiveFestival(FESTIVAL_ID)) return true;
        if (boundSession == null) return false;
        var rewardId = net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("stardewcraft", "flower_dance/" + canonical(npcId));
        if (!boundSession.addRewardClaim(rewardId, player.getUUID())) return false;
        FestivalWorldData.get(player.serverLevel()).setDirty();
        return true;
    }

    public static boolean tryOpenPierreFestivalShop(ServerPlayer player) {
        return ActiveFestivalShop.FLOWER.open(player);
    }

    public static void startDebugFestival(ServerLevel level) {
        if (level == null) {
            return;
        }
        FestivalService.setDebugActiveFestival(FESTIVAL_ID);

        CONFIRM_STATE.clearAll();
        LAST_OUTSIDE_ENTRY.clear();
        LAST_INSIDE_ENTRY.clear();
        resetVisit();
        for (ServerPlayer player : level.players()) {
            player.getPersistentData().putBoolean(TAG_PARTICIPATING, true);
            syncHud(player, true);
        }
        FlowerDanceNpcService.requestDebugStart(level);
    }

    public static void restoreDebugFestival(ServerLevel level) {
        if (level == null) {
            return;
        }
        FestivalService.clearDebugActiveFestival(FESTIVAL_ID);
        clearRuntimeState(level);
        FlowerDanceNpcService.restore(level);
    }

    public static String debugStatus(ServerLevel level) {
        int participants = level == null ? 0 : onlineParticipants(level).size();
        return "Flower Dance: participants=" + participants
            + " partners=" + round.partners.size()
            + " pendingPlayerInvites=" + PENDING_PLAYER_INVITES.size()
            + " mainEventPhase=" + mainEventPhase.name()
            + " cutsceneDone=" + round.completed.size() + "/" + round.maleCast.size()
            + " overlayApplied=" + (level != null && FestivalMapOverlayManager.isApplied(level, OVERLAY_ID))
            + " freeze=" + FestivalService.isVenueClockPaused(FESTIVAL_ID)
            + "\n" + FlowerDanceNpcService.debugStatus(level);
    }

    private static void enterFestival(ServerPlayer player) {
        if (player.level().dimension() != ModDimensions.STARDEW_VALLEY) {
            return;
        }
        if (!FestivalService.isActiveFestivalEntryOpen(player.serverLevel(), FESTIVAL_ID)) {
            player.displayClientMessage(blockedEntryMessage(player.serverLevel()), true);
            return;
        }
        if (FestivalService.openActiveFestival(player, FESTIVAL_ID).isEmpty()) {
            player.displayClientMessage(Component.translatable("message.stardewcraft.festival.flower_dance.unavailable"), true);
            return;
        }

        bindVisit(player.serverLevel());
        player.getPersistentData().putBoolean(TAG_PARTICIPATING, true);
        syncHud(player, true);
        Vec3 target = safeInsideEntryTarget(player, Vec3.atBottomCenterOf(ENTRY_POS));
        ModTeleport.to(player, player.serverLevel(), target.x, target.y, target.z, SOUTH_YAW, 0.0F);
        LAST_INSIDE_ENTRY.put(player.getUUID(), target);
    }

    private static void tickPlayer(ServerLevel level, ServerPlayer player) {
        if (player == null || player.isSpectator()) {
            return;
        }
        boolean insideEntry = ENTRY_TRIGGER_BOUNDS.contains(player.position());
        if (isParticipant(player)) {
            syncHud(player, true);
            if (insideEntry) {
                LAST_INSIDE_ENTRY.put(player.getUUID(), player.position());
            } else if (mainEventPhase == MainEventPhase.FREE) {
                LAST_OUTSIDE_ENTRY.put(player.getUUID(), player.position());
                promptExit(player);
                moveToLastInsideEntry(level, player);
            }
            return;
        }

        if (!insideEntry) {
            LAST_OUTSIDE_ENTRY.put(player.getUUID(), player.position());
            syncHud(player, false);
            return;
        }

        LAST_INSIDE_ENTRY.put(player.getUUID(), player.position());
        syncHud(player, false);
        if (!FestivalService.isActiveFestivalEntryOpen(level, FESTIVAL_ID)) {
            player.displayClientMessage(blockedEntryMessage(level), true);
            moveToLastOutsideEntry(level, player);
            return;
        }
        promptEnter(player);
        moveToLastOutsideEntry(level, player);
    }

    private static void promptEnter(ServerPlayer player) {
        CONFIRM_STATE.prompt(player, OpenFestivalConfirmPayload.Action.ENTER);
    }

    private static void promptExit(ServerPlayer player) {
        CONFIRM_STATE.prompt(player, OpenFestivalConfirmPayload.Action.EXIT);
    }

    private static void promptStartDance(ServerPlayer player) {
        if (START_DANCE_VOTES.contains(player.getUUID())) {
            List<ServerPlayer> voters = onlineVoteParticipants(player.serverLevel(), START_DANCE_VOTE_PARTICIPANTS);
            int voteCount = voteCount(voters, START_DANCE_VOTES);
            player.displayClientMessage(Component.translatable(
                "message.stardewcraft.festival.flower_dance.start_vote_waiting", voteCount, voters.size()), true);
            return;
        }
        CONFIRM_STATE.reprompt(player, OpenFestivalConfirmPayload.Action.START_DANCE);
    }

    private static void castStartDanceVote(ServerPlayer player) {
        if (player == null || !isParticipant(player) || mainEventPhase != MainEventPhase.FREE) {
            return;
        }
        List<ServerPlayer> online = onlineParticipants(player.serverLevel());
        ActiveFestivalConfirmState.VoteProgress progress = CONFIRM_STATE.castVote(
                OpenFestivalConfirmPayload.Action.START_DANCE,
                player.getUUID(),
                online.stream().map(ServerPlayer::getUUID).toList());
        if (progress.complete()) {
            startMainEventCutscene(player.serverLevel());
            return;
        }
        List<ServerPlayer> voters = onlineVoteParticipants(player.serverLevel(), START_DANCE_VOTE_PARTICIPANTS);
        for (ServerPlayer participant : voters) {
            if (!START_DANCE_VOTES.contains(participant.getUUID())) {
                CONFIRM_STATE.prompt(participant, OpenFestivalConfirmPayload.Action.START_DANCE);
            }
            participant.displayClientMessage(Component.translatable(
                "message.stardewcraft.festival.flower_dance.start_vote_waiting",
                progress.votes(), progress.participants()), true);
        }
    }

    private static void checkStartDanceVote(ServerLevel level) {
        List<ServerPlayer> voters = onlineVoteParticipants(
                level, START_DANCE_VOTE_PARTICIPANTS);
        if (!voters.isEmpty()
                && voteCount(voters, START_DANCE_VOTES) >= voters.size()) {
            startMainEventCutscene(level);
        }
    }

    private static void startMainEventCutscene(ServerLevel level) {
        List<ServerPlayer> participants = onlineParticipants(level);
        if (participants.isEmpty()) {
            return;
        }
        if (!participants.stream().allMatch(participant ->
                ServerCutsceneTracker.canStartEvent(
                        participant, MAIN_EVENT_CUTSCENE_ID))) {
            CONFIRM_STATE.clearDialog(OpenFestivalConfirmPayload.Action.START_DANCE);
            CONFIRM_STATE.clearVote(OpenFestivalConfirmPayload.Action.START_DANCE);
            for (ServerPlayer participant : participants) {
                participant.displayClientMessage(Component.translatable(
                        "message.stardewcraft.festival.flower_dance.unavailable"), true);
            }
            return;
        }
        bindVisit(level);
        mainEventPhase = MainEventPhase.MAIN_EVENT;
        round.staged = false;
        round.maleCast.clear();
        for (var participant : participants) {
            round.maleCast.put(participant.getUUID(), PlayerStardewDataAPI.getData(participant).isMale());
            if (level.getServer().isSingleplayerOwner(participant.getGameProfile())) round.host = participant.getUUID();
        }
        round.leoPresent = com.stardew.craft.gingerisland.LeoMainlandArrival.hasMovedIn(level);
        pendingAsks.clear();
        changed(level);
        round.completed.clear();
        CONFIRM_STATE.clearDialog(OpenFestivalConfirmPayload.Action.START_DANCE);
        CONFIRM_STATE.clearVote(OpenFestivalConfirmPayload.Action.START_DANCE);
        PENDING_PLAYER_INVITES.clear();
        setSessionPhase(level, FestivalSessionPhase.MAIN_EVENT);
        broadcastFestivalMusic(level, currentFestivalMusicTrack());
        sendCutsceneState(participants);
        for (ServerPlayer participant : participants) {
            ActiveFestivalHandlers.startCutsceneOrRecover(
                    participant, MAIN_EVENT_CUTSCENE_ID);
        }
    }

    public static void onCutsceneStage(ServerPlayer player, String stage) {
        if (player == null || stage == null || !"main".equals(stage)) {
            return;
        }
        if (mainEventPhase != MainEventPhase.MAIN_EVENT || round.staged) {
            return;
        }
        round.staged = true;
        changed(player.serverLevel());
        FlowerDanceNpcService.restore(player.serverLevel());
    }

    public static void onCutsceneCompleted(ServerPlayer player, String eventId) {
        if (player == null || eventId == null) {
            return;
        }
        if (MAIN_EVENT_CUTSCENE_ID.equals(eventId) && mainEventPhase == MainEventPhase.MAIN_EVENT
            && round.maleCast.containsKey(player.getUUID())) {
            if (round.completed.add(player.getUUID())) changed(player.serverLevel());
        }
    }

    private static void advanceCompletedCutscene(ServerLevel level) {
        if (mainEventPhase == MainEventPhase.MAIN_EVENT
            && FestivalCutsceneBarrier.ready(level, round.maleCast.keySet(), round.completed, FlowerDanceService::isParticipant)) {
            mainEventPhase = MainEventPhase.ENDING;
            finishFestival(level);
        }
    }

    private static void moveToLastOutsideEntry(ServerLevel level, ServerPlayer player) {
        Vec3 target = LAST_OUTSIDE_ENTRY.get(player.getUUID());
        if (target == null || ENTRY_TRIGGER_BOUNDS.contains(target)) {
            target = pushOutsideEntry(player.position());
        }
        Vec3 safeTarget = FestivalBoundaryReturn.findSafeOutside(player, ENTRY_TRIGGER_BOUNDS, target);
        if (safeTarget != null) {
            target = safeTarget;
        }
        ModTeleport.to(player, level, target.x, target.y, target.z, player.getYRot(), player.getXRot());
        player.setDeltaMovement(Vec3.ZERO);
        player.fallDistance = 0.0F;
    }

    private static void moveToLastInsideEntry(ServerLevel level, ServerPlayer player) {
        Vec3 target = LAST_INSIDE_ENTRY.get(player.getUUID());
        if (target == null || !ENTRY_TRIGGER_BOUNDS.contains(target)) {
            target = Vec3.atBottomCenterOf(ENTRY_POS);
        }
        target = safeInsideEntryTarget(player, target);
        ModTeleport.to(player, level, target.x, target.y, target.z, player.getYRot(), player.getXRot());
        player.setDeltaMovement(Vec3.ZERO);
        player.fallDistance = 0.0F;
        LAST_INSIDE_ENTRY.put(player.getUUID(), target);
    }

    private static Vec3 pushOutsideEntry(Vec3 current) {
        return FestivalBoundaryReturn.pushOutside(ENTRY_TRIGGER_BOUNDS, current);
    }

    private static Vec3 safeInsideEntryTarget(ServerPlayer player, Vec3 preferred) {
        Vec3 target = FestivalBoundaryReturn.findSafeInside(player, ENTRY_TRIGGER_BOUNDS, preferred, Vec3.atBottomCenterOf(ENTRY_POS));
        if (target != null) {
            return target;
        }
        return FestivalBoundaryReturn.pushInside(ENTRY_TRIGGER_BOUNDS, Vec3.atBottomCenterOf(ENTRY_POS));
    }

    private static Component blockedEntryMessage(ServerLevel level) {
        String key = FestivalService.isActiveFestivalEntryClosedForToday(level, FESTIVAL_ID)
            ? "message.stardewcraft.festival.ended"
            : "message.stardewcraft.festival.flower_dance.setup";
        return Component.translatable(key);
    }

    private static void castExitVote(ServerPlayer player) {
        if (EXIT_VOTE_PARTICIPANTS.isEmpty()) {
            EXIT_VOTE_PARTICIPANTS.addAll(onlineParticipants(player.serverLevel()).stream().map(ServerPlayer::getUUID).toList());
        }
        EXIT_VOTES.retainAll(EXIT_VOTE_PARTICIPANTS);
        EXIT_VOTES.add(player.getUUID());
        checkExitVote(player.serverLevel());
    }

    private static void checkExitVote(ServerLevel level) {
        List<ServerPlayer> voters = onlineVoteParticipants(level, EXIT_VOTE_PARTICIPANTS);
        if (voters.isEmpty()) {
            return;
        }
        int voteCount = voteCount(voters, EXIT_VOTES);
        if (voteCount >= voters.size()) {
            finishFestival(level);
            return;
        }
        for (ServerPlayer participant : voters) {
            if (!EXIT_VOTES.contains(participant.getUUID())) {
                CONFIRM_STATE.prompt(participant, OpenFestivalConfirmPayload.Action.EXIT);
            }
            participant.displayClientMessage(Component.translatable(
                "message.stardewcraft.festival.exit_vote_waiting", voteCount, voters.size()), true);
        }
    }

    private static void finishFestival(ServerLevel level) {
        List<ServerPlayer> participants = onlineParticipants(level);
        setSessionPhase(level, FestivalSessionPhase.ENDING);

        if (!participants.isEmpty()) {
            FestivalService.applyExitTime(level, FESTIVAL_ID);
        }
        for (ServerPlayer participant : participants) {
            participant.getPersistentData().putBoolean(TAG_PARTICIPATING, false);
            syncHud(participant, false);
            FestivalHomecoming.sendHome(participant, FESTIVAL_ID);
        }
        CONFIRM_STATE.clearAll();
        resetVisit();
        FlowerDanceNpcService.restore(level);
        FestivalService.endFestival(level, FESTIVAL_ID);
        if (!participants.isEmpty()) {
            FestivalService.syncExitClock();
        }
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

    private static boolean hasOnlineParticipant(ServerLevel level) {
        return level != null && level.players().stream().anyMatch(FlowerDanceService::isParticipant);
    }

    private static boolean hasCurrentSessionParticipant(ServerLevel level) {
        return currentFlowerDanceSession(level)
            .map(session -> !session.participants().isEmpty())
            .orElse(false);
    }

    private static Optional<FestivalSessionState> currentFlowerDanceSession(ServerLevel level) {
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

    private static List<ServerPlayer> onlineParticipants(ServerLevel level) {
        if (level == null) {
            return List.of();
        }
        return level.players().stream()
            .filter(FlowerDanceService::isParticipant)
            .sorted(Comparator.comparing(ServerPlayer::getScoreboardName, String.CASE_INSENSITIVE_ORDER))
            .toList();
    }

    private static List<ServerPlayer> onlineVoteParticipants(ServerLevel level, Set<UUID> participantIds) {
        if (level == null || participantIds.isEmpty()) {
            return List.of();
        }
        return level.players().stream()
            .filter(player -> participantIds.contains(player.getUUID()))
            .filter(FlowerDanceService::isParticipant)
            .sorted(Comparator.comparing(ServerPlayer::getScoreboardName, String.CASE_INSENSITIVE_ORDER))
            .toList();
    }

    private static List<ServerPlayer> onlineSnapshotParticipants(ServerLevel level, Set<UUID> participantIds) {
        if (level == null || participantIds.isEmpty()) {
            return List.of();
        }
        return level.players().stream()
            .filter(player -> participantIds.contains(player.getUUID()))
            .filter(FlowerDanceService::isParticipant)
            .sorted(Comparator.comparing(ServerPlayer::getScoreboardName, String.CASE_INSENSITIVE_ORDER))
            .toList();
    }

    private static void tickMainEvent(ServerLevel level) {
        if (mainEventPhase != MainEventPhase.MAIN_EVENT) {
            return;
        }
        if (onlineParticipants(level).isEmpty()) {
            if (!hasCurrentSessionParticipant(level)) {
                finishFestival(level);
            }
            return;
        }
        if (onlineSnapshotParticipants(level, round.maleCast.keySet()).isEmpty()) {
            if (!hasCurrentSessionParticipant(level)) {
                finishFestival(level);
            }
        }
    }

    private static void sendCutsceneState(List<ServerPlayer> participants) {
        var payload = cutsceneState();
        for (ServerPlayer participant : participants) {
            PacketDistributor.sendToPlayer(participant, payload);
        }
    }

    private static FlowerDanceCutsceneStatePayload cutsceneState() {

        var sourcePlayers = round.maleCast.keySet().stream().sorted(Comparator.comparing(UUID::toString)).toList();
        List<FlowerDanceCutsceneClientState.DancePair> sourcePairs = new ArrayList<>();
        Set<UUID> pairedPlayers = new LinkedHashSet<>();
        Set<String> occupiedNpcs = new LinkedHashSet<>();

        for (UUID playerId : sourcePlayers) {
            if (pairedPlayers.contains(playerId)) {
                continue;
            }
            Partner selection = round.partners.get(playerId);
            if (selection == null) {
                continue;
            }
            if (selection.kind() == Partner.Kind.NPC) {
                String npcId = canonical(selection.npcId());
                if (!canAskNpcToDance(npcId) || occupiedNpcs.contains(npcId)) {
                    continue;
                }
                occupiedNpcs.add(npcId);
                pairedPlayers.add(playerId);
                sourcePairs.add(pairForPlayerAndNpc(playerId, npcId));
                continue;
            }
            UUID partnerId = selection.playerId();
            if (partnerId == null || pairedPlayers.contains(partnerId) || !round.maleCast.containsKey(partnerId)) {
                continue;
            }
            pairedPlayers.add(playerId);
            pairedPlayers.add(partnerId);
            sourcePairs.add(pairForPlayers(playerId, partnerId));
        }

        // Stardew assigns the host farmer number 1 when centering the player pairs.
        if (round.host != null) {
            sourcePairs.sort(Comparator.comparing(pair -> !round.host.equals(pair.femaleSide().playerId())
                && !round.host.equals(pair.maleSide().playerId())));
        }
        List<DefaultDancePair> availableDefaultPairs = DEFAULT_DANCE_PAIRS.stream()
            .filter(defaultPair -> !occupiedNpcs.contains(defaultPair.femaleNpcId()) && !occupiedNpcs.contains(defaultPair.maleNpcId()))
            .toList();
        for (DefaultDancePair defaultPair : availableDefaultPairs) {
            if (sourcePairs.size() >= DEFAULT_DANCE_PAIRS.size()) {
                break;
            }
            occupiedNpcs.add(defaultPair.femaleNpcId());
            occupiedNpcs.add(defaultPair.maleNpcId());
            sourcePairs.add(new FlowerDanceCutsceneClientState.DancePair(
                FlowerDanceCutsceneClientState.Partner.npc(defaultPair.femaleNpcId()),
                FlowerDanceCutsceneClientState.Partner.npc(defaultPair.maleNpcId())
            ));
        }

        List<FlowerDanceCutsceneClientState.DancePair> displayPairs = sourceOrderedDisplayPairs(sourcePairs);
        var farmerOrder = new ArrayList<>(sourcePlayers);
        if (round.host != null && farmerOrder.remove(round.host)) farmerOrder.addFirst(round.host);
        int year = boundSession != null ? boundSession.year() : StardewTimeManager.get().getCurrentYear();
        var audience = FlowerDancePositions.audience(year, round.leoPresent,
            occupiedNpcs, farmerOrder, pairedPlayers);
        return new FlowerDanceCutsceneStatePayload(displayPairs, audience);
    }

    private static List<FlowerDanceCutsceneClientState.DancePair> sourceOrderedDisplayPairs(List<FlowerDanceCutsceneClientState.DancePair> sourcePairs) {
        List<FlowerDanceCutsceneClientState.DancePair> display = new ArrayList<>();
        boolean addLeft = true;
        for (FlowerDanceCutsceneClientState.DancePair pair : sourcePairs) {
            if (addLeft) {
                display.add(0, pair);
            } else {
                display.add(pair);
            }
            addLeft = !addLeft;
        }
        return display;
    }

    private static FlowerDanceCutsceneClientState.DancePair pairForPlayerAndNpc(UUID playerId, String npcId) {
        FlowerDanceCutsceneClientState.Partner player = FlowerDanceCutsceneClientState.Partner.player(playerId);
        FlowerDanceCutsceneClientState.Partner npc = FlowerDanceCutsceneClientState.Partner.npc(npcId);
        if (FEMALE_DANCEABLE_NPC_IDS.contains(npcId)) {
            return new FlowerDanceCutsceneClientState.DancePair(npc, player);
        }
        return new FlowerDanceCutsceneClientState.DancePair(player, npc);
    }

    private static FlowerDanceCutsceneClientState.DancePair pairForPlayers(UUID firstPlayerId, UUID secondPlayerId) {
        if (round.maleCast.get(secondPlayerId)) {
            return new FlowerDanceCutsceneClientState.DancePair(
                FlowerDanceCutsceneClientState.Partner.player(firstPlayerId),
                FlowerDanceCutsceneClientState.Partner.player(secondPlayerId)
            );
        }
        return new FlowerDanceCutsceneClientState.DancePair(
            FlowerDanceCutsceneClientState.Partner.player(secondPlayerId),
            FlowerDanceCutsceneClientState.Partner.player(firstPlayerId)
        );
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

    private static void syncHud(ServerPlayer player, boolean hidden) {
        syncHud(player, hidden, false);
    }

    private static void forceSyncHud(ServerPlayer player, boolean hidden) {
        syncHud(player, hidden, true);
    }

    private static void syncHud(ServerPlayer player, boolean hidden, boolean force) {
        boolean current = player.getPersistentData().getBoolean(TAG_HUD_HIDDEN);
        if (!force && current == hidden) {
            return;
        }
        player.getPersistentData().putBoolean(TAG_HUD_HIDDEN, hidden);
        PacketDistributor.sendToPlayer(player, new FestivalHudStatePayload(hidden));
        syncFestivalMusic(player, hidden ? currentFestivalMusicTrack() : FestivalMusicStatePayload.RELEASE);
    }

    private static void broadcastFestivalMusic(ServerLevel level, String track) {
        for (ServerPlayer participant : onlineParticipants(level)) {
            syncFestivalMusic(participant, track);
        }
    }

    private static void syncFestivalMusic(ServerPlayer player, String track) {
        PacketDistributor.sendToPlayer(player, new FestivalMusicStatePayload(track));
    }

    private static String currentFestivalMusicTrack() {
        return mainEventPhase == MainEventPhase.MAIN_EVENT
            ? FestivalMusicStatePayload.FLOWER_DANCE
            : FestivalMusicStatePayload.EVENT1;
    }

    private static void clearRuntimeState(ServerLevel level) {
        for (ServerPlayer player : level.players()) {
            if (isParticipant(player)) {
                player.getPersistentData().putBoolean(TAG_PARTICIPATING, false);
            }
            syncHud(player, false);
        }
        CONFIRM_STATE.clearAll();
        LAST_OUTSIDE_ENTRY.clear();
        LAST_INSIDE_ENTRY.clear();
        resetVisit();

        FlowerDanceNpcService.restore(level);
    }

    private static void resetVisit() {
        round = new FlowerDanceRound();
        boundSession = null;
        mainEventPhase = MainEventPhase.FREE;
        PENDING_PLAYER_INVITES.clear();
        pendingAsks.clear();
    }

    private static void bindVisit(ServerLevel level) {
        if (FestivalService.isDebugActiveFestival(FESTIVAL_ID)) return;
        var session = currentFlowerDanceSession(level).orElse(null);
        if (session == boundSession) return;
        resetVisit();
        CONFIRM_STATE.clearAll();
        boundSession = session;
        if (session != null && session.flowerDance() != null) {
            round = session.flowerDance();
            if (session.phase() == FestivalSessionPhase.MAIN_EVENT) mainEventPhase = MainEventPhase.MAIN_EVENT;
        }
    }

    private static void changed(ServerLevel level) {
        if (boundSession != null && !boundSession.unreadableFlowerDance()) {
            boundSession.setFlowerDance(round);
            FestivalWorldData.get(level).setDirty();
        }
    }

    private static boolean isActiveFlowerDanceDay() {
        return FestivalService.getActiveFestivalToday()
            .filter(definition -> FESTIVAL_ID.equals(definition.id()))
            .isPresent();
    }

    private static void cancelPendingPlayerInvitesFor(UUID playerId) {
        if (playerId == null || PENDING_PLAYER_INVITES.isEmpty()) {
            return;
        }
        var server = net.neoforged.neoforge.server.ServerLifecycleHooks.getCurrentServer();
        PENDING_PLAYER_INVITES.entrySet().removeIf(entry -> {
            boolean involved = playerId.equals(entry.getValue().senderId()) || playerId.equals(entry.getValue().targetId());
            if (involved) closeProposal(server, entry.getValue());
            return involved;
        });
    }

    private record PendingPlayerInvite(UUID inviteId, UUID senderId, UUID targetId, long createdTick) {
    }

    private record DefaultDancePair(String femaleNpcId, String maleNpcId) {
    }

    private enum MainEventPhase {
        FREE,
        MAIN_EVENT,
        ENDING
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
