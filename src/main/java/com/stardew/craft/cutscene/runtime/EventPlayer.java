package com.stardew.craft.cutscene.runtime;

import com.google.gson.JsonObject;
import com.mojang.logging.LogUtils;
import com.stardew.craft.cutscene.command.EventCommand;
import com.stardew.craft.cutscene.command.EventCommandFactory;
import com.stardew.craft.cutscene.command.WaitForOtherPlayersCommand;
import com.stardew.craft.cutscene.data.EventData;
import com.stardew.craft.cutscene.network.MarkEventSeenPayload;
import com.stardew.craft.client.TemporaryGuiVisibility;
import com.stardew.craft.client.sound.StardewMusicManager;
import com.stardew.craft.network.payload.ClientNpcVisibilityState;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import com.stardew.craft.port.net.neoforged.neoforge.network.PacketDistributor;
import org.slf4j.Logger;

import java.util.*;

/**
 * Client-side event playback engine.
 * Drives a tick-based state machine that executes event commands sequentially.
 *
 * Singleton — only one event can play at a time.
 */
@OnlyIn(Dist.CLIENT)
public final class EventPlayer {

    private static final Logger LOGGER = LogUtils.getLogger();

    private static final EventPlayer INSTANCE = new EventPlayer();

    // ─── state ───
    private EventData currentEvent = null;
    private List<EventCommand> commands = List.of();
    private List<Integer> commandTokens = List.of();
    private int commandIndex = -1;
    private int presentationTick;
    public int presentationTick() { return presentationTick; }
    private long sessionId = 0L;
    private boolean running = false;
    private boolean skippable = false;
    private boolean playerFrozen = false;
    private boolean realPlayerMovedByServer = false;
    private List<String> pastAnswers = List.of();
    public List<String> pastAnswers() { return pastAnswers; }
    public void recordDialogueAnswer(String id) {
        if (!pastAnswers.contains(id)) pastAnswers.add(id);
        sendServerAction("record_dialogue_answer", id);
    }
    private boolean enteringSamShow;
    private float concertDoorFraction;
    public float concertDoorFraction() { return running ? concertDoorFraction : 0; }
    public void setConcertDoorFraction(float fraction) { concertDoorFraction = fraction; }

    public void enterSamShow() {
        // Let the renderer compile the venue around the arriving player under the fade.
        EventCameraController.release();
        enteringSamShow = true;
        realPlayerMovedByServer = true;
    }

    private PlayerSnapshot playerSnapshot = null;

    /** Dimension the cutscene was started in; if the player leaves it, abort. */
    private net.minecraft.resources.ResourceKey<net.minecraft.world.level.Level> startDimension = null;

    // Actor and NPC management
    private final Map<String, net.minecraft.world.entity.Entity> actors = new HashMap<>();
    private final Set<String> hiddenNpcs = new HashSet<>();

    private final Map<String, EventCommand> actorMotions = new LinkedHashMap<>();

    public EventCommand actorMotion(String actor) {
        return actorMotions.get(actor);
    }

    public void startActorMotion(String actor, EventCommand motion) {
        motion.start(this);
        if (!motion.isComplete()) actorMotions.put(actor, motion);
    }

    public void offsetActor(String tag, double x, double z) {
        var actor = getActor(tag);
        if (actor == null) return;
        var before = actor.position();
        actor.move(net.minecraft.world.entity.MoverType.SELF, new net.minecraft.world.phys.Vec3(x, 0, z));
        if (actorMotions.get(tag) instanceof com.stardew.craft.cutscene.command.NavigateActorCommand walk) {
            walk.shiftDestination(actor.position().subtract(before));
        }
    }

    private EventPlayer() {}

    private record PlayerSnapshot(double x, double y, double z, float yRot, float xRot, float yHeadRot) {}

    public static EventPlayer get() {
        return INSTANCE;
    }

    // ─── public API ───

