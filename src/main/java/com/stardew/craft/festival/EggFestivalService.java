package com.stardew.craft.festival;

import com.stardew.craft.port.PortEntities;
import com.stardew.craft.server.ServerScopedState;
import com.stardew.craft.StardewCraft;
import com.stardew.craft.core.ModDimensions;
import com.stardew.craft.cutscene.server.ServerCutsceneTracker;
import com.stardew.craft.item.ModItems;
import com.stardew.craft.network.ItemPickupHudPacket;
import com.stardew.craft.network.payload.EggFestivalCutsceneStatePayload;
import com.stardew.craft.network.payload.FestivalHudStatePayload;
import com.stardew.craft.network.payload.FestivalMusicStatePayload;
import com.stardew.craft.network.payload.OpenFestivalConfirmPayload;
import com.stardew.craft.player.PlayerStardewDataAPI;
import com.stardew.craft.player.PlayerDisplayName;
import com.stardew.craft.sound.ModSounds;
import com.stardew.craft.time.StardewTimeManager;
import com.stardew.craft.warp.ModTeleport;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.DoubleTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundSource;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Interaction;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import com.stardew.craft.network.payload.EggHuntHudPayload;
import com.stardew.craft.port.net.neoforged.neoforge.network.PacketDistributor;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

public final class EggFestivalService {
    public static final String FESTIVAL_ID = "spring13";
    private static final ResourceLocation PROGRESS_FESTIVAL_ID =
            new ResourceLocation(
                    StardewCraft.MODID, "spring13");
    private static final ResourceLocation EGG_HUNT_ACTIVITY_ID =
            new ResourceLocation(
                    StardewCraft.MODID, "egg_hunt");
    private static final String OVERLAY_ID = "Town-EggFestival";
    private static final String MAIN_EVENT_CUTSCENE_ID = "egg_festival_main_event";
    private static final String AWARD_CUTSCENE_ID = "egg_festival_award";

    private static final BlockPos FESTIVAL_MIN = new BlockPos(-46, 64, -36);
    private static final BlockPos FESTIVAL_MAX = new BlockPos(137, 84, 61);
    private static final AABB FESTIVAL_BOUNDS = inclusiveBox(FESTIVAL_MIN, FESTIVAL_MAX).expandTowards(0.0D, -1.0D, 0.0D);
    // The source also spawns eggs behind the northern boundary.
    private static final AABB EGG_ENTITY_BOUNDS = FESTIVAL_BOUNDS.expandTowards(0, 0, -40);
    private static final BlockPos ENTRY_POS = new BlockPos(-13, 64, -8);
    private static final double SAFE_BOUNDARY_MARGIN = 4.0D;
    private static final float ENTRY_YAW = -90.0F;


    private static final String TAG_PARTICIPATING = "stardewcraft_egg_festival_participating";
    private static final String TAG_HUD_HIDDEN = "stardewcraft_egg_festival_hud_hidden";
    private static final String TAG_SHOP_OPENED = "stardewcraft_egg_festival_shop_opened";
    private static final String PENDING_PRIZE = "stardewcraft_egg_hunt_prize_year";
    private static final Set<UUID> DEBUG_PRIZE_CLAIMS = ServerScopedState.track("EggFestivalService.DEBUG_PRIZE_CLAIMS", new LinkedHashSet<>());
    private static final String TAG_EGG_ROOT = "stardewcraft_egg_festival_egg";
    private static final String TAG_EGG_DISPLAY = "stardewcraft_egg_festival_egg_display";
    private static final String TAG_EGG_INTERACTION = "stardewcraft_egg_festival_egg_interaction";
    private static final String TAG_EGG_ID_PREFIX = "stardewcraft_egg_festival_egg_id_";

    private static final double EGG_INTERACTION_OFFSET_X = 0.5D;
    private static final double EGG_INTERACTION_OFFSET_Y = 0.0D;
    private static final double EGG_INTERACTION_OFFSET_Z = 0.5D;
    private static final float EGG_INTERACTION_WIDTH = 1.0F;
    private static final float EGG_INTERACTION_HEIGHT = 0.625F;
    private static final int EGG_HUNT_DURATION_TICKS = 52 * 20;

    // Paths layer in original x-major order. Coordinates are the corresponding ground surfaces in the MC town.
    private static final List<EggSpot> ODD_YEAR_EGG_SPOTS = List.of(
        new EggSpot(-41, 64, 45, 4),
        new EggSpot(-30, 64, -4, 3),
        new EggSpot(-28, 66, -61, 1),
        new EggSpot(-32, 64, 19, 4),
        new EggSpot(-15, 64, 16, 2),
        new EggSpot(-17, 64, 5, 1),
        new EggSpot(-15, 66, -69, 4),
        new EggSpot(-23, 64, 40, 2),
        new EggSpot(-6, 64, -4, 3),
        new EggSpot(-7, 66, -47, 1),
        new EggSpot(-3, 64, -13, 3),
        new EggSpot(-7, 66, -64, 3),
        new EggSpot(1, 64, -15, 4),
        new EggSpot(6, 64, -10, 1),
        new EggSpot(14, 64, 38, 1),
        new EggSpot(22, 64, 51, 4),
        new EggSpot(21, 64, 19, 2),
        new EggSpot(36, 64, 55, 1),
        new EggSpot(27, 64, 32, 2),
        new EggSpot(36, 64, 44, 4),
        new EggSpot(28, 64, 1, 3),
        new EggSpot(36, 64, 34, 4),
        new EggSpot(44, 64, 59, 2),
        new EggSpot(55, 64, -17, 1),
        new EggSpot(35, 64, 19, 1),
        new EggSpot(63, 64, -8, 4),
        new EggSpot(70, 64, 44, 4),
        new EggSpot(68, 64, 32, 4),
        new EggSpot(77, 64, 50, 1),
        new EggSpot(80, 64, 48, 3),
        new EggSpot(85, 64, 3, 3),
        new EggSpot(98, 64, -19, 1)
    );
    private static final List<EggSpot> EVEN_YEAR_EGG_SPOTS = List.of(
        new EggSpot(-42, 64, 41, 1),
        new EggSpot(-30, 64, -4, 3),
        new EggSpot(-28, 64, -8, 2),
        new EggSpot(-34, 64, 11, 1),
        new EggSpot(-31, 64, 19, 1),
        new EggSpot(-28, 64, 4, 4),
        new EggSpot(-26, 66, -63, 1),
        new EggSpot(-23, 65, 39, 1),
        new EggSpot(-9, 66, -64, 2),
        new EggSpot(-3, 64, -13, 2),
        new EggSpot(-2, 64, 21, 2),
        new EggSpot(-3, 66, -51, 1),
        new EggSpot(3, 64, 44, 3),
        new EggSpot(7, 64, -6, 2),
        new EggSpot(8, 64, 48, 4),
        new EggSpot(6, 64, -13, 3),
        new EggSpot(10, 64, 39, 1),
        new EggSpot(12, 66, -48, 3),
        new EggSpot(18, 64, 21, 4),
        new EggSpot(17, 64, 35, 2),
        new EggSpot(20, 64, 2, 4),
        new EggSpot(27, 64, 19, 4),
        new EggSpot(40, 64, 54, 2),
        new EggSpot(40, 66, -38, 3),
        new EggSpot(36, 64, 44, 4),
        new EggSpot(36, 64, 38, 1),
        new EggSpot(33, 64, -6, 2),
        new EggSpot(35, 64, 20, 1),
        new EggSpot(51, 64, 43, 4),
        new EggSpot(66, 64, 38, 3),
        new EggSpot(69, 64, -12, 4),
        new EggSpot(57, 64, 18, 2),
        new EggSpot(75, 64, 50, 4),
        new EggSpot(71, 64, -4, 4),
        new EggSpot(89, 64, 48, 1)
    );
    // Saved rounds created before the two map layouts keep their original spot indices.
    private static final List<EggSpot> LEGACY_EGG_SPOTS = List.of(
        new EggSpot(-2.5D, 64.0D, -21.8125D),
        new EggSpot(3.25D, 64.0D, -22.9375D),
        new EggSpot(-2.5D, 64.0D, -21.8125D),
        new EggSpot(4.1875D, 64.0D, -10.8125D),
        new EggSpot(-6.0D, 64.0D, -4.5625D),
        new EggSpot(-30.9375D, 64.0D, -4.5625D),
        new EggSpot(35.6875D, 64.0D, -9.5D),
        new EggSpot(58.393310546875D, 64.0D, 1.4375D),
        new EggSpot(67.5625D, 64.0D, 0.0D),
        new EggSpot(82.1875D, 64.0D, 6.5625D),
        new EggSpot(47.875D, 64.0D, 21.125D),
        new EggSpot(61.5D, 64.0D, 25.4375D),
        new EggSpot(40.1875D, 64.0D, 28.75D),
        new EggSpot(24.8125D, 64.0D, 22.125D),
        new EggSpot(31.0D, 64.0D, 32.375D),
        new EggSpot(20.3125D, 64.0D, 35.8125D),
        new EggSpot(37.375D, 64.0D, 43.6875D),
        new EggSpot(20.646742172468123D, 64.0D, 51.25D),
        new EggSpot(29.3125D, 64.0D, 49.125D),
        new EggSpot(43.125D, 64.0D, 47.25D),
        new EggSpot(69.75D, 64.0D, 47.25D),
        new EggSpot(75.9375D, 64.0D, 47.1875D),
        new EggSpot(-18.75D, 64.0D, 18.875D),
        new EggSpot(-36.955322265625D, 64.0D, 25.1875D),
        new EggSpot(-12.875D, 64.0D, 40.8125D),
        new EggSpot(-29.6875D, 64.0D, 46.0625D),
        new EggSpot(-13.5625D, 64.0D, 0.875D),
        new EggSpot(25.409485322311774D, 65.0D, 3.0625D)
    );

