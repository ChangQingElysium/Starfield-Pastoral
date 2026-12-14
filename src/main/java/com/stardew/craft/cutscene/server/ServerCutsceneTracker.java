package com.stardew.craft.cutscene.server;

import com.stardew.craft.block.decor.WoodlandMemorialBlock;

import com.mojang.logging.LogUtils;
import com.stardew.craft.cutscene.data.CutsceneTriggerLocations;
import com.stardew.craft.cutscene.data.EventData;
import com.stardew.craft.cutscene.data.EventRegistry;
import com.stardew.craft.cutscene.data.KrobusCove;
import com.stardew.craft.cutscene.network.TriggerEventPayload;
import com.stardew.craft.festival.ActiveFestivalHandlers;
import com.stardew.craft.festival.SpiritEveFestivalService;
import com.stardew.craft.warp.ModTeleport;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.TicketType;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.GameType;
import com.stardew.craft.port.net.neoforged.neoforge.network.PacketDistributor;
import org.slf4j.Logger;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ThreadLocalRandom;

/**
 * 服务端侧记录当前正在观看 cutscene 的玩家。
 * 用于在事件期间禁止方块破坏/放置/实体交互等行为。
 * 同时把真实玩家临时切到旁观模式，避免剧情播放时被攻击、淹死、烧死或摔死。
 *
 * 注意：客户端完成事件后会通过 {@link com.stardew.craft.cutscene.network.MarkEventSeenPayload}
 * 回调服务端，届时会清除对应玩家的活动状态。
 */
public final class ServerCutsceneTracker {
    private static final String RETURN_GAME_MODE = "stardewcraft_cutscene_return_game_mode";
    private static final Logger LOGGER = LogUtils.getLogger();
    private static final long SESSION_TIMEOUT_TICKS = 20L * 60L * 20L;
    private static final TicketType<ChunkPos> COVE_VIEW = TicketType.create("stardewcraft_krobus_cove",
            java.util.Comparator.comparingLong(ChunkPos::toLong), 40);

    private static final Map<UUID, State> ACTIVE = new ConcurrentHashMap<>();

    private static final class State {
        private final GameType originalGameMode;
        private final ResourceKey<Level> originalDimension;
        private final double x;
        private final double y;
        private final double z;
        private final float yaw;
        private final float pitch;
        private final String eventId;
        private final long sessionId;
        private long timeoutAt;
        private long waitingSince;
        private UUID grandpaFarm;
        private int shrineCandles;
        private final FestivalPlaybackGates gates;
        // A manually launched scene is private unless started by the festival coordinator.
        private Object festivalGroup = this;
        private final CutsceneActionManifest actionManifest;
        private final CutsceneActionManifest.AuthorizationState actionState;
        private boolean restoreOriginalPosition = true;

        private State(ServerPlayer player, GameType originalGameMode, EventData event, long sessionId) {
            this.originalGameMode = originalGameMode;
            this.originalDimension = player.level().dimension();
            var porch = com.stardew.craft.npc.runtime.NpcMarriage.CEREMONY.equals(event.id())
                    ? WeddingProcession.porch(player) : null;
            this.x = porch == null ? player.getX() : porch.getX() + 0.5;
            this.y = porch == null ? player.getY() : porch.getY();
            this.z = porch == null ? player.getZ() : porch.getZ() + 0.5;
            this.yaw = porch == null ? player.getYRot() : 0;
            this.pitch = porch == null ? player.getXRot() : 0;
            this.eventId = event.id();
            this.sessionId = sessionId;
            // Cutscenes are allowed to pause the Stardew simulation. Their watchdog must use the
            // real server clock or an unresponsive client could keep the shared world paused forever.
            this.timeoutAt = player.server.getTickCount() + SESSION_TIMEOUT_TICKS;
            this.gates = new FestivalPlaybackGates(event.rawCommands());
            this.actionManifest = CutsceneActionManifest.from(event,
                    com.stardew.craft.player.PlayerDataManager.getPlayerData(player)::hasMailFlag);
            this.actionState = actionManifest.newState();
        }
    }

    private ServerCutsceneTracker() {}

    /** 启动一个事件：记录玩家为活动状态并向其发送触发包。 */
    public static boolean startEvent(ServerPlayer player, String eventId) {
        EventData event = EventRegistry.getById(eventId);
        if (event == null) {
            LOGGER.warn("Cannot start unknown cutscene '{}' for {}", eventId, player.getName().getString());
            return false;
        }
        return beginAuthorized(player, event);
    }

