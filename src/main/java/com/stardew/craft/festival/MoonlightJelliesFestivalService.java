package com.stardew.craft.festival;

import com.stardew.craft.server.ServerScopedState;
import static com.stardew.craft.npc.NpcIds.canonical;
import com.stardew.craft.core.ModDimensions;
import com.stardew.craft.cutscene.network.CutsceneAnchorPayload;
import com.stardew.craft.festival.MoonlightJelliesRound.Phase;
import net.minecraft.world.entity.vehicle.Boat;
import net.minecraft.world.level.ChunkPos;
import com.stardew.craft.cutscene.server.ServerCutsceneTracker;
import com.stardew.craft.entity.festival.MoonlightJellyEntity;
import com.stardew.craft.entity.npc.StardewNpcEntity;
import com.stardew.craft.gingerisland.LeoMainlandArrival;
import com.stardew.craft.item.ModItems;
import com.stardew.craft.network.payload.FestivalMusicStatePayload;
import com.stardew.craft.network.payload.OpenFestivalConfirmPayload;
import com.stardew.craft.time.StardewTimeManager;
import com.stardew.craft.warp.ModTeleport;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import com.stardew.craft.port.net.neoforged.neoforge.network.PacketDistributor;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static com.stardew.craft.festival.FestivalNpcActorRuntime.actorMap;
import static com.stardew.craft.festival.FestivalNpcActorRuntime.point;

@com.stardew.craft.port.net.neoforged.fml.common.EventBusSubscriber(modid = "stardewcraft")
public final class MoonlightJelliesFestivalService {
    public static final String FESTIVAL_ID = "summer28";
    private static final String OVERLAY_ID = "Beach-Jellies";
    private static final String MAIN_EVENT_CUTSCENE_ID = "moonlight_jellies_main_event";
    private static final String MOVEMENT_OWNER = "moonlight_jellies";
    private static final String ACTOR_TAG = "stardewcraft_moonlight_jellies_actor";
    private static final String EVENT_ENTITY_TAG = "stardewcraft_moonlight_jellies_event";
    private static final String TAG_PARTICIPATING = "stardewcraft_moonlight_jellies_participating";
    private static final String TAG_MUSIC_SYNCED = "stardewcraft_moonlight_jellies_music_synced";
    private static final String TAG_LEWIS_DIALOGUE_SEEN = "stardewcraft_moonlight_jellies_lewis_dialogue_seen";
    private static final String LEWIS_LAUNCH = "animation.lewis.jellies_launch";
    private static final String HALEY_PHOTO = "animation.haley.daily_photo_play";
    private static final String JODI_KNEEL_CLIP = "animation.jodi.jellies_kneel";
    private static final int STATIC_VERIFY_TICKS = 100;
    private static final int SPAWN_RETRY_TICKS = 100;
    private static final Method DISPLAY_BRIGHTNESS_METHOD = resolveDisplayBrightnessMethod();

    private static final AABB ENTRY_EXIT_BOUNDS = inclusiveBox(new BlockPos(20, 68, 95), new BlockPos(157, 59, 172)).expandTowards(0.0D, -1.0D, 0.0D);
    static final AABB PIERRE_SHOP_ZONE = inclusiveBox(new BlockPos(28, 61, 98), new BlockPos(31, 60, 100));
    private static final AABB JELLY_WATER_BOUNDS = inclusiveBox(new BlockPos(9, 59, 135), new BlockPos(151, 59, 217));
    private static final Vec3 SAFE_ENTRY_RETURN = new Vec3(30.5D, 60.0D, 100.5D);
    // The pier ends at the north edge of z=157. Leave the whole hull over water.
    private static final Vec3 BOAT_START = new Vec3(53.15, 60, 157.875);
    public static final String RESUME_ANCHOR = "moonlight_jellies_sailing_ticks";
    private static MoonlightJelliesRound round = new MoonlightJelliesRound();
    private static FestivalSessionState boundSession;
    private static ServerLevel cleanedInactiveLevel;
    private static boolean secondYearMap;
    private static FestivalNpcActorRuntime actors = createRuntime(false, false, false);

    private static FestivalNpcActorRuntime createRuntime(boolean includeLeo, boolean secondYear, boolean includeKent) {
        return new FestivalNpcActorRuntime(new FestivalNpcActorRuntime.Config(
            "Moonlight Jellies", MOVEMENT_OWNER, ACTOR_TAG, "moonlight_jellies_", ENTRY_EXIT_BOUNDS,
            STATIC_VERIFY_TICKS, SPAWN_RETRY_TICKS, FestivalNpcActorRuntime.DEFAULT_ROTATE_TICKS,
            false, createActors(includeLeo, secondYear, includeKent)
        ), new FestivalNpcActorRuntime.Hooks() {
            @Override
            public void onActorBound(ServerLevel level, FestivalNpcActorRuntime.ActorDefinition definition,
                                     StardewNpcEntity npc, FestivalNpcActorRuntime.ActorRuntime runtime) {
                if ("jodi".equals(definition.npcId()) && round.kneelStart >= 0) {
                    npc.setStagedAnimation("jodi_action_library", JODI_KNEEL_CLIP, round.kneelStart);
                }
            }

            @Override
            public void onRestoreNpc(ServerLevel level, String npcId, StardewNpcEntity npc) {
                if ("lewis".equals(npcId)) npc.clearStagedAnimation(LEWIS_LAUNCH);
                if ("haley".equals(npcId)) npc.clearStagedAnimation(HALEY_PHOTO);
                npc.clearStagedAnimation("animation." + npcId + ".jellies_sit");
                if ("pam".equals(npcId)) npc.clearStagedAnimation("animation.pam.jellies_watch");
                if ("emily".equals(npcId)) npc.clearStagedAnimation("animation.emily.jellies_wonder");
                if ("jodi".equals(npcId)) npc.clearStagedAnimation(JODI_KNEEL_CLIP);
                FestivalNpcActorRuntime.Hooks.super.onRestoreNpc(level, npcId, npc);
            }
        });
    }