    /**
     * Start playing an event. Call from client thread only.
     */
    public boolean start(EventData event, long authorizedSessionId) {
        return start(event, authorizedSessionId, List.of());
    }

    private com.stardew.craft.cutscene.network.FarmVisitPayload.Farmer broadcastFarmer;

    private com.stardew.craft.cutscene.network.WeddingPlaybackPayload.Cast wedding;
    public com.stardew.craft.cutscene.network.WeddingPlaybackPayload.Cast wedding() { return wedding; }

    public boolean startWedding(EventData event, com.stardew.craft.cutscene.network.WeddingPlaybackPayload packet) {
        if (running) return false;
        wedding = packet.cast();
        return start(event, packet.sessionId(), List.of(), wedding.farmer());
    }

    public com.stardew.craft.cutscene.network.FarmVisitPayload.Farmer broadcastFarmer() { return broadcastFarmer; }

    public boolean start(EventData event, long authorizedSessionId, List<String> answers) {
        return start(event, authorizedSessionId, answers, null);
    }

    public boolean start(EventData event, long authorizedSessionId, List<String> answers,
                         com.stardew.craft.cutscene.network.FarmVisitPayload.Farmer farmer) {
        if (running) {
            LOGGER.warn("Tried to start event {} while {} is playing", event.id(), currentEvent.id());
            return false;
        }

        LOGGER.info("Starting cutscene event: {}", event.id());
        pastAnswers = new java.util.ArrayList<>(answers);
        concertDoorFraction = 0;
        enteringSamShow = false;
        String band = answers.contains("77") ? "heavy" : answers.contains("78") ? "techno"
                : answers.contains("79") ? "honkytonk" : "poppy";
        String readingGenre = answers.contains("958699") ? "mystery"
                : answers.contains("958700") ? "romance" : "scifi";
        presentationTick = 0;
        currentEvent = event;
        sessionId = authorizedSessionId;
        skippable = event.skippableAtStart();
        realPlayerMovedByServer = false;
        broadcastFarmer = farmer;
        capturePlayerSnapshot();

        if (event.trigger() != null && "wake_up".equals(event.trigger().type())
                && CutsceneAnchorRegistry.get("farm_spawn") == null) {
            Minecraft mc = Minecraft.getInstance();
            var localPlayer = mc.player;
            if (localPlayer != null) {
                CutsceneAnchorRegistry.set("farm_spawn", localPlayer.getX(), localPlayer.getY(), localPlayer.getZ());
                LOGGER.warn("Wake-up cutscene {} started without farm_spawn anchor; using current player position as fallback", event.id());
            }
        }

        // NOTE: Do NOT clear the anchor registry here.
        // Server-pushed anchors (e.g. farm_spawn for wake_up events) arrive BEFORE
        // the TriggerEventPayload, so wiping at start would discard them. Anchors
        // are cleared at event end / abort instead (see finish() / abort()).

        // Parse commands
        List<EventCommand> parsed = new ArrayList<>();
        List<Integer> parsedTokens = new ArrayList<>();
        List<JsonObject> script = event.rawCommands();
        if ("moonlight_jellies_main_event".equals(event.id())) {
            var resume = CutsceneAnchorRegistry.get(com.stardew.craft.festival.MoonlightJelliesFestivalService.RESUME_ANCHOR);
            if (resume != null && resume.x >= 0) {
                script = com.stardew.craft.festival.MoonlightPlayback.resume(script, (int) resume.x);
                markRealPlayerMovedByServer();
                var mc = Minecraft.getInstance();
                if (mc.level != null && mc.player != null) {
                    EventScreenFade.holdForLanding(mc.level.dimension(), mc.player.blockPosition(),
                            net.minecraft.core.Direction.SOUTH);
                }
            }
        }
        for (int rawIndex = 0; rawIndex < script.size(); rawIndex++) {
            JsonObject obj = script.get(rawIndex);
            if (obj == null || !EventData.matchesMailBranch(obj,
                    com.stardew.craft.client.ClientPlayerDataCache::hasMailFlag)) continue;
            if (obj.has("requires_anchor") && CutsceneAnchorRegistry.get(obj.get("requires_anchor").getAsString()) == null) continue;
            if (obj.has("reading_genre") && !readingGenre.equals(obj.get("reading_genre").getAsString())) continue;
            if (obj.has("concert_band") && !band.equals(obj.get("concert_band").getAsString())) continue;
            try {
                EventCommand cmd = EventCommandFactory.create(obj);
                if (cmd != null) {
                    parsed.add(cmd);
                    parsedTokens.add(rawIndex);
                }
            } catch (Exception e) {
                LOGGER.error("Failed to parse cutscene command: {} — {}", obj, e.getMessage());
            }
        }
        commands = parsed;
        commandTokens = parsedTokens;
        if (commands.isEmpty()) {
            LOGGER.error("Cutscene {} has no playable commands", event.id());
            reset();
            return false;
        }
        commandIndex = 0;
        running = true;

        TemporaryGuiVisibility.acquire(TemporaryGuiVisibility.Owner.CUTSCENE);

        // Combat rescue arrives under an opaque collapse overlay. Transfer
        // that black frame only after this player has taken ownership, so the
        // destination never flashes between ready ACK and event start.
        com.stardew.craft.client.combat.CombatCollapseClientState.handoffToCutscene();

        // Capture starting dimension so we can abort if the player teleports out.
        net.minecraft.client.multiplayer.ClientLevel cap = Minecraft.getInstance().level;
        if (cap != null) {
            startDimension = cap.dimension();
        } else {
            startDimension = null;
        }

        // Start first command
        try {
            commands.get(0).start(this);
        } catch (RuntimeException exception) {
            LOGGER.error("Cutscene {} failed while starting", event.id(), exception);
            reset();
            return false;
        }
        return true;
    }