    public static boolean startFestivalEvent(ServerPlayer player, String eventId) {
        if (!startEvent(player, eventId)) return false;
        var state = ACTIVE.get(player.getUUID());
        if (state != null) {
            var level = player.serverLevel();
            state.festivalGroup = ActiveFestivalHandlers.getParticipating(player)
                .filter(handler -> !com.stardew.craft.festival.FestivalService.isDebugActiveFestival(handler.festivalId()))
                .flatMap(handler -> com.stardew.craft.festival.FestivalWorldData.get(level).getSession(handler.festivalId()))
                .<Object>map(session -> session).orElse(level);
        }
        return true;
    }

    public static void withdrawFestivalViewer(ServerPlayer player, com.stardew.craft.festival.FestivalSessionState visit) {
        if (player == null) return;
        var state = ACTIVE.get(player.getUUID());
        if (state == null || state.festivalGroup != visit) return;
        state.restoreOriginalPosition = false;
        com.stardew.craft.festival.WinterStarFestivalService.onViewerWithdrawn(player, state.eventId);
        clear(player);
        PacketDistributor.sendToPlayer(player, new com.stardew.craft.cutscene.network.AbortCutscenePayload(state.eventId, state.sessionId));
    }

    public static void withdrawRaccoonViewer(ServerPlayer player) {
        if (player == null) return;
        var state = ACTIVE.get(player.getUUID());
        if (state == null || !com.stardew.craft.communitycenter.state.FarmTownHistory.RACCOON_SONG.equals(state.eventId)) return;
        clear(player);
        PacketDistributor.sendToPlayer(player, new com.stardew.craft.cutscene.network.AbortCutscenePayload(state.eventId, state.sessionId));
    }

    /** Non-mutating preflight used before a shared festival changes its global phase. */
    public static boolean canStartEvent(ServerPlayer player, String eventId) {
        return player != null
                && eventId != null
                && EventRegistry.getById(eventId) != null
                && !ACTIVE.containsKey(player.getUUID());
    }

    /** Validate a client-detected enter-area trigger and start it only when server state agrees. */
    public static boolean requestEnterAreaEvent(ServerPlayer player, String eventId) {
        if (ACTIVE.containsKey(player.getUUID()) || ActiveFestivalHandlers.isParticipant(player)
                || com.stardew.craft.weather.WeatherManager.isGreenRainAt(player.serverLevel(), player.blockPosition())) {
            return false;
        }
        EventData event = EventRegistry.getById(eventId);
        if (event == null || event.trigger() == null || !"enter_area".equals(event.trigger().type())) {
            LOGGER.warn("Rejected invalid enter-area cutscene request '{}' from {}",
                    eventId, player.getName().getString());
            return false;
        }
        // The temporary Spirit's Eve town owns arrival. An ordinary Town event can
        // otherwise put a first-year visitor into spectator mode over the entrance question.
        if ("town".equalsIgnoreCase(event.trigger().location())
                && player.level().dimension() == com.stardew.craft.core.ModDimensions.STARDEW_VALLEY
                && SpiritEveFestivalService.ownsTownArrival()) {
            return false;
        }
        if ("forest".equalsIgnoreCase(event.trigger().location())
                && player.level().dimension() == com.stardew.craft.core.ModDimensions.STARDEW_VALLEY
                && com.stardew.craft.festival.FestivalOfIceService.ownsForestArrival()) {
            return false;
        }
        if (EventSeenData.get(player.serverLevel()).hasSeen(player.getUUID(), event.id())
                || !CutsceneTriggerLocations.contains(player, event.trigger())
                || !ServerPreconditionEvaluator.evaluate(player, player.serverLevel(), event.preconditions())) {
            return false;
        }
        return beginAuthorized(player, event);
    }

    private static boolean beginAuthorized(ServerPlayer player, EventData event) {
        if (HouseholdFarmVisit.KENT.equals(event.id()) || HouseholdFarmVisit.GUNTHER.equals(event.id())
                || com.stardew.craft.farm.GrandpaEvaluation.isFamilyEvent(event.id())
                || ((HouseholdFarmVisit.COMMUNITY_TOUR.equals(event.id())
                    || com.stardew.craft.npc.runtime.TownCeremonyAwards.isCeremony(event.id()))
                    && com.stardew.craft.farm.FarmInstanceRegistry.get(player.server).getFarmForPlayer(player.getUUID()) != null)) {
            var visit = HouseholdFarmVisit.invitation(player, event.id());
            if (visit == null || !beginAuthorized(player, event, visit)) return false;
            HouseholdFarmVisit.inviteFarmhands(player, visit);
            return true;
        }
        return beginAuthorized(player, event, null);
    }