    private static final ActiveFestivalConfirmState CONFIRM_STATE = new ActiveFestivalConfirmState(EggFestivalService::onPlayerConfirmed);
    private static final Map<UUID, Vec3> LAST_OUTSIDE = ServerScopedState.track("EggFestivalService.LAST_OUTSIDE", new LinkedHashMap<>());
    private static final Map<UUID, Vec3> LAST_INSIDE = ServerScopedState.track("EggFestivalService.LAST_INSIDE", new LinkedHashMap<>());
    private static final Set<UUID> START_VOTES = CONFIRM_STATE.votes(OpenFestivalConfirmPayload.Action.START_CONTEST);
    private static final Set<UUID> START_VOTE_PARTICIPANTS = CONFIRM_STATE.voteParticipants(OpenFestivalConfirmPayload.Action.START_CONTEST);
    private static final Set<UUID> EXIT_VOTES = CONFIRM_STATE.votes(OpenFestivalConfirmPayload.Action.EXIT);
    private static final Set<UUID> EXIT_VOTE_PARTICIPANTS = CONFIRM_STATE.voteParticipants(OpenFestivalConfirmPayload.Action.EXIT);
    private static final Map<UUID, PlayerPose> DEBUG_RETURN_POSES = ServerScopedState.track("EggFestivalService.DEBUG_RETURN_POSES", new LinkedHashMap<>());
    private static EggHuntRound round = new EggHuntRound();
    private static FestivalSessionState boundSession;
    private static boolean restoreStaging;
    private static ServerLevel cleanedInactiveLevel;
    private static final Set<Integer> pendingEggSpots = ServerScopedState.track("EggFestivalService.pendingEggSpots", new LinkedHashSet<>());
    private static long lastEggHuntHudTick = -1L;

    private EggFestivalService() {
    }

    public static void tick(ServerLevel level) {
        if (level == null) {
            return;
        }
        boolean activeDay = FestivalService.getActiveFestivalToday()
            .filter(definition -> FESTIVAL_ID.equals(definition.id()))
            .isPresent();
        if (!activeDay) {
            if (cleanedInactiveLevel != level) {
                clearRuntimeState(level);
                cleanedInactiveLevel = level;
            }
            return;
        }

        cleanedInactiveLevel = null;
        bindSavedRound(level);
        // Pre-checkpoint worlds cannot distinguish a played award from an unfinished intro.
        if (boundSession != null && boundSession.phase() == FestivalSessionPhase.MAIN_EVENT
            && boundSession.eggHunt() == null && hasOnlineParticipant(level)) {
            finishFestival(level);
            return;
        }
        for (ServerPlayer player : level.players()) {
            tickPlayer(level, player);
        }
        tickEggHunt(level);
        advanceCompletedCutscene(level);
    }