    /**
     * Called every client tick from ModClientEvents.
     */
    public void tick() {
        if (!running || commands.isEmpty()) return;
        presentationTick++;

        TemporaryGuiVisibility.acquire(TemporaryGuiVisibility.Owner.CUTSCENE);

        // Abort if the player has changed dimension since the cutscene started.
        // Otherwise camera/actor commands keep playing in a world the player is
        // no longer in (e.g. after a portal teleport mid-cutscene).
        if (startDimension != null) {
            Minecraft mc = Minecraft.getInstance();
            if (enteringSamShow && mc.level != null && mc.level.dimension() == com.stardew.craft.cutscene.server.SamConcert.VENUE) {
                startDimension = mc.level.dimension();
                enteringSamShow = false;
            }
            if (mc.level == null && enteringSamShow) return;
            if (mc.level == null || mc.level.dimension() != startDimension) {
                LOGGER.warn("Cutscene {} aborted: player left starting dimension {}",
                        currentEvent != null ? currentEvent.id() : "?", startDimension);
                boolean hasPendingGate = commands.stream().anyMatch(command ->
                        command instanceof WaitForOtherPlayersCommand && !command.isComplete());
                if ("sam_concert".equals(currentEvent.id()) || com.stardew.craft.npc.runtime.NpcMarriage.CEREMONY.equals(currentEvent.id()) || hasPendingGate) {
                    abortFailedPlayback(new IllegalStateException("Unexpected cutscene dimension change"));
                } else {
                    endEvent();
                }
                return;
            }
        }

        if (commandIndex >= commands.size()) {
            // All commands exhausted without explicit 'end'
            endEvent();
            return;
        }

        try {
            var motions = actorMotions.values().iterator();
            while (motions.hasNext()) {
                var motion = motions.next();
                motion.tick(this);
                if (motion.isComplete()) motions.remove();
            }
            EventCommand current = commands.get(commandIndex);
            current.tick(this);

            if (current.isComplete()) {
                commandIndex++;
                if (commandIndex < commands.size()) {
                    commands.get(commandIndex).start(this);
                }
            }
        } catch (RuntimeException exception) {
            abortFailedPlayback(exception);
        }
    }