    static boolean beginAuthorized(ServerPlayer player, EventData event, HouseholdFarmVisit.Visit visit) {
        if (ACTIVE.containsKey(player.getUUID())) {
            LOGGER.warn("Cannot start cutscene '{}' for {} while another session is active",
                    event.id(), player.getName().getString());
            return false;
        }
        recoverGameMode(player);
        GameType original = player.gameMode.getGameModeForPlayer();
        long sessionId = nextSessionId();
        State state = new State(player, original, event, sessionId);
        if (ACTIVE.putIfAbsent(player.getUUID(), state) != null) {
            return false;
        }
        if (!com.stardew.craft.interior.PamHouse.prepareScene(player, event.id())
                || (visit != null && !HouseholdFarmVisit.prepare(player, visit))
                || !FarmArrivalScene.prepare(player, event.trigger() == null ? null : event.trigger().type(), event.id())
                || ("haley_charity_cakewalk".equals(event.id()) && !QuestItemDelivery.CAKE.accept(player))
                || (JodiDinner.isDinner(event.id()) && !JodiDinner.acceptFish(player))) {
            ACTIVE.remove(player.getUUID(), state);
            return false;
        }
        if (WoodlandMemorialBlock.EVENT.equals(event.id())) {
            if (!WoodlandMemorialBlock.install(player.serverLevel())) {
                ACTIVE.remove(player.getUUID(), state);
                return false;
            }
            EventSeenData.get(player.serverLevel()).addWorldState(WoodlandMemorialBlock.WORLD_STATE);
        }
        if ("willy_fishing_rod".equals(event.id())) {
            var friendships = com.stardew.craft.npc.runtime.NpcFriendshipDataManager.get(player.serverLevel());
            friendships.getOrCreate(player.getUUID(), "willy");
            friendships.setDirty();
            com.stardew.craft.quest.StardewQuestEvents.fireNpcSocialized(player, "willy");
        }
        SamConcert.rememberVisit(player, event.id());
        protectPlayer(player);
        if (original != GameType.SPECTATOR) {
            player.getPersistentData().putInt(RETURN_GAME_MODE, original.getId());
            player.setGameMode(GameType.SPECTATOR);
        }
        if (isKrobusCoveViewer(player)) loadKrobusCove(player);
        if (com.stardew.craft.npc.runtime.NpcMarriage.CEREMONY.equals(event.id()) && WeddingProcession.send(player, sessionId)) {
            state.festivalGroup = WeddingProcession.group(player);
            return true;
        }
        if (com.stardew.craft.festival.desert.DesertFestivalMakeoverService.EMILY_EVENT.equals(event.id())) {
            var time = com.stardew.craft.time.StardewTimeManager.get();
            int seed = com.stardew.craft.util.StardewDeterministicRandom.createSeedFromDoubles(
                    time.getAbsoluteDay(), player.serverLevel().getSeed() / 2L, time.getCurrentYear(), 0, 0);
            PacketDistributor.sendToPlayer(player,
                    new com.stardew.craft.cutscene.network.DesertMakeoverPlaybackPayload(sessionId, seed));
            return true;
        }
        if (visit != null) {
            if (com.stardew.craft.farm.GrandpaEvaluation.isFamilyEvent(event.id())
                    && player.getUUID().equals(visit.host().profile().getId())) {
                state.grandpaFarm = visit.farmId();
                state.shrineCandles = visit.candles();
            }
            PacketDistributor.sendToPlayer(player, new com.stardew.craft.cutscene.network.FarmVisitPayload(event.id(), sessionId, visit.host()));
            return true;
        }
        PacketDistributor.sendToPlayer(player, new TriggerEventPayload(event.id(), sessionId,
                java.util.List.copyOf(com.stardew.craft.npc.runtime.NpcDialogueEventData.get(player.server)
                        .answeredDialogueIds(player.getUUID()))));
        return true;
    }

    public static boolean authorizeAction(
            ServerPlayer player,
            long sessionId,
            String eventId,
            int commandToken,
            String action,
            String value
    ) {
        State state = validState(player, sessionId, eventId);
        if (state == null) {
            return false;
        }
        synchronized (state) {
            return state.gates.permits(commandToken) && state.actionManifest.authorize(state.actionState, commandToken, action, value);
        }
    }