    public static void tickNpcActors(ServerLevel level) {
        if (level == null) {
            return;
        }
        boolean activeDay = FestivalService.getActiveFestivalToday()
            .filter(definition -> FESTIVAL_ID.equals(definition.id()))
            .isPresent();
        if (!activeDay) {
            EggFestivalNpcService.tick(level, false);
            return;
        }
        boolean overlayApplied = FestivalMapOverlayManager.isApplied(level, OVERLAY_ID);
        boolean venueActive = overlayApplied && (FestivalService.isActiveFestivalEntryOpen(level, FESTIVAL_ID) || hasOnlineParticipant(level));
        EggFestivalNpcService.tick(level, venueActive);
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

        if (action == OpenFestivalConfirmPayload.Action.START_CONTEST) {
            if (!isParticipant(player)) {
                return;
            }
            if (confirmed) {
                castStartVote(player);
            } else {
                START_VOTES.remove(player.getUUID());
                player.displayClientMessage(Component.translatable("message.stardewcraft.festival.egg.start_vote_cancelled"), true);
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

    public static void onPlayerLogin(ServerPlayer player) {
        if (player == null) {
            return;
        }
        boolean visiting = isParticipant(player);
        if (visiting) {
            bindSavedRound(player.serverLevel());
            if (round.phase == EggHuntRound.Phase.AWARD_CUTSCENE && round.winners.containsKey(player.getUUID())
                && !FestivalService.isDebugActiveFestival(FESTIVAL_ID)) {
                if (boundSession != null) player.getPersistentData().putInt(PENDING_PRIZE, boundSession.year());
            }
        }
        if (!visiting || round.phase != EggHuntRound.Phase.AWARD_CUTSCENE || round.awardDone.contains(player.getUUID())) deliverPendingPrize(player);
        if (!visiting && !player.getPersistentData().getBoolean(TAG_PARTICIPATING)
            && !player.getPersistentData().getBoolean(TAG_HUD_HIDDEN)) {
            return;
        }
        player.getPersistentData().putBoolean(TAG_PARTICIPATING, visiting);
        player.getPersistentData().putBoolean(TAG_HUD_HIDDEN, visiting);
        PacketDistributor.sendToPlayer(player, new FestivalHudStatePayload(visiting));
        syncFestivalMusic(player, visiting ? currentFestivalMusicTrack() : FestivalMusicStatePayload.RELEASE);
        if (visiting && round.phase == EggHuntRound.Phase.EGG_HUNT_ACTIVE) updateEggHuntDisplays(player.serverLevel());
        if (visiting && round.phase == EggHuntRound.Phase.MAIN_EVENT_INTRO && FestivalCutsceneBarrier.needsPlayback(
            player.getUUID(), round.entrants, round.introDone)) {
            var cast = onlineSnapshotParticipants(player.serverLevel(), round.entrants);
            sendCutsceneState(List.of(player), cast, 0);
            ActiveFestivalHandlers.startCutsceneOrRecover(player, MAIN_EVENT_CUTSCENE_ID);
        } else if (visiting && round.phase == EggHuntRound.Phase.AWARD_CUTSCENE && FestivalCutsceneBarrier.needsPlayback(
            player.getUUID(), round.awardCast, round.awardDone)) {
            var cast = onlineSnapshotParticipants(player.serverLevel(), round.awardCast);
            sendCutsceneState(List.of(player), cast, awardWinnerMask(cast));
            ActiveFestivalHandlers.startCutsceneOrRecover(player, AWARD_CUTSCENE_ID);
        }
    }

    public static void onPlayerLogout(ServerPlayer player) {
        if (player == null) {
            return;
        }
        CONFIRM_STATE.clearPlayer(player.getUUID());
        if (!START_VOTE_PARTICIPANTS.isEmpty()) {
            checkStartVote(player.serverLevel());
        }
        if (!EXIT_VOTE_PARTICIPANTS.isEmpty()) {
            checkExitVote(player.serverLevel());
        }
    }

    public static boolean isParticipant(ServerPlayer player) {
        return FestivalService.isVenueParticipant(player, FESTIVAL_ID, TAG_PARTICIPATING);
    }

    public static boolean isEggHuntActive() {
        return round.phase == EggHuntRound.Phase.EGG_HUNT_ACTIVE;
    }

    public static boolean hasEggHuntStarted() {
        return round.phase == EggHuntRound.Phase.EGG_HUNT_ACTIVE
                || isEggHuntFinished();
    }

    public static boolean isEggHuntFinished() {
        return round.phase == EggHuntRound.Phase.AWARD_CUTSCENE
                || round.phase == EggHuntRound.Phase.FESTIVAL_ENDING;
    }

    public static int eggHuntScore(UUID playerId) {
        return playerId == null
                ? 0 : round.score(playerId);
    }

    public static int eggHuntTarget(ServerLevel level) {
        return eggsNeededToWin(
                level == null ? 1 : onlineParticipants(level).size());
    }

    public static boolean isMainEventCutsceneActive() {
        return round.phase == EggHuntRound.Phase.MAIN_EVENT_INTRO
            || round.phase == EggHuntRound.Phase.AWARD_CUTSCENE
            || round.phase == EggHuntRound.Phase.FESTIVAL_ENDING;
    }

    private static boolean isActiveEggFestivalDay() {
        return FestivalService.getActiveFestivalToday()
            .filter(definition -> FESTIVAL_ID.equals(definition.id()))
            .isPresent();
    }

    public static void startDebugFestival(ServerLevel level) {
        if (level == null) {
            return;
        }
        FestivalService.setDebugActiveFestival(FESTIVAL_ID);

        CONFIRM_STATE.clearAll();
        resetMainEventState();
        for (ServerPlayer player : level.players()) {
            DEBUG_RETURN_POSES.putIfAbsent(player.getUUID(), new PlayerPose(player.position(), player.getYRot(), player.getXRot()));
            player.getPersistentData().putBoolean(TAG_PARTICIPATING, true);
            player.getPersistentData().putBoolean(TAG_SHOP_OPENED, false);
            syncHud(player, true);
            ModTeleport.to(player, level, ENTRY_POS, ENTRY_YAW, 0.0F);
            LAST_INSIDE.put(player.getUUID(), Vec3.atBottomCenterOf(ENTRY_POS));
        }
        EggFestivalNpcService.requestDebugStart(level);
    }

    public static void restoreDebugFestival(ServerLevel level) {
        if (level == null) {
            return;
        }
        FestivalService.clearDebugActiveFestival(FESTIVAL_ID);
        for (ServerPlayer player : level.players()) {
            player.getPersistentData().putBoolean(TAG_PARTICIPATING, false);
            player.getPersistentData().putBoolean(TAG_SHOP_OPENED, false);
            syncHud(player, false);
            PlayerPose pose = DEBUG_RETURN_POSES.remove(player.getUUID());
            if (pose != null) {
                ModTeleport.to(player, level, pose.position().x, pose.position().y, pose.position().z, pose.yaw(), pose.pitch());
            }
        }
        DEBUG_RETURN_POSES.clear();
        LAST_OUTSIDE.clear();
        LAST_INSIDE.clear();
        CONFIRM_STATE.clearAll();
        clearEggHuntEntities(level);
        resetMainEventState();

        EggFestivalNpcService.restore(level);
    }

    public static boolean tryStartMainEvent(ServerPlayer player) {
        if (player == null || !isParticipant(player)) {
            return false;
        }
        bindSavedRound(player.serverLevel());
        if (boundSession != null && boundSession.phase() == FestivalSessionPhase.MAIN_EVENT && boundSession.eggHunt() == null) return true;
        if (round.phase == EggHuntRound.Phase.EGG_HUNT_PENDING_POINTS) {
            player.displayClientMessage(Component.translatable("message.stardewcraft.festival.egg.hunt_missing_points"), false);
            return true;
        }
        if (round.phase == EggHuntRound.Phase.MAIN_EVENT_INTRO || round.phase == EggHuntRound.Phase.AWARD_CUTSCENE) {
            return true;
        }
        if (round.phase == EggHuntRound.Phase.EGG_HUNT_ACTIVE) {
            player.displayClientMessage(Component.translatable("message.stardewcraft.festival.egg.hunt_in_progress"), true);
            return true;
        }
        if (round.phase == EggHuntRound.Phase.FESTIVAL_ENDING) {
            return true;
        }
        promptStartContest(player);
        return true;
    }

    public static String debugMainEventStatus(ServerLevel level) {
        int participants = level == null ? 0 : onlineParticipants(level).size();
        return "Egg Festival main event: phase=" + round.phase.name()
            + " mainDone=" + round.introDone.size() + "/" + participants
            + " awardDone=" + round.awardDone.size() + "/" + participants
            + " timer=" + eggHuntSecondsRemaining(level)
            + " eggsCollected=" + round.spotOwners.size();
    }

    private static void tickEggHunt(ServerLevel level) {
        if (round.phase == EggHuntRound.Phase.FREE || onlineSnapshotParticipants(level, round.entrants).isEmpty()) return;
        if (restoreStaging) {
            restoreStaging = false;
            if (round.phase == EggHuntRound.Phase.EGG_HUNT_ACTIVE) {
                EggFestivalNpcService.startHuntStage(level);
                queueEggSpots();
            } else if (round.phase == EggHuntRound.Phase.MAIN_EVENT_INTRO && round.introStaged) {
                EggFestivalNpcService.startMainEventStage(level);
            } else if (round.phase == EggHuntRound.Phase.AWARD_CUTSCENE && round.awardStaged) {
                EggFestivalNpcService.startAwardStage(level);
            }
        }
        if (round.phase == EggHuntRound.Phase.EGG_HUNT_ACTIVE) {
            reconcileEggSpots(level);
            if (--round.remainingTicks <= 0) {
                endEggHunt(level);
            } else if (level.getGameTime() != lastEggHuntHudTick && level.getGameTime() % 10L == 0L) {
                lastEggHuntHudTick = level.getGameTime();
                updateEggHuntDisplays(level);
            }
            FestivalWorldData.get(level).setDirty();
        }
    }

    private static void bindSavedRound(ServerLevel level) {
        if (FestivalService.isDebugActiveFestival(FESTIVAL_ID)) return;
        FestivalSessionState session = FestivalWorldData.get(level).getSession(FESTIVAL_ID).orElse(null);
        var time = StardewTimeManager.get();
        if (session != null && (session.year() != time.getCurrentYear() || session.season() != time.getCurrentSeason()
            || session.day() != time.getCurrentDay())) session = null;
        if (boundSession == session) return;
        resetMainEventState();
        boundSession = session;
        if (session != null && session.phase() == FestivalSessionPhase.MAIN_EVENT && session.eggHunt() != null) {
            round = session.eggHunt();
            restoreStaging = true;
        }
    }

    private static void tickPlayer(ServerLevel level, ServerPlayer player) {
        if (player.isSpectator()) {
            return;
        }
        boolean inside = FESTIVAL_BOUNDS.contains(player.position());
        if (inside) {
            LAST_INSIDE.put(player.getUUID(), player.position());
        } else {
            LAST_OUTSIDE.put(player.getUUID(), player.position());
        }

        if (isParticipant(player)) {
            syncHud(player, true);
            if (!inside) {
                promptExit(player);
                moveToLastInside(level, player);
                return;
            }
            return;
        }

        syncHud(player, false);
        if (!inside) {
            return;
        }

        if (!FestivalService.isActiveFestivalEntryOpen(level, FESTIVAL_ID)) {
            blockUnstartedEntry(level, player);
            return;
        }

        promptEnter(player);
        moveToLastOutside(level, player);
    }

    private static void promptEnter(ServerPlayer player) {
        CONFIRM_STATE.prompt(player, OpenFestivalConfirmPayload.Action.ENTER);
    }

    private static void promptExit(ServerPlayer player) {
        CONFIRM_STATE.prompt(player, OpenFestivalConfirmPayload.Action.EXIT);
    }

    private static void promptStartContest(ServerPlayer player) {
        if (START_VOTES.contains(player.getUUID())) {
            List<ServerPlayer> voters = onlineSnapshotParticipants(
                    player.serverLevel(), START_VOTE_PARTICIPANTS);
            player.displayClientMessage(Component.translatable(
                    "message.stardewcraft.festival.egg.start_vote_waiting",
                    voteCount(voters, START_VOTES), voters.size()), true);
            return;
        }
        CONFIRM_STATE.reprompt(player, OpenFestivalConfirmPayload.Action.START_CONTEST);
    }

    private static void castStartVote(ServerPlayer player) {
        if (player == null || !isParticipant(player) || round.phase != EggHuntRound.Phase.FREE) {
            return;
        }
        List<ServerPlayer> online = onlineParticipants(player.serverLevel());
        ActiveFestivalConfirmState.VoteProgress progress = CONFIRM_STATE.castVote(
                OpenFestivalConfirmPayload.Action.START_CONTEST,
                player.getUUID(),
                online.stream().map(ServerPlayer::getUUID).toList());
        if (progress.complete()) {
            startMainEventCutscene(player.serverLevel());
            return;
        }
        List<ServerPlayer> voters = onlineSnapshotParticipants(
                player.serverLevel(), START_VOTE_PARTICIPANTS);
        for (ServerPlayer participant : voters) {
            if (!START_VOTES.contains(participant.getUUID())) {
                CONFIRM_STATE.prompt(participant,
                        OpenFestivalConfirmPayload.Action.START_CONTEST);
            }
            participant.displayClientMessage(Component.translatable(
                    "message.stardewcraft.festival.egg.start_vote_waiting",
                    progress.votes(), progress.participants()), true);
        }
    }

    private static void checkStartVote(ServerLevel level) {
        List<ServerPlayer> voters = onlineSnapshotParticipants(
                level, START_VOTE_PARTICIPANTS);
        if (voters.isEmpty()) {
            return;
        }
        int voteCount = voteCount(voters, START_VOTES);
        if (voteCount >= voters.size()) {
            startMainEventCutscene(level);
        }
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
            player.displayClientMessage(Component.translatable("message.stardewcraft.festival.egg.unavailable"), true);
            return;
        }

        player.getPersistentData().putBoolean(TAG_PARTICIPATING, true);
        syncHud(player, true);
        ModTeleport.to(player, player.serverLevel(), ENTRY_POS, ENTRY_YAW, 0.0F);
        LAST_INSIDE.put(player.getUUID(), player.position());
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
        List<ServerPlayer> voters = onlineSnapshotParticipants(level, EXIT_VOTE_PARTICIPANTS);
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

    private static void startMainEventCutscene(ServerLevel level) {
        List<ServerPlayer> participants = onlineParticipants(level);
        if (participants.isEmpty()) {
            return;
        }
        if (!canStartCutscene(participants, MAIN_EVENT_CUTSCENE_ID)) {
            CONFIRM_STATE.clearDialog(OpenFestivalConfirmPayload.Action.START_CONTEST);
            CONFIRM_STATE.clearVote(OpenFestivalConfirmPayload.Action.START_CONTEST);
            for (ServerPlayer participant : participants) {
                participant.displayClientMessage(Component.translatable(
                        "message.stardewcraft.festival.egg.unavailable"), true);
            }
            return;
        }
        round.phase = EggHuntRound.Phase.MAIN_EVENT_INTRO;
        round.entrants.clear();
        round.entrants.addAll(participants.stream().map(ServerPlayer::getUUID).toList());
        round.introDone.clear();
        CONFIRM_STATE.clearDialog(OpenFestivalConfirmPayload.Action.START_CONTEST);
        CONFIRM_STATE.clearVote(OpenFestivalConfirmPayload.Action.START_CONTEST);
        round.introStaged = false;
        round.spotOwners.clear();
        setSessionPhase(level, FestivalSessionPhase.MAIN_EVENT);
        if (!FestivalService.isDebugActiveFestival(FESTIVAL_ID)) {
            boundSession = FestivalWorldData.get(level).getSession(FESTIVAL_ID).orElseThrow();
            boundSession.setEggHunt(round);
        }
        broadcastFestivalMusic(level, FestivalMusicStatePayload.NONE);
        sendCutsceneState(participants, participants, 0);
        for (ServerPlayer participant : participants) {
            ActiveFestivalHandlers.startCutsceneOrRecover(
                    participant, MAIN_EVENT_CUTSCENE_ID);
        }
    }

    private static boolean canStartCutscene(List<ServerPlayer> participants,
                                            String eventId) {
        return participants.stream().allMatch(participant ->
                ServerCutsceneTracker.canStartEvent(participant, eventId));
    }

    private static void startAwardCutscene(ServerLevel level) {
        List<ServerPlayer> participants = onlineParticipants(level);
        if (participants.isEmpty()) {
            finishFestival(level);
            return;
        }
        prepareAwardResult(participants);
        round.phase = EggHuntRound.Phase.AWARD_CUTSCENE;
        round.awardCast.clear();
        round.awardCast.addAll(round.entrants);
        FestivalWorldData.get(level).setDirty();
        round.awardDone.clear();
        round.awardStaged = false;
        playWhistle(level);
        sendCutsceneState(participants, participants, awardWinnerMask(participants));
        for (ServerPlayer participant : participants) {
            ActiveFestivalHandlers.startCutsceneOrRecover(
                    participant, AWARD_CUTSCENE_ID);
        }
    }

    public static void onCutsceneBlackout(ServerPlayer player, String stage) {
        if (player == null || stage == null) {
            return;
        }
        ServerLevel level = player.serverLevel();
        if ("main".equals(stage)) {
            List<ServerPlayer> participants = onlineSnapshotParticipants(level, round.entrants);
            if (participants.isEmpty()) {
                return;
            }
            if (round.phase != EggHuntRound.Phase.MAIN_EVENT_INTRO || round.introStaged) {
                return;
            }
            round.introStaged = true;
            FestivalWorldData.get(level).setDirty();
            EggFestivalNpcService.startMainEventStage(level);
            placeParticipantsAtLineup(level, participants);
            return;
        }
        if ("award".equals(stage)) {
            List<ServerPlayer> participants = onlineSnapshotParticipants(level, round.awardCast);
            if (participants.isEmpty()) {
                return;
            }
            if (round.phase != EggHuntRound.Phase.AWARD_CUTSCENE || round.awardStaged) {
                return;
            }
            round.awardStaged = true;
            FestivalWorldData.get(level).setDirty();
            EggFestivalNpcService.startAwardStage(level);
            placeParticipantsAtLineup(level, participants);
        }
    }

    public static void onCutsceneCompleted(ServerPlayer player, String eventId) {
        if (player == null || eventId == null) {
            return;
        }
        if (MAIN_EVENT_CUTSCENE_ID.equals(eventId) && round.phase == EggHuntRound.Phase.MAIN_EVENT_INTRO
            && round.entrants.contains(player.getUUID())) {
            round.introDone.add(player.getUUID());
            FestivalWorldData.get(player.serverLevel()).setDirty();
        }
        if (AWARD_CUTSCENE_ID.equals(eventId) && round.phase == EggHuntRound.Phase.AWARD_CUTSCENE
            && round.awardCast.contains(player.getUUID())) {
            claimCutscenePrize(player);
            round.awardDone.add(player.getUUID());
            FestivalWorldData.get(player.serverLevel()).setDirty();
        }
    }

    private static void advanceCompletedCutscene(ServerLevel level) {
        if (round.phase == EggHuntRound.Phase.MAIN_EVENT_INTRO
            && FestivalCutsceneBarrier.ready(level, round.entrants, round.introDone, EggFestivalService::isParticipant)) {
            beginEggHuntOrBlock(level);
        } else if (round.phase == EggHuntRound.Phase.AWARD_CUTSCENE
            && FestivalCutsceneBarrier.ready(level, round.awardCast, round.awardDone, EggFestivalService::isParticipant)) {
            round.phase = EggHuntRound.Phase.FESTIVAL_ENDING;
            finishFestival(level);
        }
    }

    private static void prepareAwardResult(List<ServerPlayer> participants) {
        round.winners.clear();
        int target = eggsNeededToWin(participants.size());
        int mostEggs = participants.stream()
            .mapToInt(participant -> round.score(participant.getUUID()))
            .max()
            .orElse(0);
        List<ServerPlayer> winners = participants.stream()
            .filter(participant -> round.score(participant.getUUID()) == mostEggs)
            .toList();
        if (mostEggs >= target) {
            for (ServerPlayer winner : winners) {
                round.winners.put(winner.getUUID(), PlayerDisplayName.get(winner));
                com.stardew.craft.npc.runtime.NpcDialogueEventData.get(winner.server).activate(winner.getUUID(), "wonEggHunt");
                if (boundSession != null) winner.getPersistentData().putInt(PENDING_PRIZE, boundSession.year());
            }
        }
    }

    private static Component winnerText() {
        if (round.phase != EggHuntRound.Phase.AWARD_CUTSCENE) return Component.empty();
        if (round.winners.isEmpty()) return Component.translatable("event.egg_festival.award.winner.abigail");
        return Component.translatable(round.winners.size() == 1 ? "event.egg_festival.award.winner.player" :
            "event.egg_festival.award.winner.players", Component.literal(String.join(", ", round.winners.values())));
    }

    public static void claimCutscenePrize(ServerPlayer winner) {
        if (!isParticipant(winner) || round.phase != EggHuntRound.Phase.AWARD_CUTSCENE
                || !round.winners.containsKey(winner.getUUID())) return;
        if (FestivalService.isDebugActiveFestival(FESTIVAL_ID)) {
            if (DEBUG_PRIZE_CLAIMS.add(winner.getUUID())) givePrize(winner);
        } else {
            deliverPendingPrize(winner);
        }
    }

    private static void deliverPendingPrize(ServerPlayer winner) {
        var stored = winner.getPersistentData();
        if (!stored.contains(PENDING_PRIZE, net.minecraft.nbt.Tag.TAG_INT)) return;
        var level = winner.server.getLevel(ModDimensions.STARDEW_VALLEY);
        if (level == null) return;
        int year = stored.getInt(PENDING_PRIZE);
        stored.remove(PENDING_PRIZE);
        var world = FestivalWorldData.get(level);
        var session = world.getSession(FESTIVAL_ID).filter(s -> s.year() == year).orElse(null);
        if (session != null) {
            if (!session.addRewardClaim(EGG_HUNT_ACTIVITY_ID, winner.getUUID())) return;
            world.setDirty();
        }
        givePrize(winner);
    }

    private static void givePrize(ServerPlayer winner) {
        var data = PlayerStardewDataAPI.getData(winner);
        // SDV AwardFestivalPrize tracks each player's first victory, independently of the year.
        ItemStack prize = new ItemStack(data.hasMailFlag("Egg Festival")
                ? ModItems.PRIZE_TICKET.get() : ModItems.STRAW_HAT.get());
        ItemStack hudStack = prize.copy();
        if (!winner.getInventory().add(prize)) {
            winner.drop(prize, false);
        }
        data.addMailFlag("Egg Festival");
        ItemPickupHudPacket.sendTo(winner, hudStack, hudStack.getCount(), false);
        winner.inventoryMenu.broadcastChanges();
    }

    private static int awardWinnerMask(List<ServerPlayer> participants) {
        int mask = 0;
        if (round.winners.isEmpty()) {
            return mask;
        }
        for (int index = 0; index < participants.size() && index < Integer.SIZE - 1; index++) {
            if (round.winners.containsKey(participants.get(index).getUUID())) {
                mask |= 1 << index;
            }
        }
        return mask;
    }

    private static void sendCutsceneState(List<ServerPlayer> recipients, List<ServerPlayer> participants, int winnerMask) {
        for (ServerPlayer participant : recipients) {
            String winnerJson = Component.Serializer.toJson(winnerText());
            PacketDistributor.sendToPlayer(participant, new EggFestivalCutsceneStatePayload(
                participants.size(),
                !round.winners.isEmpty(),
                winnerMask,
                winnerJson,
                participants.stream().map(ServerPlayer::getUUID).toList(),
                com.stardew.craft.gingerisland.LeoMainlandArrival.hasMovedIn(participant.serverLevel()),
                StardewTimeManager.get().getCurrentYear() % 2 == 0
            ));
        }
    }

    private static void placeParticipantsAtLineup(ServerLevel level, List<ServerPlayer> participants) {
        boolean even = StardewTimeManager.get().getCurrentYear() % 2 == 0;
        boolean award = round.phase == EggHuntRound.Phase.AWARD_CUTSCENE;
        for (int index = 0; index < participants.size(); index++) {
            ServerPlayer participant = participants.get(index);
            var slot = EggFestivalLayout.player(even, award, index);
            Vec3 target = slot.position();
            participant.stopRiding();
            ModTeleport.to(participant, level, target.x, target.y, target.z, slot.yaw(), 0.0F);
            participant.setDeltaMovement(Vec3.ZERO);
        }
    }

    private static void beginEggHuntOrBlock(ServerLevel level) {
        if (!hasEggHuntSpatialData()) {
            round.phase = EggHuntRound.Phase.EGG_HUNT_PENDING_POINTS;
            for (ServerPlayer participant : onlineParticipants(level)) {
                participant.displayClientMessage(Component.translatable("message.stardewcraft.festival.egg.hunt_missing_points"), false);
            }
            return;
        }
        clearEggHuntEntities(level);
        queueEggSpots();
        reconcileEggSpots(level);
        round.remainingTicks = EGG_HUNT_DURATION_TICKS;
        FestivalWorldData.get(level).setDirty();
        lastEggHuntHudTick = -1L;
        round.phase = EggHuntRound.Phase.EGG_HUNT_ACTIVE;
        EggFestivalNpcService.startHuntStage(level);
        broadcastFestivalMusic(level, FestivalMusicStatePayload.TICK_TOCK);
        updateEggHuntDisplays(level);
    }

    private static void endEggHunt(ServerLevel level) {
        List<ServerPlayer> participants = onlineParticipants(level);
        if (participants.isEmpty()) {
            finishFestival(level);
            return;
        }
        clearEggHuntEntities(level);
        for (var guest : participants) PacketDistributor.sendToPlayer(guest, EggHuntHudPayload.HIDDEN);
        startAwardCutscene(level);
    }

    private static void finishFestival(ServerLevel level) {
        List<ServerPlayer> participants = onlineParticipants(level);
        setSessionPhase(level, FestivalSessionPhase.ENDING);

        if (!participants.isEmpty()) {
            FestivalService.applyExitTime(level, FESTIVAL_ID);
        }
        for (ServerPlayer participant : participants) {
            participant.getPersistentData().putBoolean(TAG_PARTICIPATING, false);
            participant.getPersistentData().putBoolean(TAG_SHOP_OPENED, false);
            syncHud(participant, false);
            FestivalHomecoming.sendHome(participant, FESTIVAL_ID);
        }
        CONFIRM_STATE.clearAll();
        clearEggHuntEntities(level);
        resetMainEventState();
        EggFestivalNpcService.restore(level);
        FestivalService.endFestival(level, FESTIVAL_ID);
        if (!participants.isEmpty()) {
            FestivalService.syncExitClock();
        }
    }

    public static boolean tryOpenPierreFestivalShop(ServerPlayer player) {
        if (!ActiveFestivalShop.EGG.open(player)) return false;
        player.getPersistentData().putBoolean(TAG_SHOP_OPENED, true);
        return true;
    }


    static boolean tryCollectEggAt(ServerPlayer player, BlockPos cell) {
        if (round.phase != EggHuntRound.Phase.EGG_HUNT_ACTIVE || !round.entrants.contains(player.getUUID())) return false;
        for (var egg : player.serverLevel().getEntitiesOfClass(Interaction.class, new AABB(cell))) {
            if (cell.equals(egg.blockPosition()) && PortEntities.canInteractWithBlock(player, cell, 0)
                    && isAvailableEgg(player, egg) && collectEgg(player, egg)) return true;
        }
        return false;
    }

    public static boolean tryCollectEgg(ServerPlayer player, Entity target) {
        return canCollectEgg(player, target) && collectEgg(player, target);
    }

    private static boolean collectEgg(ServerPlayer player, Entity target) {
        String idTag = eggIdTag(target);
        if (idTag == null) {
            return false;
        }
        var before = com.stardew.craft.api.v1.internal.progress
                .StardewProgressRegistry.inspect(
                        player,
                        com.stardew.craft.api.v1.festival
                                .StardewFestivalActivities.progressKey(
                                        PROGRESS_FESTIVAL_ID,
                                        EGG_HUNT_ACTIVITY_ID));
        if (!round.collect(spotIndex(idTag), currentYearEggSpots().size(), player.getUUID())) return false;
        FestivalWorldData.get(player.serverLevel()).setDirty();
        clearEggById(player.serverLevel(), idTag);
        var after = com.stardew.craft.api.v1.internal.progress
                .StardewProgressRegistry.inspect(
                        player,
                        com.stardew.craft.api.v1.festival
                                .StardewFestivalActivities.progressKey(
                                        PROGRESS_FESTIVAL_ID,
                                        EGG_HUNT_ACTIVITY_ID));
        if (before != null && after != null) {
            com.stardew.craft.api.v1.internal.progress
                    .StardewProgressRegistry.dispatchChanges(
                            player,
                            before,
                            after,
                            com.stardew.craft.api.v1.progress
                                    .StardewProgressCauses
                                    .FESTIVAL_ACTIVITY);
        }
        playCoin(player);
        var spots = currentYearEggSpots();
        boolean allCollected = spots.stream().distinct().allMatch(spot -> round.spotOwners.containsKey(spots.indexOf(spot)));
        updateEggHuntDisplays(player.serverLevel());
        if (allCollected) {
            for (ServerPlayer participant : onlineParticipants(player.serverLevel())) {
                participant.displayClientMessage(Component.translatable("stardewcraft.festival.egg_hunt.all_collected"), false);
            }
        }
        return true;
    }

    public static boolean isEggInteraction(Entity target) {
        return target instanceof Interaction
            && target.getTags().contains(TAG_EGG_INTERACTION);
    }

    public static boolean canCollectEgg(ServerPlayer player, Entity target) {
        return isAvailableEgg(player, target) && PortEntities.canInteractWithEntity(player, target, 0);
    }

    private static boolean isAvailableEgg(ServerPlayer player, Entity target) {
        return player != null
            && isEggInteraction(target)
            && isParticipant(player)
            && round.phase == EggHuntRound.Phase.EGG_HUNT_ACTIVE
            && !target.isRemoved()
            && target.getTags().contains(roundTag())
            && round.entrants.contains(player.getUUID())
            && player.serverLevel() == target.level()
            && !player.isSpectator()
            && validUncollectedSpot(target);
    }

    private static void blockUnstartedEntry(ServerLevel level, ServerPlayer player) {
        player.displayClientMessage(blockedEntryMessage(level), true);
        moveToLastOutside(level, player);
    }

    private static Component blockedEntryMessage(ServerLevel level) {
        String key = FestivalService.isActiveFestivalEntryClosedForToday(level, FESTIVAL_ID)
            ? "message.stardewcraft.festival.ended"
            : "message.stardewcraft.festival.egg.setup";
        return Component.translatable(key);
    }

    static void returnOutsideWithoutFarm(ServerLevel level, ServerPlayer player) {
        if (isInsideFestivalBounds(player.position())) moveToLastOutside(level, player);
    }

    private static void moveToLastOutside(ServerLevel level, ServerPlayer player) {
        Vec3 target = LAST_OUTSIDE.get(player.getUUID());
        if (!isSafeOutsideReturnTarget(player, target)) {
            target = findSafeOutsideReturnTarget(player, pushOutside(player.position()));
        }
        if (target == null) {
            target = pushOutside(player.position());
        }
        ModTeleport.to(player, level, target.x, target.y, target.z, player.getYRot(), player.getXRot());
        player.setDeltaMovement(Vec3.ZERO);
        LAST_OUTSIDE.put(player.getUUID(), target);
    }

    private static void moveToLastInside(ServerLevel level, ServerPlayer player) {
        Vec3 target = LAST_INSIDE.get(player.getUUID());
        if (!isSafeInsideReturnTarget(player, target)) {
            target = findSafeInsideReturnTarget(player, pushInside(player.position()));
        }
        if (!isSafeInsideReturnTarget(player, target)) {
            target = findSafeInsideReturnTarget(player, Vec3.atBottomCenterOf(ENTRY_POS));
        }
        if (target == null) {
            target = Vec3.atBottomCenterOf(ENTRY_POS);
        }
        ModTeleport.to(player, level, target.x, target.y, target.z, player.getYRot(), player.getXRot());
        player.setDeltaMovement(Vec3.ZERO);
        LAST_INSIDE.put(player.getUUID(), target);
    }

    private static Vec3 findSafeInsideReturnTarget(ServerPlayer player, Vec3 preferred) {
        if (isSafeInsideReturnTarget(player, preferred)) {
            return preferred;
        }
        Vec3 base = pushInside(preferred == null ? player.position() : preferred);
        BlockPos center = BlockPos.containing(base.x, base.y, base.z);
        for (int radius = 0; radius <= 6; radius++) {
            for (int dy = -2; dy <= 3; dy++) {
                for (int dx = -radius; dx <= radius; dx++) {
                    for (int dz = -radius; dz <= radius; dz++) {
                        if (Math.max(Math.abs(dx), Math.abs(dz)) != radius) {
                            continue;
                        }
                        Vec3 candidate = pushInside(new Vec3(center.getX() + dx + 0.5D, center.getY() + dy, center.getZ() + dz + 0.5D));
                        if (isSafeInsideReturnTarget(player, candidate)) {
                            return candidate;
                        }
                    }
                }
            }
        }
        return null;
    }

    private static boolean isSafeInsideReturnTarget(ServerPlayer player, Vec3 target) {
        if (player == null || target == null || !FESTIVAL_BOUNDS.contains(target) || !isInsideSafeMargin(target)) {
            return false;
        }
        return canStandAt(player, target);
    }

    private static boolean canStandAt(ServerPlayer player, Vec3 target) {
        BlockPos feet = BlockPos.containing(target.x, target.y, target.z);
        BlockPos head = feet.above();
        return player.serverLevel().getFluidState(feet).isEmpty()
            && player.serverLevel().getFluidState(head).isEmpty()
            && player.serverLevel().getFluidState(feet.below()).isEmpty()
            && !player.serverLevel().getBlockState(feet.below()).isAir()
            && player.serverLevel().noCollision(player, player.getBoundingBox().move(target.subtract(player.position())));
    }

    private static boolean isInsideSafeMargin(Vec3 position) {
        return position.x >= FESTIVAL_BOUNDS.minX + SAFE_BOUNDARY_MARGIN
            && position.x <= FESTIVAL_BOUNDS.maxX - SAFE_BOUNDARY_MARGIN
            && position.z >= FESTIVAL_BOUNDS.minZ + SAFE_BOUNDARY_MARGIN
            && position.z <= FESTIVAL_BOUNDS.maxZ - SAFE_BOUNDARY_MARGIN;
    }

    private static Vec3 pushInside(Vec3 current) {
        double x = Math.max(FESTIVAL_BOUNDS.minX + SAFE_BOUNDARY_MARGIN, Math.min(FESTIVAL_BOUNDS.maxX - SAFE_BOUNDARY_MARGIN, current.x));
        double z = Math.max(FESTIVAL_BOUNDS.minZ + SAFE_BOUNDARY_MARGIN, Math.min(FESTIVAL_BOUNDS.maxZ - SAFE_BOUNDARY_MARGIN, current.z));
        return new Vec3(x, current.y, z);
    }

    private static Vec3 findSafeOutsideReturnTarget(ServerPlayer player, Vec3 preferred) {
        if (isSafeOutsideReturnTarget(player, preferred)) {
            return preferred;
        }
        Vec3 base = pushOutside(preferred == null ? player.position() : preferred);
        BlockPos center = BlockPos.containing(base.x, base.y, base.z);
        for (int radius = 0; radius <= 6; radius++) {
            for (int dy = -2; dy <= 3; dy++) {
                for (int dx = -radius; dx <= radius; dx++) {
                    for (int dz = -radius; dz <= radius; dz++) {
                        if (Math.max(Math.abs(dx), Math.abs(dz)) != radius) {
                            continue;
                        }
                        Vec3 candidate = new Vec3(center.getX() + dx + 0.5D, center.getY() + dy, center.getZ() + dz + 0.5D);
                        if (isSafeOutsideReturnTarget(player, candidate)) {
                            return candidate;
                        }
                    }
                }
            }
        }
        return null;
    }

    private static boolean isSafeOutsideReturnTarget(ServerPlayer player, Vec3 target) {
        return player != null
            && target != null
            && isOutsideSafeMargin(target)
            && canStandAt(player, target);
    }

    private static boolean isOutsideSafeMargin(Vec3 position) {
        return position.x <= FESTIVAL_BOUNDS.minX - SAFE_BOUNDARY_MARGIN
            || position.x >= FESTIVAL_BOUNDS.maxX + SAFE_BOUNDARY_MARGIN
            || position.z <= FESTIVAL_BOUNDS.minZ - SAFE_BOUNDARY_MARGIN
            || position.z >= FESTIVAL_BOUNDS.maxZ + SAFE_BOUNDARY_MARGIN;
    }

    private static Vec3 pushOutside(Vec3 current) {
        double x = current.x;
        double y = current.y;
        double z = current.z;
        double left = Math.abs(x - FESTIVAL_BOUNDS.minX);
        double right = Math.abs(FESTIVAL_BOUNDS.maxX - x);
        double north = Math.abs(z - FESTIVAL_BOUNDS.minZ);
        double south = Math.abs(FESTIVAL_BOUNDS.maxZ - z);
        double min = Math.min(Math.min(left, right), Math.min(north, south));
        if (min == left) {
            x = FESTIVAL_BOUNDS.minX - SAFE_BOUNDARY_MARGIN;
        } else if (min == right) {
            x = FESTIVAL_BOUNDS.maxX + SAFE_BOUNDARY_MARGIN;
        } else if (min == north) {
            z = FESTIVAL_BOUNDS.minZ - SAFE_BOUNDARY_MARGIN;
        } else {
            z = FESTIVAL_BOUNDS.maxZ + SAFE_BOUNDARY_MARGIN;
        }
        return new Vec3(x, y, z);
    }

    private static boolean hasOnlineParticipant(ServerLevel level) {
        return level.players().stream().anyMatch(EggFestivalService::isParticipant);
    }

    private static List<ServerPlayer> onlineParticipants(ServerLevel level) {
        return level.players().stream()
            .filter(EggFestivalService::isParticipant)
            .sorted(Comparator.comparing(ServerPlayer::getScoreboardName, String.CASE_INSENSITIVE_ORDER))
            .toList();
    }

    private static List<ServerPlayer> onlineSnapshotParticipants(ServerLevel level, Set<UUID> participantIds) {
        if (level == null || participantIds.isEmpty()) {
            return List.of();
        }
        return level.players().stream()
            .filter(player -> participantIds.contains(player.getUUID()))
            .filter(EggFestivalService::isParticipant)
            .sorted(Comparator.comparing(ServerPlayer::getScoreboardName, String.CASE_INSENSITIVE_ORDER))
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

    private static void syncHud(ServerPlayer player, boolean hidden) {
        boolean current = player.getPersistentData().getBoolean(TAG_HUD_HIDDEN);
        if (current == hidden) {
            return;
        }
        player.getPersistentData().putBoolean(TAG_HUD_HIDDEN, hidden);
        PacketDistributor.sendToPlayer(player, new FestivalHudStatePayload(hidden));
        syncFestivalMusic(player, hidden ? currentFestivalMusicTrack() : FestivalMusicStatePayload.RELEASE);
    }

    private static void clearRuntimeState(ServerLevel level) {
        for (ServerPlayer player : level.players()) {
            if (isParticipant(player)) {
                player.getPersistentData().putBoolean(TAG_PARTICIPATING, false);
            }
            player.getPersistentData().putBoolean(TAG_SHOP_OPENED, false);
            syncHud(player, false);
        }
        LAST_OUTSIDE.clear();
        LAST_INSIDE.clear();
        CONFIRM_STATE.clearAll();
        clearEggHuntEntities(level);
        resetMainEventState();

        EggFestivalNpcService.restore(level);
    }

    private static void updateEggHuntDisplays(ServerLevel level) {
        var participants = onlineSnapshotParticipants(level, round.entrants);
        var scores = participants.stream()
            .map(player -> new EggHuntHudPayload.Entry(player.getUUID(), round.score(player.getUUID())))
            .sorted(Comparator.comparingInt(EggHuntHudPayload.Entry::eggs).reversed()).toList();
        var state = new EggHuntHudPayload(eggHuntSecondsRemaining(level), scores);
        for (var participant : participants) PacketDistributor.sendToPlayer(participant, state);
    }

    private static void playWhistle(ServerLevel level) {
        for (ServerPlayer participant : onlineParticipants(level)) {
            participant.playNotifySound(ModSounds.WHISTLE.get(), SoundSource.PLAYERS, 1.0F, 1.0F);
        }
    }

    private static void playCoin(ServerPlayer player) {
        player.playNotifySound(ModSounds.COIN.get(), SoundSource.PLAYERS, 1.0F, 1.0F);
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
        return switch (round.phase) {
            case FREE -> FestivalMusicStatePayload.FALL_FEST;
            case EGG_HUNT_PENDING_POINTS, MAIN_EVENT_INTRO, AWARD_CUTSCENE, FESTIVAL_ENDING -> FestivalMusicStatePayload.EVENT1;
            case EGG_HUNT_ACTIVE -> FestivalMusicStatePayload.TICK_TOCK;
        };
    }

    private static int eggHuntSecondsRemaining(ServerLevel level) {
        if (level == null || round.phase != EggHuntRound.Phase.EGG_HUNT_ACTIVE) {
            return 0;
        }
        long remainingTicks = Math.max(0, round.remainingTicks);
        return (int) (remainingTicks / 20L);
    }

    private static int eggsNeededToWin(int playerCount) {
        return switch (Math.max(1, playerCount)) {
            case 1 -> 9;
            case 2 -> 6;
            case 3 -> 5;
            default -> 4;
        };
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

    private static boolean hasEggHuntSpatialData() {
        return !currentYearEggSpots().isEmpty();
    }

    private static List<EggSpot> currentYearEggSpots() {
        if (round.legacySpots) return LEGACY_EGG_SPOTS;
        return StardewTimeManager.get().getCurrentYear() % 2 == 0 ? EVEN_YEAR_EGG_SPOTS : ODD_YEAR_EGG_SPOTS;
    }

    static boolean isInsideFestivalBounds(Vec3 position) {
        return position != null && FESTIVAL_BOUNDS.contains(position);
    }

    private static void queueEggSpots() {
        pendingEggSpots.clear();
        for (int i = 0; i < currentYearEggSpots().size(); i++) pendingEggSpots.add(i);
    }

    private static void reconcileEggSpots(ServerLevel level) {
        var spots = currentYearEggSpots();
        var it = pendingEggSpots.iterator();
        while (it.hasNext()) {
            int index = it.next();
            EggSpot spot = spots.get(index);
            BlockPos pos = BlockPos.containing(spot.x(), spot.y(), spot.z());
            BlockPos hitPos = BlockPos.containing(spot.x() + EGG_INTERACTION_OFFSET_X, spot.y(), spot.z() + EGG_INTERACTION_OFFSET_Z);
            if (!level.areEntitiesLoaded(net.minecraft.world.level.ChunkPos.asLong(pos))
                || !level.areEntitiesLoaded(net.minecraft.world.level.ChunkPos.asLong(hitPos))) continue;
            String idTag = eggIdTag(index);
            // Keep legacy indices stable when two entries describe the same physical egg.
            boolean available = spots.indexOf(spot) == index && !round.spotOwners.containsKey(index);
            boolean display = false;
            boolean interaction = false;
            for (Entity egg : level.getEntitiesOfClass(Entity.class, new AABB(pos).inflate(1),
                entity -> entity.getTags().contains(idTag))) {
                if (available && egg.getTags().contains(roundTag())) {
                    if (!display && egg.getTags().contains(TAG_EGG_DISPLAY)) { display = true; continue; }
                    if (!interaction && isEggInteraction(egg)
                            && Math.abs(egg.getBoundingBox().getXsize() - EGG_INTERACTION_WIDTH) < 0.001) {
                        interaction = true;
                        continue;
                    }
                }
                egg.discard();
            }
            if (available) {
                if (!display) display = spawnEggDisplay(level, index, spot, idTag);
                if (!interaction) interaction = spawnEggInteraction(level, spot, idTag);
                if (!display || !interaction) continue;
            }
            it.remove();
        }
    }

    private static boolean validUncollectedSpot(Entity egg) {
        int index = spotIndex(eggIdTag(egg));
        var spots = currentYearEggSpots();
        return index >= 0 && index < spots.size() && spots.indexOf(spots.get(index)) == index
            && !round.spotOwners.containsKey(index);
    }

    private static int spotIndex(String tag) {
        if (tag == null) return -1;
        try {
            return Integer.parseInt(tag.substring(TAG_EGG_ID_PREFIX.length()));
        } catch (NumberFormatException ex) {
            return -1;
        }
    }

    private static String roundTag() { return "stardewcraft_egg_round_" + round.id; }

    private static boolean spawnEggDisplay(ServerLevel level, int index, EggSpot spot, String idTag) {
        CompoundTag tag = new CompoundTag();
        tag.putString("id", "minecraft:block_display");
        putPos(tag, spot.x(), spot.y(), spot.z());
        putEggTags(tag, TAG_EGG_DISPLAY, idTag);

        CompoundTag blockState = new CompoundTag();
        blockState.putString("Name", "stardewcraft:egg_festival_egg");
        CompoundTag properties = new CompoundTag();
        properties.putString("variant", Integer.toString(spot.variant() == 0 ? index % 4 + 1 : spot.variant()));
        blockState.put("Properties", properties);
        tag.put("block_state", blockState);

        Entity entity = EntityType.loadEntityRecursive(tag, level, e -> e);
        return entity != null && level.addFreshEntity(entity);
    }

    private static boolean spawnEggInteraction(ServerLevel level, EggSpot spot, String idTag) {
        CompoundTag tag = new CompoundTag();
        tag.putString("id", "minecraft:interaction");
        tag.putFloat("width", EGG_INTERACTION_WIDTH);
        tag.putFloat("height", EGG_INTERACTION_HEIGHT);
        tag.putBoolean("response", true);
        putPos(
            tag,
            spot.x() + EGG_INTERACTION_OFFSET_X,
            spot.y() + EGG_INTERACTION_OFFSET_Y,
            spot.z() + EGG_INTERACTION_OFFSET_Z
        );
        putEggTags(tag, TAG_EGG_INTERACTION, idTag);

        Entity entity = EntityType.loadEntityRecursive(tag, level, e -> e);
        return entity != null && level.addFreshEntity(entity);
    }

    private static int clearEggHuntEntities(ServerLevel level) {
        if (level == null) {
            return 0;
        }
        int removed = 0;
        for (Entity entity : level.getEntitiesOfClass(Entity.class, EGG_ENTITY_BOUNDS.inflate(8.0D), EggFestivalService::isEggHuntEntity)) {
            entity.discard();
            removed++;
        }
        return removed;
    }

    private static int clearEggById(ServerLevel level, String idTag) {
        int removed = 0;
        for (Entity entity : level.getEntitiesOfClass(Entity.class, EGG_ENTITY_BOUNDS.inflate(8.0D), entity -> entity.getTags().contains(idTag))) {
            entity.discard();
            removed++;
        }
        return removed;
    }

    static boolean isRetiredEgg(ServerLevel level, Entity entity) {
        if (!isEggHuntEntity(entity)) return false;
        // A distant chunk can first load after the hunt has ended or after another year has begun.
        var saved = FestivalService.isDebugActiveFestival(FESTIVAL_ID) ? round
            : FestivalWorldData.get(level).getSession(FESTIVAL_ID)
                .filter(session -> session.phase() == FestivalSessionPhase.MAIN_EVENT)
                .map(FestivalSessionState::eggHunt).orElse(null);
        int spot = spotIndex(eggIdTag(entity));
        return saved == null || saved.phase != EggHuntRound.Phase.EGG_HUNT_ACTIVE || spot < 0
            || !entity.getTags().contains("stardewcraft_egg_round_" + saved.id) || saved.spotOwners.containsKey(spot);
    }

    private static boolean isEggHuntEntity(Entity entity) {
        return entity.getTags().contains(TAG_EGG_ROOT)
            || entity.getTags().contains(TAG_EGG_DISPLAY)
            || entity.getTags().contains(TAG_EGG_INTERACTION);
    }

    private static String eggIdTag(Entity entity) {
        for (String tag : entity.getTags()) {
            if (tag.startsWith(TAG_EGG_ID_PREFIX)) {
                return tag;
            }
        }
        return null;
    }

    private static String eggIdTag(int index) {
        return TAG_EGG_ID_PREFIX + index;
    }

    private static void putPos(CompoundTag tag, double x, double y, double z) {
        ListTag pos = new ListTag();
        pos.add(DoubleTag.valueOf(x));
        pos.add(DoubleTag.valueOf(y));
        pos.add(DoubleTag.valueOf(z));
        tag.put("Pos", pos);
    }

    private static void putEggTags(CompoundTag tag, String roleTag, String idTag) {
        ListTag tags = new ListTag();
        tags.add(StringTag.valueOf(TAG_EGG_ROOT));
        tags.add(StringTag.valueOf(roleTag));
        tags.add(StringTag.valueOf(idTag));
        tags.add(StringTag.valueOf(roundTag()));
        tag.put("Tags", tags);
    }

    static void onServerStopped() {
        cleanedInactiveLevel = null;
        DEBUG_RETURN_POSES.clear();
        LAST_INSIDE.clear();
        LAST_OUTSIDE.clear();
        resetMainEventState();
    }

    private static void resetMainEventState() {
        DEBUG_PRIZE_CLAIMS.clear();
        round = new EggHuntRound();
        boundSession = null;
        restoreStaging = false;
        pendingEggSpots.clear();
        EggFestivalNpcService.setHuntStageActive(false);
        lastEggHuntHudTick = -1L;
    }

    private record EggSpot(double x, double y, double z, int variant) {
        EggSpot(double x, double y, double z) { this(x, y, z, 0); }
    }

    private record PlayerPose(Vec3 position, float yaw, float pitch) {
    }

    private static AABB inclusiveBox(BlockPos a, BlockPos b) {
        int minX = Math.min(a.getX(), b.getX());
        int minY = Math.min(a.getY(), b.getY());
        int minZ = Math.min(a.getZ(), b.getZ());
        int maxX = Math.max(a.getX(), b.getX()) + 1;
        int maxY = Math.max(a.getY(), b.getY()) + 1;
        int maxZ = Math.max(a.getZ(), b.getZ()) + 1;
        return new AABB(minX, minY, minZ, maxX, maxY, maxZ);
    }
}