    private void abortFailedPlayback(RuntimeException exception) {
        String eventId = currentEvent == null ? "" : currentEvent.id();
        long failedSessionId = sessionId;
        LOGGER.error("Cutscene {} failed during playback", eventId, exception);
        reset();
        Minecraft mc = Minecraft.getInstance();
        if (!eventId.isBlank() && failedSessionId != 0L && mc.getConnection() != null) {
            PacketDistributor.sendToServer(new com.stardew.craft.cutscene.network.AbortCutscenePayload(
                    eventId, failedSessionId));
        }
    }

    /**
     * Try to skip the current event (called on ESC press).
     */
    public void trySkip() {
        if (!running || !skippable) return;

        LOGGER.info("Skipping event: {}", currentEvent.id());

        try {
            if (commandIndex >= 0 && commandIndex < commands.size()) {
                EventCommand active = commands.get(commandIndex);
                if (!active.isStateCommand()) {
                    active.onSkip(this);
                }
            }

            // Execute all remaining state commands
            for (int i = commandIndex; i < commands.size(); i++) {
                commandIndex = i;
                EventCommand cmd = commands.get(i);
                var raw = currentEvent.rawCommands().get(commandTokens.get(i));
                if (cmd.isStateCommand() && (!raw.has("apply_on_skip") || raw.get("apply_on_skip").getAsBoolean())) {
                    cmd.onSkip(this);
                }
            }
        } catch (RuntimeException exception) {
            abortFailedPlayback(exception);
            return;
        }

        endEvent(true);
    }

    /**
     * Called by EndCommand or internally to finish the event.
     */
    public void endEvent() { endEvent(false); }