    public static void lightGrandpaCandles(ServerPlayer player) {
        var state = ACTIVE.get(player.getUUID());
        if (state == null || state.grandpaFarm == null || !com.stardew.craft.farm.GrandpaEvaluation.LIGHT_CANDLES.equals(state.eventId)) return;
        var farms = com.stardew.craft.farm.FarmInstanceRegistry.get(player.server);
        var farm = farms.getFarmByInstanceId(state.grandpaFarm);
        if (farm == null || farm.grandpaCandles() != 0 || farm.grandpaReevaluation()) return;
        farm.lightGrandpaCandles(state.shrineCandles);
        farms.setDirty();
        com.stardew.craft.farm.GrandpaShrine.syncCandles(player.serverLevel(), farm, true);
    }

    public static void finishGrandpaVisit(ServerPlayer player) {
        State state = ACTIVE.get(player.getUUID());
        if (state == null || state.grandpaFarm == null) return;
        var farms = com.stardew.craft.farm.FarmInstanceRegistry.get(player.server);
        var farm = farms.getFarmByInstanceId(state.grandpaFarm);
        if (farm != null) {
            if (com.stardew.craft.farm.GrandpaEvaluation.REEVALUATION.equals(state.eventId)) {
                farm.finishGrandpaReevaluation();
                EventSeenData.get(player.serverLevel()).clearSeen(player.getUUID(), com.stardew.craft.farm.GrandpaEvaluation.LIGHT_CANDLES);
            } else farm.finishGrandpaEvaluation();
            farms.setDirty();
        }
    }

    public static boolean isPlaying(ServerPlayer player, long sessionId, String eventId) {
        return validState(player, sessionId, eventId) != null;
    }

    public static boolean isKrobusCoveViewer(ServerPlayer player) {
        State state = ACTIVE.get(player.getUUID());
        return state != null && KrobusCove.EVENT.equals(state.eventId)
                && player.level().dimension() == com.stardew.craft.core.ModDimensions.STARDEW_VALLEY;
    }

    private static void loadKrobusCove(ServerPlayer player) {
        player.serverLevel().getChunkSource().addRegionTicket(COVE_VIEW, KrobusCove.VIEW,
                com.stardew.craft.interior.door.CabinDoorViews.RADIUS + 1, KrobusCove.VIEW);
    }

    public static boolean authorizeCompletion(ServerPlayer player, long sessionId, String eventId) {
        State state = validState(player, sessionId, eventId);
        if (state == null || !state.gates.finished()
                || !com.stardew.craft.festival.WinterStarFestivalService.canFinishReturnGift(player, eventId)) return false;
        if (com.stardew.craft.farm.MarlonSlimeVisit.EVENT.equals(eventId))
            return com.stardew.craft.farm.MarlonSlimeVisit.received(player);
        if (com.stardew.craft.item.cosmetic.EmilyClothingGift.EVENT.equals(eventId))
            return com.stardew.craft.item.cosmetic.EmilyClothingGift.received(player);
        return !"marnie_cave_carrot_delivery".equals(eventId)
                || com.stardew.craft.player.PlayerDataManager.getPlayerData(player)
                        .hasMailFlag(QuestItemDelivery.CARROT.receipt);
    }

    public static void arriveAtFestivalGate(ServerPlayer player, long sessionId, String eventId, int token, String gate) {
        State state = validState(player, sessionId, eventId);
        if (state != null && state.gates.arrive(token, gate)) {
            state.waitingSince = player.server.getTickCount();
            updateFestivalGate(player, state);
        }
    }

    private static void updateFestivalGate(ServerPlayer viewer, State state) {
        int index = state.gates.index();
        var peers = new java.util.LinkedHashMap<ServerPlayer, State>();
        int ready = 0;
        for (var player : viewer.server.getPlayerList().getPlayers()) {
            State peer = ACTIVE.get(player.getUUID());
            if (peer == null || peer.festivalGroup != state.festivalGroup || !peer.eventId.equals(state.eventId)
                || player.serverLevel() != viewer.serverLevel() || player.hasDisconnected()) continue;
            peers.put(player, peer);
            if (peer.gates.readyFor(index)) ready++;
        }
        for (var entry : peers.entrySet()) {
            State peer = entry.getValue();
            if (!peer.gates.waiting() || peer.gates.index() != index) continue;
            int token = peer.gates.token();
            if (peer.gates.update(ready, peers.size())) {
                if (!peer.gates.waiting()) peer.timeoutAt += viewer.server.getTickCount() - peer.waitingSince;
                PacketDistributor.sendToPlayer(entry.getKey(), new com.stardew.craft.cutscene.network.FestivalGateStatusPayload(
                    peer.sessionId, token, ready, peers.size()));
            }
        }
    }