    private static void selectRoster(ServerLevel level) {
        boolean includeLeo = level != null && LeoMainlandArrival.hasMovedIn(level);
        boolean secondYear = StardewTimeManager.get().getCurrentYear() % 2 == 0;
        boolean includeKent = StardewTimeManager.get().getCurrentYear() > 1;
        if (includeKent != actors.actorIds().contains("kent") || includeLeo != actors.actorIds().contains("leo") || secondYear != secondYearMap) {
            actors.restore(level);
            actors = createRuntime(includeLeo, secondYear, includeKent);
            secondYearMap = secondYear;
        }
    }

    private static final Map<UUID, Vec3> LAST_OUTSIDE_ENTRY = ServerScopedState.track("MoonlightJelliesFestivalService.LAST_OUTSIDE_ENTRY", new LinkedHashMap<>());
    private static final Map<UUID, Vec3> LAST_INSIDE_ENTRY = ServerScopedState.track("MoonlightJelliesFestivalService.LAST_INSIDE_ENTRY", new LinkedHashMap<>());
    private static final ActiveFestivalConfirmState CONFIRM_STATE = new ActiveFestivalConfirmState(MoonlightJelliesFestivalService::onPlayerConfirmed);
    private static final Set<UUID> EXIT_VOTES = CONFIRM_STATE.votes(OpenFestivalConfirmPayload.Action.EXIT);
    private static final Set<UUID> EXIT_VOTE_PARTICIPANTS = CONFIRM_STATE.voteParticipants(OpenFestivalConfirmPayload.Action.EXIT);
    private static final Set<UUID> START_VOTES = CONFIRM_STATE.votes(OpenFestivalConfirmPayload.Action.MOONLIGHT_JELLIES_START);
    private static final Set<UUID> START_VOTE_PARTICIPANTS = CONFIRM_STATE.voteParticipants(OpenFestivalConfirmPayload.Action.MOONLIGHT_JELLIES_START);
    private static final Map<Integer, UUID> JELLY_ENTITIES = ServerScopedState.track("MoonlightJelliesFestivalService.JELLY_ENTITIES", new LinkedHashMap<>());
    private static UUID boatEntityId;
    private static UUID lanternDisplayEntityId;

    static {
        // Same state a fresh server process starts with; memory only, the world is already gone.
        com.stardew.craft.server.ServerScopedState.onStop("MoonlightJelliesFestivalService.session", () -> {
            clearFestivalState();
            cleanedInactiveLevel = null;
            actors.clearRuntime();
        });
    }

    private MoonlightJelliesFestivalService() {
    }

    public static void tick(ServerLevel level) {
        if (level == null) {
            return;
        }
        if (!isActiveMoonlightJelliesDay() && !FestivalService.isDebugActiveFestival(FESTIVAL_ID)) {
            if (cleanedInactiveLevel != level) {
                clearRuntimeState(level);
                cleanedInactiveLevel = level;
            }
            return;
        }
        cleanedInactiveLevel = null;
        bindVisit(level);
        if (boundSession != null && boundSession.phase() == FestivalSessionPhase.MAIN_EVENT && round.cast.isEmpty()
            && !onlineParticipants(level).isEmpty()) {
            finishFestival(level);
            return;
        }
        syncParticipantMusic(level);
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
        boolean activeDay = isActiveMoonlightJelliesDay();
        boolean debugActive = actors.isDebugRequested() && FestivalMapOverlayManager.isApplied(level, OVERLAY_ID);
        boolean venueActive = activeDay
            && FestivalMapOverlayManager.isApplied(level, OVERLAY_ID)
            && (FestivalService.isActiveFestivalEntryOpen(level, FESTIVAL_ID) || hasCurrentSessionParticipant(level));
        if (venueActive) bindVisit(level);
        tickActors(level, venueActive || debugActive);
    }

    public static void startDebugFestival(ServerLevel level) {
        if (level == null) {
            return;
        }
        cleanupMainEventEntities(level);
        clearFestivalState();
        cleanedInactiveLevel = null;
        FestivalService.setDebugActiveFestival(FESTIVAL_ID);

        CONFIRM_STATE.clearAll();
        LAST_OUTSIDE_ENTRY.clear();
        LAST_INSIDE_ENTRY.clear();
        for (ServerPlayer player : level.players()) {
            player.getPersistentData().putBoolean(TAG_PARTICIPATING, true);
            player.getPersistentData().putBoolean(TAG_LEWIS_DIALOGUE_SEEN, false);
        }
        requestDebugNpcs(level);
    }

    public static void restoreDebugFestival(ServerLevel level) {
        FestivalService.clearDebugActiveFestival(FESTIVAL_ID);
        if (level != null) {
            for (ServerPlayer player : level.players()) {
                player.getPersistentData().putBoolean(TAG_PARTICIPATING, false);
                player.getPersistentData().putBoolean(TAG_LEWIS_DIALOGUE_SEEN, false);
                clearClientStateIfNeeded(player);
            }
        }
        clearFestivalState();
        cleanupMainEventEntities(level);
        restoreNpcs(level);
    }

    public static void requestDebugNpcs(ServerLevel level) {
        selectRoster(level);
        actors.requestDebugStart(level);
        if (level != null && FestivalMapOverlayManager.isApplied(level, OVERLAY_ID)) {
            tickActors(level, true);
        }
    }

    public static void restoreNpcs(ServerLevel level) {
        boolean cleanupMainEvent = level != null && round.phase == Phase.FREE;
        actors.restore(level);
        if (cleanupMainEvent) {
            cleanupMainEventEntities(level);
        }
    }

    public static boolean controlsNpc(String npcId) {
        return actors.controlsNpc(npcId);
    }

    public static boolean isParticipant(ServerPlayer player) {
        return FestivalService.isVenueParticipant(player, FESTIVAL_ID, TAG_PARTICIPATING);
    }