    private void endEvent(boolean skipped) {
        if (!running) return;

        String eventId = currentEvent.id();
        LOGGER.info("Ending cutscene event: {}", eventId);

        // Restore player
        setPlayerFrozen(false);
        restorePlayerSnapshotIfNeeded();

        // Restore GUI. A skip can happen while a blocking cutscene dialogue is still open;
        // close only screens owned by cutscene commands so the finished event cannot leave one
        // behind, while preserving unrelated menus that may have replaced it.
        Minecraft mc = Minecraft.getInstance();
        if (mc.screen instanceof com.stardew.craft.client.gui.common.FestivalReadyScreen
                || mc.screen instanceof com.stardew.craft.client.gui.common.CutsceneGiftOverflowScreen
                || mc.screen instanceof com.stardew.craft.client.gui.arcade.PrairieKingScreen
                || mc.screen instanceof com.stardew.craft.client.gui.common.StardewNpcDialogueScreen
                || mc.screen instanceof com.stardew.craft.client.gui.common.StardewObjectDialogueScreen
                || mc.screen instanceof com.stardew.craft.client.gui.common.StardewConfirmDialogScreen) {
            mc.setScreen(null);
        }

        // Remove all actors
        for (var actor : actors.values()) {
            actor.discard();
        }
        actors.clear();
        actorMotions.clear();

        // Restore hidden NPCs
        for (String npcId : hiddenNpcs) {
            ClientNpcVisibilityState.show(npcId);
        }
        hiddenNpcs.clear();

        // Release camera
        EventCameraController.release();

        // Clear fade
        EventScreenFade.clear();
        com.stardew.craft.client.cutscene.GreenTeaVisionClientState.clear();
        com.stardew.craft.client.cutscene.MarildaSkyFlight.clear();
        com.stardew.craft.client.cutscene.MaruComet.clear();
        com.stardew.craft.client.cutscene.EmilyDreamscape.clear();
        com.stardew.craft.client.cutscene.EmilyCampingFire.clear();
        com.stardew.craft.client.cutscene.HaleyPhotography.clear();
        com.stardew.craft.client.cutscene.AbigailMineBats.clear();
        com.stardew.craft.client.cutscene.AbigailSpiritBoard.clear();
        com.stardew.craft.client.cutscene.HarveyRadioScene.clear();
        com.stardew.craft.client.cutscene.HarveyBalloonScene.clear();
        com.stardew.craft.client.cutscene.HaleyDarkroom.clear();
        com.stardew.craft.cutscene.command.ScreenGlowCommand.clear();
        com.stardew.craft.client.cutscene.SolarionBoardGame.clear();
        com.stardew.craft.client.cutscene.HaleyBraceletSearch.clear();
        com.stardew.craft.client.cutscene.ScenePlayerEyelids.clear();
        com.stardew.craft.client.cutscene.SceneBathingSkin.clear();
        com.stardew.craft.cutscene.command.SpringOnionDemoCommand.clear();
        TemporaryGuiVisibility.release(TemporaryGuiVisibility.Owner.CUTSCENE);
        com.stardew.craft.cutscene.command.TemporaryBlockCommand.restoreAll();
        com.stardew.craft.cutscene.command.BinLidCommand.clear();
        com.stardew.craft.cutscene.command.SceneModelPropCommand.clearAll();
        com.stardew.craft.cutscene.command.WeddingCelebrationCommand.clear();
        com.stardew.craft.client.render.PanPointRenderer.clearScenePoint();
        com.stardew.craft.client.cutscene.WillyCrabs.clear();
        com.stardew.craft.client.cutscene.WillyBugWad.clear();
        com.stardew.craft.client.cutscene.ForestPylonScene.clear();
        com.stardew.craft.cutscene.command.GroundItemCommand.clearAll();
        com.stardew.craft.client.render.CutsceneTextAboveHeadRenderer.clear();

        StardewMusicManager.releaseCutsceneOverride();

        if (com.stardew.craft.gingerisland.WillyRepairNight.isNightScene(eventId)) EventScreenFade.holdBlack();
        if (eventId.equals("sam_concert") && (enteringSamShow || startDimension == com.stardew.craft.cutscene.server.SamConcert.VENUE))
            EventScreenFade.holdForReturn(com.stardew.craft.core.ModDimensions.STARDEW_VALLEY);

        if (com.stardew.craft.npc.runtime.NpcMarriage.CEREMONY.equals(eventId)) {
            var porch = CutsceneAnchorRegistry.get("farm_spawn");
            if (porch != null) EventScreenFade.holdForLanding(com.stardew.craft.core.ModDimensions.STARDEW_VALLEY,
                    net.minecraft.core.BlockPos.containing(porch), net.minecraft.core.Direction.SOUTH);
        }
        if (MarkEventSeenPayload.endsAtHome(eventId, skipped))
            EventScreenFade.holdForReturn(com.stardew.craft.core.ModDimensions.STARDEW_VALLEY, "camping_home");

        // Mark as seen on server if the client is still connected.
        // Disconnect-time aborts can reach here after Minecraft has already cleared
        // its connection; PacketDistributor.sendToServer requires a live connection.
        if (mc.getConnection() != null) {
            PacketDistributor.sendToServer(new MarkEventSeenPayload(eventId, sessionId, skipped));
        }

        // Clean up
        currentEvent = null;
        commands = List.of();
        commandTokens = List.of();
        commandIndex = -1;
        sessionId = 0L;
        running = false;
        skippable = false;
        startDimension = null;
        realPlayerMovedByServer = false;
        playerSnapshot = null;
        broadcastFarmer = null;
        wedding = null;
        CutsceneAnchorRegistry.clear();
        CombatRescueCutsceneContext.reset();
    }

    // ─── state accessors used by commands ───

    public boolean isRunning() {
        return running;
    }

    public boolean isSkippable() {
        return running && skippable;
    }

    public long sessionId() { return sessionId; }