    /** Release a matching session without marking its event as seen or applying completion hooks. */
    public static boolean abortSession(ServerPlayer player, long sessionId, String eventId) {
        if (validState(player, sessionId, eventId) == null) {
            return false;
        }
        LOGGER.warn("Client aborted cutscene '{}' for {}",
                eventId, player.getName().getString());
        clear(player);
        return true;
    }

    private static State validState(ServerPlayer player, long sessionId, String eventId) {
        State state = ACTIVE.get(player.getUUID());
        if (state == null || state.sessionId != sessionId || !state.eventId.equals(eventId)) {
            return null;
        }
        if (!state.gates.waiting() && player.server.getTickCount() > state.timeoutAt) {
            failActiveEvent(player, "authorization timeout");
            return null;
        }
        return state;
    }

    /** Island scenes are written relative to this anchor; its origin is the visited island copy's offset. */
    private static final String ISLAND_ORIGIN = "ginger_island_origin";

    /**
     * Moves the spectating viewer to a distant camera shot so the client loads and builds the chunks
     * it films. Only coordinates written as a camera in this event are accepted, and only while the
     * original position will be restored when the event ends. A shot anchored to the island origin
     * sends its written offsets; the server resolves them against the copy the event started in
     * (zero on the authored island, valley included). Other anchors are not known here and are refused.
     */
    public static boolean moveViewerToCamera(ServerPlayer player, long sessionId, String eventId, String value) {
        State state = validState(player, sessionId, eventId);
        if (state == null || !state.restoreOriginalPosition || player.level().dimension() != state.originalDimension) {
            return false;
        }
        EventData event = EventRegistry.getById(eventId);
        if (event == null) return false;
        var origin = net.minecraft.core.BlockPos.ZERO;
        if (!containsCamera(event.rawCommands(), value, null)) {
            if (!containsCamera(event.rawCommands(), value, ISLAND_ORIGIN)) return false;
            origin = com.stardew.craft.gingerisland.IslandInstanceSlots.translation(player.serverLevel(),
                    net.minecraft.core.BlockPos.containing(state.x, state.y, state.z));
        }
        var feet = value.split(",");
        ModTeleport.to(player, player.serverLevel(), Double.parseDouble(feet[0]) + origin.getX(),
                Double.parseDouble(feet[1]) + origin.getY(), Double.parseDouble(feet[2]) + origin.getZ(),
                player.getYRot(), player.getXRot());
        return true;
    }

    /** A non-relative, untargeted camera at {@code value}, written with {@code anchor} (null: no anchor). */
    private static boolean containsCamera(Iterable<? extends com.google.gson.JsonElement> commands, String value, String anchor) {
        if (commands == null) return false;
        for (var element : commands) {
            if (!element.isJsonObject()) continue;
            var command = element.getAsJsonObject();
            String type = command.has("cmd") ? command.get("cmd").getAsString() : "";
            String written = command.has("anchor") ? command.get("anchor").getAsString() : null;
            if ("camera".equals(type) && java.util.Objects.equals(written, anchor) && !command.has("target_anchor")
                    && !(command.has("relative") && command.get("relative").getAsBoolean())
                    && value.equals(coordinate(command, "x") + "," + coordinate(command, "y") + "," + coordinate(command, "z"))) {
                return true;
            }
            if (command.has("commands") && command.get("commands").isJsonArray()
                    && containsCamera(command.getAsJsonArray("commands"), value, anchor)) return true;
            if (command.has("choices") && command.get("choices").isJsonArray()) {
                for (var choice : command.getAsJsonArray("choices")) {
                    if (choice.isJsonObject() && choice.getAsJsonObject().has("commands")
                            && containsCamera(choice.getAsJsonObject().getAsJsonArray("commands"), value, anchor)) return true;
                }
            }
        }
        return false;
    }

    private static double coordinate(com.google.gson.JsonObject command, String key) {
        return command.has(key) ? command.get(key).getAsDouble() : 0.0;
    }

    public static void markServerMovedPlayer(ServerPlayer player) {
        State state = ACTIVE.get(player.getUUID());
        if (state != null) {
            state.restoreOriginalPosition = false;
        }
    }