    public static void onPlayerLogin(ServerPlayer player) {
        if (player == null || !(player.level() instanceof ServerLevel level)) {
            return;
        }
        if (!isActiveMoonlightJelliesDay()) {
            clearClientStateIfNeeded(player);
            return;
        }
        bindVisit(level);
        if (isParticipant(player)) {
            player.getPersistentData().putBoolean(TAG_PARTICIPATING, true);

            syncFestivalMusic(player, FestivalMusicStatePayload.OCEAN_AMBIENCE);
            player.getPersistentData().putBoolean(TAG_MUSIC_SYNCED, true);
            if ((round.phase == Phase.READY || round.phase == Phase.SAILING)
                && FestivalCutsceneBarrier.needsPlayback(player.getUUID(), round.cast, round.completed)) {
                startPlayback(player);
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
        LAST_OUTSIDE_ENTRY.remove(player.getUUID());
        LAST_INSIDE_ENTRY.remove(player.getUUID());
        if (!START_VOTE_PARTICIPANTS.isEmpty()) {
            checkStartVote(player.serverLevel());
        }
        if (!EXIT_VOTE_PARTICIPANTS.isEmpty()) {
            checkExitVote(player.serverLevel());
        }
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
        if (action == OpenFestivalConfirmPayload.Action.MOONLIGHT_JELLIES_START) {
            if (confirmed) {
                castStartVote(player);
            } else {
                START_VOTES.remove(player.getUUID());
                player.displayClientMessage(Component.translatable("message.stardewcraft.festival.moonlight_jellies.start_cancelled"), true);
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

    private static void checkStartVote(ServerLevel level) {
        List<ServerPlayer> voters = onlineVoteParticipants(
                level, START_VOTE_PARTICIPANTS);
        if (!voters.isEmpty() && voteCount(voters, START_VOTES) >= voters.size()) {
            startMainEvent(level);
        }
    }

    static boolean atPierreCounter(ServerPlayer player) {
        return PIERRE_SHOP_ZONE.move(StardewTimeManager.get().getCurrentYear() % 2 == 0 ? 16 : 0, 0, 0).contains(player.position());
    }

    public static boolean tryOpenPierreFestivalShop(ServerPlayer player) {
        return ActiveFestivalShop.JELLIES.open(player);
    }

    public static boolean isMainEventActive() {
        return round.phase != Phase.FREE;
    }

    public static boolean tryStartMainEvent(ServerPlayer player) {
        if (player == null || !isParticipant(player) || round.phase != Phase.FREE || !player.getPersistentData().getBoolean(TAG_LEWIS_DIALOGUE_SEEN)) {
            return false;
        }
        if (START_VOTES.contains(player.getUUID())) {
            List<ServerPlayer> voters = onlineVoteParticipants(player.serverLevel(), START_VOTE_PARTICIPANTS);
            int voteCount = voteCount(voters, START_VOTES);
            player.displayClientMessage(Component.translatable("message.stardewcraft.festival.moonlight_jellies.start_vote_waiting", voteCount, voters.size()), true);
            return true;
        }
        CONFIRM_STATE.reprompt(player, OpenFestivalConfirmPayload.Action.MOONLIGHT_JELLIES_START);
        return true;
    }

    public static void onCutsceneStage(ServerPlayer player, String stage) {
        if (!isParticipant(player) || !FestivalCutsceneBarrier.needsPlayback(player.getUUID(), round.cast, round.completed)) {
            return;
        }
        if ("jodi_kneel".equals(stage) && round.phase == Phase.SAILING && round.kneelStart < 0) {
            var level = player.serverLevel();
            round.kneelStart = level.getGameTime();
            changed(level);
            var jodi = actors.findActorEntity(level, "jodi");
            if (jodi != null) jodi.setStagedAnimation("jodi_action_library", JODI_KNEEL_CLIP, round.kneelStart);
        }
        if (round.phase != Phase.READY) {
            return;
        }
        if ("gather".equals(stage) && !round.gathered) {
            round.gathered = true;
            applyGathering(player.serverLevel());
            actors.walkToStation("lewis", new FestivalNpcActorRuntime.Waypoint(new Vec3(54.25, 60, 156.7), 35F));
            changed(player.serverLevel());
        } else if ("push_boat".equals(stage)) {
            var lewis = actors.findActorEntity(player.serverLevel(), "lewis");
            if (lewis != null && !LEWIS_LAUNCH.equals(lewis.getStagedAnimation().getString("clip"))) {
                lewis.setStagedAnimation("lewis", LEWIS_LAUNCH, player.serverLevel().getGameTime());
            }
        } else if ("release".equals(stage)) {
            round.phase = Phase.SAILING;
            round.sailingTicks = 0;
            changed(player.serverLevel());
        }
    }

    private static void applyGathering(ServerLevel level) {
        if (!round.gathered) return;
        for (var resident : MoonlightBeach.RESIDENTS) {
            var station = resident.show(secondYearMap);
            if (station != null) actors.setStation(level, resident.id(), station);
        }
        var seats = secondYearMap ? MoonlightBeach.EVEN_VIEWERS : MoonlightBeach.ODD_VIEWERS;
        var reserved = new java.util.HashSet<BlockPos>();
        for (var resident : MoonlightBeach.RESIDENTS) {
            var p = resident.show(secondYearMap);
            if (p != null) reserved.add(BlockPos.containing(p.position()));
        }
        seats.forEach(seat -> reserved.add(BlockPos.containing(seat.position())));
        int index = 0;
        for (var id : round.cast) {
            var seat = index < seats.size() ? seats.get(index) : adjacentSeat(level, com.stardew.craft.port.PortJava.getFirst(seats), reserved);
            index++;
            if (seat == null) continue;
            var viewer = level.getServer().getPlayerList().getPlayer(id);
            if (viewer == null || viewer.level() != level || round.completed.contains(id)) continue;
            var at = seat.position();
            ServerCutsceneTracker.markServerMovedPlayer(viewer);
            ModTeleport.to(viewer, level, at.x, at.y, at.z, seat.yaw(), 0);
            var relations = com.stardew.craft.npc.runtime.NpcFriendshipDataManager.get(level);
            var spouse = relations.committedPartner(id);
            if (spouse != null && id.equals(relations.spouseOwner(spouse))) {
                var partnerSeat = adjacentSeat(level, seat, reserved);
                if (partnerSeat != null) actors.setStation(level, spouse, partnerSeat);
            }
        }
    }

    private static FestivalNpcActorRuntime.Waypoint adjacentSeat(ServerLevel level, FestivalNpcActorRuntime.Waypoint seat, Set<BlockPos> reserved) {
        var center = BlockPos.containing(seat.position());
        for (var pos : BlockPos.withinManhattan(center, 14, 0, 4)) {
            if (!reserved.contains(pos) && level.getBlockState(pos.below()).isFaceSturdy(level, pos.below(), net.minecraft.core.Direction.UP)
                    && level.getFluidState(pos).isEmpty() && level.getBlockState(pos).getCollisionShape(level, pos).isEmpty()
                    && level.getBlockState(pos.above()).getCollisionShape(level, pos.above()).isEmpty()) {
                reserved.add(pos.immutable());
                return point(pos.getX(), pos.getY(), pos.getZ(), 'S');
            }
        }
        return null;
    }

    public static void onCutsceneCompleted(ServerPlayer player, String eventId) {
        if (!isParticipant(player) || eventId == null) {
            return;
        }
        if (MAIN_EVENT_CUTSCENE_ID.equals(eventId) && (round.phase == Phase.READY || round.phase == Phase.SAILING)
            && round.cast.contains(player.getUUID())) {
            if (round.completed.add(player.getUUID())) changed(player.serverLevel());
        }
    }

    private static void advanceCompletedCutscene(ServerLevel level) {
        if ((round.phase == Phase.READY || round.phase == Phase.SAILING)
            && FestivalCutsceneBarrier.ready(level, round.cast, round.completed, MoonlightJelliesFestivalService::isParticipant)) {
            finishFestival(level);
        }
    }

    public static String resolveDialogueKey(ServerPlayer player, String npcId) {
        if (player == null || npcId == null || npcId.isBlank() || !isParticipant(player)) {
            return null;
        }
        String canonicalId = canonical(npcId);
        if (!actors.actorIds().contains(canonicalId)) {
            return null;
        }
        var relationship = com.stardew.craft.npc.runtime.NpcFriendshipDataManager.get(player.serverLevel()).get(player.getUUID(), canonicalId);
        if (relationship != null && relationship.isMarried()) {
            String key = FestivalDialogueService.resolveDialogueKey(FESTIVAL_ID, canonicalId + "_spouse");
            if (key != null) return key;
        }
        return FestivalDialogueService.resolveDialogueKey(FESTIVAL_ID, canonicalId);
    }

    public static void markFestivalDialogueSeen(ServerPlayer player, String npcId) {
        if (player != null && "lewis".equals(canonical(npcId))) {
            player.getPersistentData().putBoolean(TAG_LEWIS_DIALOGUE_SEEN, true);
        }
    }

    public static String debugStatus(ServerLevel level) {
        StringBuilder message = new StringBuilder("Moonlight Jellies actors: ")
            .append(actors.isActorsActive() ? "ACTIVE" : "INACTIVE")
            .append(", debugRequested=").append(actors.isDebugRequested())
            .append(", tracked=").append(actors.runtimes().size()).append('/').append(actors.actorIds().size())
            .append(", boatLanternStart=").append(BOAT_START)
            .append(", mainEvent=").append(round.phase).append('@').append(round.sailingTicks)
            .append(", jellies=").append(JELLY_ENTITIES.size()).append('/').append(MoonlightShoal.SWIMMERS.size())
            .append(", jellyWater=").append(fmt(new Vec3(JELLY_WATER_BOUNDS.minX, JELLY_WATER_BOUNDS.minY, JELLY_WATER_BOUNDS.minZ)))
            .append("..").append(fmt(new Vec3(JELLY_WATER_BOUNDS.maxX, JELLY_WATER_BOUNDS.maxY, JELLY_WATER_BOUNDS.maxZ)));
        if (level == null) {
            return message.toString();
        }
        for (FestivalNpcActorRuntime.ActorDefinition definition : actors.actors().values()) {
            var npc = actors.findActorEntity(level, definition.npcId());
            message.append('\n').append(definition.npcId())
                .append(" pos=").append(npc == null ? "<missing>" : fmt(npc.position()))
                .append(" target=").append(fmt(actors.standingPoint(definition).position()));
        }
        return message.toString();
    }

    private static void enterFestival(ServerPlayer player) {
        if (player == null || player.level().dimension() != ModDimensions.STARDEW_VALLEY) {
            return;
        }
        if (!FestivalService.isActiveFestivalEntryOpen(player.serverLevel(), FESTIVAL_ID)) {
            player.displayClientMessage(blockedEntryMessage(player.serverLevel()), true);
            return;
        }
        if (FestivalService.openActiveFestival(player, FESTIVAL_ID).isEmpty()) {
            player.displayClientMessage(Component.translatable("message.stardewcraft.festival.moonlight_jellies.unavailable"), true);
            return;
        }

        player.getPersistentData().putBoolean(TAG_PARTICIPATING, true);
        player.getPersistentData().putBoolean(TAG_MUSIC_SYNCED, false);
        player.getPersistentData().putBoolean(TAG_LEWIS_DIALOGUE_SEEN, false);
        syncFestivalMusic(player, FestivalMusicStatePayload.OCEAN_AMBIENCE);
        player.getPersistentData().putBoolean(TAG_MUSIC_SYNCED, true);
        Vec3 target = safeInsideEntryTarget(player, SAFE_ENTRY_RETURN);
        ModTeleport.to(player, player.serverLevel(), target.x, target.y, target.z, player.getYRot(), player.getXRot());
        player.setDeltaMovement(Vec3.ZERO);
        player.fallDistance = 0.0F;
        LAST_INSIDE_ENTRY.put(player.getUUID(), target);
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
                promptExit(player);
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
        promptEnter(player);
        moveToLastOutsideEntry(level, player);
    }

    private static void promptEnter(ServerPlayer player) {
        CONFIRM_STATE.prompt(player, OpenFestivalConfirmPayload.Action.ENTER);
    }

    private static void promptExit(ServerPlayer player) {
        CONFIRM_STATE.prompt(player, OpenFestivalConfirmPayload.Action.EXIT);
    }

    static void moveToLastOutsideEntry(ServerLevel level, ServerPlayer player) {
        Vec3 target = FestivalBoundaryReturn.findDryOutside(player, ENTRY_EXIT_BOUNDS,
                LAST_OUTSIDE_ENTRY.get(player.getUUID()), new Vec3(30.5, 61, 93.5));
        if (target == null) return;
        ModTeleport.to(player, level, target.x, target.y, target.z, player.getYRot(), player.getXRot());
        player.setDeltaMovement(Vec3.ZERO);
        player.fallDistance = 0.0F;
        LAST_OUTSIDE_ENTRY.put(player.getUUID(), target);
    }

    private static void moveToLastInsideEntry(ServerLevel level, ServerPlayer player) {
        Vec3 target = LAST_INSIDE_ENTRY.get(player.getUUID());
        if (!isInsideEntryBounds(target)) {
            target = pushInsideEntry(player.position());
        }
        target = safeInsideEntryTarget(player, target);
        ModTeleport.to(player, level, target.x, target.y, target.z, player.getYRot(), player.getXRot());
        player.setDeltaMovement(Vec3.ZERO);
        player.fallDistance = 0.0F;
        LAST_INSIDE_ENTRY.put(player.getUUID(), target);
    }

    private static Vec3 pushOutsideEntry(Vec3 current) {
        return FestivalBoundaryReturn.pushOutside(ENTRY_EXIT_BOUNDS, current);
    }

    private static Vec3 pushInsideEntry(Vec3 current) {
        return FestivalBoundaryReturn.pushInside(ENTRY_EXIT_BOUNDS, current);
    }

    private static Vec3 safeInsideEntryTarget(ServerPlayer player, Vec3 preferred) {
        Vec3 target = FestivalBoundaryReturn.findSafeInside(player, ENTRY_EXIT_BOUNDS, preferred, SAFE_ENTRY_RETURN);
        if (target != null) {
            return target;
        }
        return pushInsideEntry(SAFE_ENTRY_RETURN);
    }

    private static boolean isInsideEntryBounds(Vec3 position) {
        return position != null && ENTRY_EXIT_BOUNDS.contains(position);
    }

    private static Component blockedEntryMessage(ServerLevel level) {
        String key = FestivalService.isActiveFestivalEntryClosedForToday(level, FESTIVAL_ID)
            ? "message.stardewcraft.festival.ended"
            : "message.stardewcraft.festival.moonlight_jellies.setup";
        return Component.translatable(key);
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
        List<ServerPlayer> voters = onlineExitVoteParticipants(level);
        if (voters.isEmpty()) {
            return;
        }
        int voteCount = exitVoteCount(voters);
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

    private static void castStartVote(ServerPlayer player) {
        if (player == null || !isParticipant(player) || round.phase != Phase.FREE) {
            return;
        }
        List<ServerPlayer> online = onlineParticipants(player.serverLevel());
        ActiveFestivalConfirmState.VoteProgress progress = CONFIRM_STATE.castVote(
                OpenFestivalConfirmPayload.Action.MOONLIGHT_JELLIES_START,
                player.getUUID(),
                online.stream().map(ServerPlayer::getUUID).toList());
        List<ServerPlayer> voters = onlineVoteParticipants(player.serverLevel(), START_VOTE_PARTICIPANTS);
        if (progress.complete()) {
            startMainEvent(player.serverLevel());
            return;
        }
        for (ServerPlayer participant : voters) {
            if (!START_VOTES.contains(participant.getUUID())) {
                CONFIRM_STATE.prompt(participant, OpenFestivalConfirmPayload.Action.MOONLIGHT_JELLIES_START);
            }
            participant.displayClientMessage(Component.translatable(
                "message.stardewcraft.festival.moonlight_jellies.start_vote_waiting",
                progress.votes(), progress.participants()), true);
        }
    }

    private static void startMainEvent(ServerLevel level) {
        List<ServerPlayer> participants = onlineParticipants(level);
        if (level == null || participants.isEmpty() || round.phase != Phase.FREE) {
            return;
        }
        if (!participants.stream().allMatch(participant ->
                ServerCutsceneTracker.canStartEvent(
                        participant, MAIN_EVENT_CUTSCENE_ID))) {
            CONFIRM_STATE.clearDialog(
                    OpenFestivalConfirmPayload.Action.MOONLIGHT_JELLIES_START);
            CONFIRM_STATE.clearVote(
                    OpenFestivalConfirmPayload.Action.MOONLIGHT_JELLIES_START);
            for (ServerPlayer participant : participants) {
                participant.displayClientMessage(Component.translatable(
                        "message.stardewcraft.festival.moonlight_jellies.unavailable"), true);
            }
            return;
        }
        bindVisit(level);
        round.phase = Phase.READY;
        round.sailingTicks = 0;
        round.cast.clear();
        round.cast.addAll(participants.stream().map(ServerPlayer::getUUID).toList());
        round.completed.clear();
        JELLY_ENTITIES.clear();
        CONFIRM_STATE.clearDialog(OpenFestivalConfirmPayload.Action.MOONLIGHT_JELLIES_START);
        CONFIRM_STATE.clearVote(OpenFestivalConfirmPayload.Action.MOONLIGHT_JELLIES_START);
        changed(level);
        setSessionPhase(level, FestivalSessionPhase.MAIN_EVENT);
        cleanupMainEventEntities(level);
        ensureLanternBoatAt(level, BOAT_START);
        for (ServerPlayer participant : participants) {
            startPlayback(participant);
        }
    }

    private static void finishFestival(ServerLevel level) {
        List<ServerPlayer> participants = onlineParticipants(level);
        boolean debug = FestivalService.isDebugActiveFestival(FESTIVAL_ID);
        setSessionPhase(level, FestivalSessionPhase.ENDING);
        cleanupMainEventEntities(level);

        if (!participants.isEmpty()) {
            FestivalService.applyExitTime(level, FESTIVAL_ID);
        }
        for (ServerPlayer participant : participants) {
            participant.getPersistentData().putBoolean(TAG_PARTICIPATING, false);
            participant.getPersistentData().putBoolean(TAG_MUSIC_SYNCED, false);
            participant.getPersistentData().putBoolean(TAG_LEWIS_DIALOGUE_SEEN, false);
            syncFestivalMusic(participant, FestivalMusicStatePayload.RELEASE);
            FestivalHomecoming.sendHome(participant, FESTIVAL_ID);
        }
        clearFestivalState();
        restoreNpcs(level);
        if (debug) {
            FestivalService.clearDebugActiveFestival(FESTIVAL_ID);
            FestivalMapOverlayManager.beginRestore(level, OVERLAY_ID);
        } else if (level != null) {
            FestivalService.endFestival(level, FESTIVAL_ID);
        }
        if (!participants.isEmpty()) {
            FestivalService.syncExitClock();
        }
    }

    private static void clearFestivalState() {
        LAST_OUTSIDE_ENTRY.clear();
        LAST_INSIDE_ENTRY.clear();
        CONFIRM_STATE.clearAll();
        round = new MoonlightJelliesRound();
        boundSession = null;
        JELLY_ENTITIES.clear();
        boatEntityId = null;
        lanternDisplayEntityId = null;
    }

    private static void startPlayback(ServerPlayer player) {
        int elapsed = round.phase == Phase.SAILING ? round.sailingTicks : -1;
        PacketDistributor.sendToPlayer(player, new CutsceneAnchorPayload(RESUME_ANCHOR, elapsed, 0, 0));
        ActiveFestivalHandlers.startCutsceneOrRecover(player, MAIN_EVENT_CUTSCENE_ID);
    }

    private static void bindVisit(ServerLevel level) {
        if (FestivalService.isDebugActiveFestival(FESTIVAL_ID)) return;
        var session = currentSession(level).orElse(null);
        if (boundSession == session) return;
        if (boatEntityId != null || !JELLY_ENTITIES.isEmpty()) cleanupMainEventEntities(level);
        clearFestivalState();
        boundSession = session;
        if (session != null && session.phase() == FestivalSessionPhase.MAIN_EVENT && session.moonlightJellies() != null) {
            round = session.moonlightJellies();
            selectRoster(level);
            applyGathering(level);
        }
    }

    private static void changed(ServerLevel level) {
        if (boundSession != null) {
            boundSession.setMoonlightJellies(round);
            FestivalWorldData.get(level).setDirty();
        }
    }

    private static void clearRuntimeState(ServerLevel level) {
        if (level != null) {
            for (ServerPlayer player : level.players()) {
                clearClientStateIfNeeded(player);
            }
            cleanupMainEventEntities(level);
        }
        clearFestivalState();
        restoreNpcs(level);
    }

    private static void clearClientStateIfNeeded(ServerPlayer player) {
        if (player == null) {
            return;
        }
        boolean hadState = player.getPersistentData().getBoolean(TAG_PARTICIPATING)
            || player.getPersistentData().getBoolean(TAG_MUSIC_SYNCED)
            || player.getPersistentData().getBoolean(TAG_LEWIS_DIALOGUE_SEEN);
        if (!hadState) {
            return;
        }
        player.getPersistentData().putBoolean(TAG_PARTICIPATING, false);
        player.getPersistentData().putBoolean(TAG_LEWIS_DIALOGUE_SEEN, false);
        if (player.getPersistentData().getBoolean(TAG_MUSIC_SYNCED)) {
            syncFestivalMusic(player, FestivalMusicStatePayload.RELEASE);
        }
        player.getPersistentData().putBoolean(TAG_MUSIC_SYNCED, false);
    }

    private static void syncParticipantMusic(ServerLevel level) {
        if (level == null) {
            return;
        }
        for (ServerPlayer player : level.players()) {
            boolean shouldPlay = isParticipant(player);
            boolean alreadySynced = player.getPersistentData().getBoolean(TAG_MUSIC_SYNCED);
            if (shouldPlay && !alreadySynced) {
                player.getPersistentData().putBoolean(TAG_MUSIC_SYNCED, true);
                syncFestivalMusic(player, FestivalMusicStatePayload.OCEAN_AMBIENCE);
            } else if (!shouldPlay && alreadySynced) {
                player.getPersistentData().putBoolean(TAG_MUSIC_SYNCED, false);
                syncFestivalMusic(player, FestivalMusicStatePayload.RELEASE);
            }
        }
    }

    private static void syncFestivalMusic(ServerPlayer player, String track) {
        if (player != null) {
            PacketDistributor.sendToPlayer(player, new FestivalMusicStatePayload(track));
        }
    }

    private static boolean presentViewer(ServerLevel level, UUID id) {
        ServerPlayer viewer = level.getServer().getPlayerList().getPlayer(id);
        return viewer != null && viewer.serverLevel() == level && !viewer.hasDisconnected() && isParticipant(viewer);
    }

    private static void tickMainEvent(ServerLevel level) {
        if (level == null || round.phase == Phase.FREE) {
            return;
        }
        if (round.cast.stream().noneMatch(id -> presentViewer(level, id))) return;
        Map<BlockPos, Integer> lights = new LinkedHashMap<>();
        if (round.phase == Phase.SAILING) {
            if (round.sailingTicks < Integer.MAX_VALUE) round.sailingTicks++;
            changed(level);
            stageResidents(level, round.sailingTicks);
            updateShoal(level, lights);
        }
        // Original candleBoatMove travels two pixels per 60 Hz update, straight out to sea.
        Vec3 boat = BOAT_START.add(0, 0, round.sailingTicks * (6.0 / 64.0));
        if (boat.z < JELLY_WATER_BOUNDS.maxZ) {
            ensureLanternBoatAt(level, boat);
            lights.merge(BlockPos.containing(boat.add(0, 1, 0)), 12, Math::max);
        } else {
            discardBoat(level);
        }
        FestivalWorldData.get(level).moonlightLights.refresh(level, lights);
    }

    private static void stageResidents(ServerLevel level, int tick) {
        if (!secondYearMap && tick == 1) pose(level, "pam", "jellies_watch");
        if (tick == 18) {
            var lewis = actors.findActorEntity(level, "lewis");
            if (lewis != null) lewis.clearStagedAnimation(LEWIS_LAUNCH);
        }
        if (secondYearMap) {
            switch (tick) {
                case 710 -> emote(level, "robin", 16);
                case 720 -> emote(level, "jodi", 56);
                case 730 -> jump(level, "maru");
                case 740 -> emote(level, "penny", 20);
                case 765 -> emote(level, "caroline", 16);
                case 790 -> actors.walkToStation("robin", point(65, 60, 156, 'E'));
                case 805 -> actors.walkToStation("demetrius", point(67, 60, 156, 'W'));
                case 845 -> actors.walkToStation("robin", point(65, 60, 156, 'S'));
                case 860 -> actors.walkToStation("demetrius", point(67, 60, 156, 'S'));
                case 910 -> actors.walkToStation("willy", point(73, 60, 156, 'S'));
                case 938 -> pose(level, "willy", "jellies_sit");
                case 1030 -> actors.walkToStation("jodi", point(37, 60, 159, 'S'));
                case 1160 -> actors.walkToStation("vincent", point(34, 60, 159, 'S'));
                case 1200 -> jump(level, "vincent");
                case 1350 -> actors.walkToStation("lewis", point(55, 60, 156, 'S'));
                case 1380 -> pose(level, "lewis", "jellies_sit");
                case 1390 -> actors.walkToStation("demetrius", point(67, 60, 156, 'N'));
                case 1410 -> actors.walkToStation("caroline", point(74, 60, 154, 'E'));
                case 1430 -> actors.walkToStation("pierre", point(75, 60, 154, 'W'));
            }
        } else {
            switch (tick) {
                case 20 -> actors.walkToStation("lewis", point(55, 60, 155, 'S'));
                case 710 -> emote(level, "jodi", 16);
                case 726 -> emote(level, "emily", 16);
                case 740 -> emote(level, "abigail", 56);
                case 910 -> actors.walkToStation("jas", point(54, 60, 146, 'W'));
                case 930 -> jump(level, "jas");
                case 940 -> emote(level, "jas", 20);
                case 1030 -> actors.walkToStation("caroline", point(34, 60, 142, 'W'));
                case 1110 -> actors.walkToStation("abigail", point(36, 60, 159, 'S'));
                case 1140 -> pose(level, "abigail", "jellies_sit");
                case 1250 -> pose(level, "lewis", "jellies_sit");
                case 1240 -> pose(level, "haley", "daily_photo_play");
                case 1360 -> pose(level, "emily", "jellies_wonder");
                case 1220 -> actors.walkToStation("lewis", point(55, 60, 156, 'S'));
                case 1420 -> actors.walkToStation("clint", point(81, 60, 156, 'S'));
            }
        }
    }

    private static void pose(ServerLevel level, String id, String action) {
        var npc = actors.findActorEntity(level, id);
        if (npc != null) npc.setStagedAnimation(id, "animation." + id + "." + action, level.getGameTime());
    }

    private static void emote(ServerLevel level, String id, int frame) {
        var npc = actors.findActorEntity(level, id);
        if (npc != null) PacketDistributor.sendToPlayersTrackingEntity(npc,
                new com.stardew.craft.network.payload.EmoteBroadcastPayload(npc.getId(), frame));
    }

    private static void jump(ServerLevel level, String id) {
        var npc = actors.findActorEntity(level, id);
        if (npc != null && npc.onGround()) {
            npc.setDeltaMovement(npc.getDeltaMovement().add(0, .42, 0));
            npc.hasImpulse = true;
        }
    }

    private static void ensureLanternBoatAt(ServerLevel level, Vec3 position) {
        if (!level.areEntitiesLoaded(ChunkPos.asLong(BlockPos.containing(position)))) return;
        Entity boat = boatEntityId == null ? null : level.getEntity(boatEntityId);
        if (boat == null || boat.isRemoved()) {
            boat = new Boat(EntityType.BOAT, level) {
                @Override public boolean shouldBeSaved() { return false; }
                @Override public net.minecraft.world.InteractionResult interact(net.minecraft.world.entity.player.Player player,
                        net.minecraft.world.InteractionHand hand) { return net.minecraft.world.InteractionResult.PASS; }
                @Override protected boolean canAddPassenger(Entity passenger) { return passenger instanceof Display.ItemDisplay; }
            };
            boat.setInvulnerable(true);
            boat.setNoGravity(true);
            boat.addTag(EVENT_ENTITY_TAG);
            boat.setPos(position);
            if (boatEntityId != null) boat.setUUID(boatEntityId);
            if (!level.addFreshEntity(boat)) return;
            boatEntityId = boat.getUUID();
        }
        Entity display = lanternDisplayEntityId == null ? null : level.getEntity(lanternDisplayEntityId);
        Display.ItemDisplay lantern;
        if (display instanceof Display.ItemDisplay existing && !existing.isRemoved()) {
            lantern = existing;
        } else {
            lantern = new Display.ItemDisplay(EntityType.ITEM_DISPLAY, level) {
                @Override public boolean shouldBeSaved() { return false; }
            };
            lantern.addTag(EVENT_ENTITY_TAG);
            lantern.setInvulnerable(true);
            lantern.setNoGravity(true);
            lantern.getSlot(0).set(new ItemStack(ModItems.WATER_LANTERN.get()));
            lantern.setPos(position);
            if (lanternDisplayEntityId != null) lantern.setUUID(lanternDisplayEntityId);
            if (!level.addFreshEntity(lantern)) return;
            lanternDisplayEntityId = lantern.getUUID();
        }
        placeBoatAndLantern(boat, lantern, position);
    }

    @net.minecraftforge.eventbus.api.SubscribeEvent
    public static void onLegacyPropLoad(net.minecraftforge.event.entity.EntityJoinLevelEvent event) {
        if (event.loadedFromDisk() && event.getLevel() instanceof ServerLevel level
            && level.dimension() == ModDimensions.STARDEW_VALLEY && event.getEntity().getTags().contains(EVENT_ENTITY_TAG)) {
            event.setCanceled(true);
        }
    }

    private static void discardBoat(ServerLevel level) {
        Entity lantern = lanternDisplayEntityId == null ? null : level.getEntity(lanternDisplayEntityId);
        Entity boat = boatEntityId == null ? null : level.getEntity(boatEntityId);
        if (lantern != null) lantern.discard();
        if (boat != null) boat.discard();
        lanternDisplayEntityId = null;
        boatEntityId = null;
    }

    private static void placeBoatAndLantern(Entity boat, Display.ItemDisplay lantern, Vec3 position) {
        boat.moveTo(position.x, position.y, position.z, 0.0F, 0.0F);
        boat.setYRot(0.0F);
        boat.setYHeadRot(0.0F);
        boat.setDeltaMovement(Vec3.ZERO);
        boat.setGlowingTag(false);
        boat.hasImpulse = false;

        if (lantern.getVehicle() != boat) {
            lantern.startRiding(boat, true);
        }
        lantern.moveTo(position.x, position.y + 0.34D, position.z - 0.18D, 0.0F, 0.0F);
        lantern.setYRot(0.0F);
        lantern.setDeltaMovement(Vec3.ZERO);
        lantern.setGlowingTag(false);
        setDisplayFullBright(lantern);
        lantern.hasImpulse = false;
    }

    private static void updateShoal(ServerLevel level, Map<BlockPos, Integer> lights) {
        for (int i = 0; i < MoonlightShoal.SWIMMERS.size(); i++) {
            var spec = MoonlightShoal.SWIMMERS.get(i);
            long age = (long) round.sailingTicks - MoonlightShoal.ARRIVAL_TICK - spec.delayTicks();
            if (age < 0) continue;
            Vec3 pos = spec.beachPosition(age);
            if (!level.areEntitiesLoaded(ChunkPos.asLong(BlockPos.containing(pos)))) continue;
            var id = JELLY_ENTITIES.get(i);
            Entity existing = id == null ? null : level.getEntity(id);
            MoonlightJellyEntity jelly;
            if (existing instanceof MoonlightJellyEntity live && live.isAlive()) {
                jelly = live;
            } else {
                jelly = new MoonlightJellyEntity(level, pos.x, pos.y, pos.z);
                jelly.addTag(EVENT_ENTITY_TAG);
                jelly.setFestivalForm(spec.form() == MoonlightShoal.Form.SMALL, spec.form() == MoonlightShoal.Form.GREEN, level.getGameTime() - age);
                if (id != null) jelly.setUUID(id);
                if (!level.addFreshEntity(jelly)) continue;
                JELLY_ENTITIES.put(i, jelly.getUUID());
            }
            jelly.moveTo(pos.x, pos.y, pos.z, 0, 0);
            lights.merge(BlockPos.containing(pos.add(0, 1.6, 0)), jelly.green() ? 12 : 9, Math::max);
        }
    }

    private static void cleanupMainEventEntities(ServerLevel level) {
        if (level == null) return;
        AABB bounds = JELLY_WATER_BOUNDS.inflate(64, 24, 24);
        level.getEntitiesOfClass(Entity.class, bounds, entity -> entity.getTags().contains(EVENT_ENTITY_TAG))
            .forEach(Entity::discard);
        var lights = FestivalWorldData.get(level).moonlightLights;
        if (!lights.isEmpty()) lights.refresh(level, Map.of());
        boatEntityId = null;
        lanternDisplayEntityId = null;
        JELLY_ENTITIES.clear();
    }

    private static Method resolveDisplayBrightnessMethod() {
        try {
            Method method = Display.class.getDeclaredMethod("setBrightnessOverride", net.minecraft.util.Brightness.class);
            method.setAccessible(true);
            return method;
        } catch (ReflectiveOperationException | SecurityException ignored) {
            return null;
        }
    }

    private static void setDisplayFullBright(Display display) {
        if (display == null || DISPLAY_BRIGHTNESS_METHOD == null) {
            return;
        }
        try {
            DISPLAY_BRIGHTNESS_METHOD.invoke(display, net.minecraft.util.Brightness.FULL_BRIGHT);
        } catch (ReflectiveOperationException | RuntimeException ignored) {
        }
    }

    private static void tickActors(ServerLevel level, boolean activeRequested) {
        if (activeRequested && (round.phase == Phase.FREE || round.phase == Phase.READY)) {
            ensureLanternBoatAt(level, BOAT_START);
        }
        if (activeRequested && !actors.isActorsActive()) {
            selectRoster(level);
            applyGathering(level);
        }
        actors.tick(level, activeRequested,round.phase==Phase.FREE);
    }

    private static boolean isActiveMoonlightJelliesDay() {
        return FestivalService.getActiveFestivalToday()
            .filter(definition -> FESTIVAL_ID.equalsIgnoreCase(definition.id()))
            .isPresent();
    }

    private static boolean hasCurrentSessionParticipant(ServerLevel level) {
        return currentSession(level)
            .map(session -> !session.participants().isEmpty())
            .orElse(false);
    }

    private static void setSessionPhase(ServerLevel level, FestivalSessionPhase phase) {
        if (FestivalService.isDebugActiveFestival(FESTIVAL_ID)) return;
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

    private static List<ServerPlayer> onlineParticipants(ServerLevel level) {
        if (level == null) {
            return List.of();
        }
        return level.players().stream().filter(MoonlightJelliesFestivalService::isParticipant).toList();
    }

    private static List<ServerPlayer> onlineExitVoteParticipants(ServerLevel level) {
        if (level == null) {
            return List.of();
        }
        if (EXIT_VOTE_PARTICIPANTS.isEmpty()) {
            return onlineParticipants(level);
        }
        return level.players().stream()
            .filter(player -> EXIT_VOTE_PARTICIPANTS.contains(player.getUUID()))
            .filter(MoonlightJelliesFestivalService::isParticipant)
            .toList();
    }

    private static List<ServerPlayer> onlineVoteParticipants(ServerLevel level, Set<UUID> voteParticipants) {
        if (level == null) {
            return List.of();
        }
        if (voteParticipants == null || voteParticipants.isEmpty()) {
            return onlineParticipants(level);
        }
        return level.players().stream()
            .filter(player -> voteParticipants.contains(player.getUUID()))
            .filter(MoonlightJelliesFestivalService::isParticipant)
            .toList();
    }

    private static List<ServerPlayer> onlineSnapshotParticipants(ServerLevel level, Set<UUID> snapshot) {
        if (level == null || snapshot == null || snapshot.isEmpty()) {
            return List.of();
        }
        return level.players().stream()
            .filter(player -> snapshot.contains(player.getUUID()))
            .filter(MoonlightJelliesFestivalService::isParticipant)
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

    private static int exitVoteCount(List<ServerPlayer> voters) {
        int count = 0;
        for (ServerPlayer voter : voters) {
            if (EXIT_VOTES.contains(voter.getUUID())) {
                count++;
            }
        }
        return count;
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

    private static String fmt(Vec3 position) {
        if (position == null) {
            return "<none>";
        }
        return String.format(Locale.ROOT, "(%.1f,%.1f,%.1f)", position.x, position.y, position.z);
    }

    private static Map<String, FestivalNpcActorRuntime.ActorDefinition> createActors(boolean includeLeo, boolean secondYear, boolean includeKent) {
        var definitions = new ArrayList<FestivalNpcActorRuntime.ActorDefinition>();
        for (var resident : MoonlightBeach.RESIDENTS) {
            var start = resident.setup(secondYear);
            if (start == null || resident.id().equals("leo") && !includeLeo || resident.id().equals("kent") && !includeKent) continue;
            definitions.add(MoonlightBeach.setupActor(resident.id(), start, secondYear));
        }
        return actorMap(definitions);
    }
}