    public EventData currentEvent() {
        return currentEvent;
    }

    public void cancelFromServer(String eventId, long session) {
        if (running && currentEvent.id().equals(eventId) && sessionId == session) {
            markRealPlayerMovedByServer();
            reset();
        }
    }

    public void onFestivalGateStatus(com.stardew.craft.cutscene.network.FestivalGateStatusPayload packet) {
        if (running && sessionId == packet.session() && commandIndex >= 0 && commandIndex < commands.size()
            && commandTokens.get(commandIndex) == packet.token()
            && commands.get(commandIndex) instanceof WaitForOtherPlayersCommand gate) {
            gate.status(packet.ready(), packet.total());
        }
    }

    public void sendServerAction(String action, String value) {
        if (!running || currentEvent == null || sessionId == 0L
                || commandIndex < 0 || commandIndex >= commandTokens.size()) {
            LOGGER.warn("Ignored cutscene server action '{}' without an authorized command", action);
            return;
        }
        PacketDistributor.sendToServer(new com.stardew.craft.cutscene.network.CutsceneServerActionPayload(
                currentEvent.id(), sessionId, commandTokens.get(commandIndex), action, value));
    }

    public void setSkippable(boolean skippable) {
        this.skippable = skippable;
    }

    public boolean isPlayerFrozen() {
        return playerFrozen;
    }

    public void setPlayerFrozen(boolean frozen) {
        this.playerFrozen = frozen;
        // Actual movement suppression is handled in ModClientEvents.onClientTick
    }

    public void markRealPlayerMovedByServer() {
        this.realPlayerMovedByServer = true;
    }

    private void capturePlayerSnapshot() {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer localPlayer = mc.player;
        if (localPlayer == null) {
            playerSnapshot = null;
            return;
        }
        playerSnapshot = new PlayerSnapshot(
                localPlayer.getX(), localPlayer.getY(), localPlayer.getZ(),
                localPlayer.getYRot(), localPlayer.getXRot(), localPlayer.getYHeadRot());
    }

    private void restorePlayerSnapshotIfNeeded() {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer localPlayer = mc.player;
        if (localPlayer == null || playerSnapshot == null || realPlayerMovedByServer) {
            clearLocalPlayerMotion(localPlayer);
            return;
        }
        if (startDimension != null && (mc.level == null || mc.level.dimension() != startDimension)) {
            clearLocalPlayerMotion(localPlayer);
            return;
        }

        localPlayer.setPos(playerSnapshot.x(), playerSnapshot.y(), playerSnapshot.z());
        localPlayer.setYRot(playerSnapshot.yRot());
        localPlayer.setXRot(playerSnapshot.xRot());
        localPlayer.setYHeadRot(playerSnapshot.yHeadRot());
        clearLocalPlayerMotion(localPlayer);
    }

    private static void clearLocalPlayerMotion(LocalPlayer localPlayer) {
        if (localPlayer == null) {
            return;
        }
        localPlayer.setDeltaMovement(Vec3.ZERO);
        localPlayer.fallDistance = 0.0F;
    }

    // ─── Actor management ───

    public void registerActor(String tag, net.minecraft.world.entity.Entity actor) {
        actors.put(tag, actor);
    }

    public net.minecraft.world.entity.Entity getSceneEntity(String tag) {
        return actors.get(tag);
    }

    public Mob getActor(String tag) {
        return actors.get(tag) instanceof Mob mob ? mob : null;
    }

    public void removeActor(String tag) {
        actorMotions.remove(tag);
        var actor = actors.remove(tag);
        if (actor != null) {
            actor.discard();
        }
    }

    // ─── NPC visibility management ───

    public void trackHiddenNpc(String npcId) {
        hiddenNpcs.add(npcId);
    }