    /** 清除玩家的活动状态。 */
    public static void clear(ServerPlayer player) {
        State state = ACTIVE.remove(player.getUUID());
        if (state == null) {
            return;
        }

        if (com.stardew.craft.npc.runtime.NpcMarriage.CEREMONY.equals(state.eventId)) WeddingProcession.released(player);
        protectPlayer(player);
        if (state.restoreOriginalPosition) {
            if (HouseholdFarmVisit.COMMUNITY_TOUR.equals(state.eventId))
                com.stardew.craft.event.InteriorPortalInteractionEvents.clearInteriorState(player);
            net.minecraft.server.level.ServerLevel originalLevel = player.server.getLevel(state.originalDimension);
            if (originalLevel != null) {
                ModTeleport.to(player, originalLevel, state.x, state.y, state.z, state.yaw, state.pitch);
            }
        }
        if (player.gameMode.getGameModeForPlayer() == GameType.SPECTATOR) {
            player.setGameMode(state.originalGameMode != null ? state.originalGameMode : GameType.SURVIVAL);
        }
        player.getPersistentData().remove(RETURN_GAME_MODE);
        player.setDeltaMovement(0.0D, 0.0D, 0.0D);
        player.fallDistance = 0.0f;
        player.invulnerableTime = Math.max(player.invulnerableTime, 40);
        SamConcert.clearVisit(player);
        if (com.stardew.craft.secretnote.SecretNoteStoryTriggerService.EVENT.equals(state.eventId))
            com.stardew.craft.secretnote.SecretNoteStoryTriggerService.settlePendingReward(player);
        com.stardew.craft.gingerisland.WillyRepairNight.finish(player, state.eventId);
    }

    /** 清除玩家的活动状态；用于无法安全访问 ServerPlayer 实例的兜底路径。 */
    public static void clear(UUID playerId) {
        ACTIVE.remove(playerId);
    }

    /** An integrated-server save can capture the temporary spectator mode before the logout callback. */
    public static void recoverGameMode(ServerPlayer player) {
        var data = player.getPersistentData();
        if (isActive(player.getUUID()) || !data.contains(RETURN_GAME_MODE, Tag.TAG_INT)) return;
        if (player.isSpectator()) {
            player.setGameMode(GameType.byId(data.getInt(RETURN_GAME_MODE)));
        }
        data.remove(RETURN_GAME_MODE);
    }

    /** 剧情期间持续清掉环境危险的积累状态。 */
    public static void tickProtection(ServerPlayer player) {
        State state = ACTIVE.get(player.getUUID());
        if (state == null) {
            return;
        }
        if (!state.gates.waiting() && player.server.getTickCount() > state.timeoutAt) {
            failActiveEvent(player, "playback timeout");
            return;
        }
        if (state.gates.waiting()) updateFestivalGate(player, state);
        if (player.server.getTickCount() % 20 == 0 && isKrobusCoveViewer(player)) loadKrobusCove(player);
        protectPlayer(player);
    }

    /**
     * Releases a cutscene that cannot complete and advances any shared festival
     * waiting for that participant. Clearing only the tracker would leave the
     * festival's global interaction lock active forever.
     */
    public static boolean failActiveEvent(ServerPlayer player, String reason) {
        if (player == null) {
            return false;
        }
        State state = ACTIVE.get(player.getUUID());
        if (state == null) {
            return false;
        }
        String eventId = state.eventId;
        LOGGER.warn("Aborting cutscene session '{}' for {}: {}",
                eventId, player.getName().getString(), reason == null ? "unavailable" : reason);
        clear(player);
        com.stardew.craft.festival.ActiveFestivalHandlers
                .onCutsceneUnavailable(player, eventId);
        return true;
    }

    public static void onDisconnect(ServerPlayer player) {
        WeddingProcession.disconnected(player);
        State state = ACTIVE.get(player.getUUID());
        if (state != null) {
            clear(player);
            // A disconnect is not a completed viewing. Festival handlers resume from their saved state.
        }
    }

    /** 判断玩家当前是否处于 cutscene 中。 */
    public static boolean isActive(UUID playerId) {
        return ACTIVE.containsKey(playerId);
    }

    private static long nextSessionId() {
        long value;
        do {
            value = ThreadLocalRandom.current().nextLong(1L, Long.MAX_VALUE);
        } while (value == 0L);
        return value;
    }

    private static void protectPlayer(ServerPlayer player) {
        player.setAirSupply(player.getMaxAirSupply());
        player.clearFire();
        player.fallDistance = 0.0f;
    }
}