    /**
     * Reset all state (e.g. on disconnect).
     */
    public void reset() {
        if (running) {
            setPlayerFrozen(false);
            restorePlayerSnapshotIfNeeded();
            Minecraft minecraft = Minecraft.getInstance();
            if (minecraft.screen instanceof com.stardew.craft.client.gui.common.FestivalReadyScreen
                || minecraft.screen instanceof com.stardew.craft.client.gui.common.CutsceneGiftOverflowScreen
                || minecraft.screen instanceof com.stardew.craft.client.gui.arcade.PrairieKingScreen
                || minecraft.screen instanceof com.stardew.craft.client.gui.common.StardewNpcDialogueScreen
                    || minecraft.screen instanceof com.stardew.craft.client.gui.common.StardewObjectDialogueScreen
                    || minecraft.screen instanceof com.stardew.craft.client.gui.common.StardewConfirmDialogScreen) {
                minecraft.setScreen(null);
            }
            for (var actor : actors.values()) {
                actor.discard();
            }
            actors.clear();
            actorMotions.clear();
            for (String npcId : hiddenNpcs) {
                ClientNpcVisibilityState.show(npcId);
            }
            hiddenNpcs.clear();
            EventCameraController.release();
            EventScreenFade.clear();
            com.stardew.craft.client.cutscene.GreenTeaVisionClientState.clear();
            com.stardew.craft.client.cutscene.MarildaSkyFlight.clear();
            com.stardew.craft.client.cutscene.MaruComet.clear();
            com.stardew.craft.client.cutscene.EmilyDreamscape.clear();
            com.stardew.craft.client.cutscene.EmilyCampingFire.clear();
            com.stardew.craft.client.cutscene.HaleyPhotography.clear();
            com.stardew.craft.client.cutscene.AbigailMineBats.clear();
            com.stardew.craft.client.cutscene.AbigailSpiritBoard.clear();
            com.stardew.craft.client.cutscene.HarveyRadioScene.clear();
            com.stardew.craft.client.cutscene.HarveyBalloonScene.clear();
            com.stardew.craft.client.cutscene.HaleyDarkroom.clear();
            com.stardew.craft.cutscene.command.ScreenGlowCommand.clear();
            com.stardew.craft.client.cutscene.SolarionBoardGame.clear();
            com.stardew.craft.client.cutscene.HaleyBraceletSearch.clear();
            com.stardew.craft.client.cutscene.ScenePlayerEyelids.clear();
            com.stardew.craft.client.cutscene.SceneBathingSkin.clear();
            com.stardew.craft.cutscene.command.SpringOnionDemoCommand.clear();
            TemporaryGuiVisibility.release(TemporaryGuiVisibility.Owner.CUTSCENE);
            com.stardew.craft.cutscene.command.TemporaryBlockCommand.restoreAll();
            com.stardew.craft.cutscene.command.BinLidCommand.clear();
            com.stardew.craft.cutscene.command.SceneModelPropCommand.clearAll();
            com.stardew.craft.cutscene.command.WeddingCelebrationCommand.clear();
            com.stardew.craft.client.render.PanPointRenderer.clearScenePoint();
            com.stardew.craft.client.cutscene.WillyCrabs.clear();
            com.stardew.craft.client.cutscene.WillyBugWad.clear();
            com.stardew.craft.client.cutscene.ForestPylonScene.clear();
            com.stardew.craft.cutscene.command.GroundItemCommand.clearAll();
            StardewMusicManager.releaseCutsceneOverride();
        }
        com.stardew.craft.client.render.CutsceneTextAboveHeadRenderer.clear();
        currentEvent = null;
        commands = List.of();
        commandTokens = List.of();
        commandIndex = -1;
        sessionId = 0L;
        running = false;
        skippable = false;
        playerFrozen = false;
        startDimension = null;
        realPlayerMovedByServer = false;
        playerSnapshot = null;
        broadcastFarmer = null;
        wedding = null;
        CutsceneAnchorRegistry.clear();
        CombatRescueCutsceneContext.reset();
    }
}
