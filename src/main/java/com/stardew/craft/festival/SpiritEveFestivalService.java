package com.stardew.craft.festival;

import com.stardew.craft.core.ModDimensions;
import com.stardew.craft.entity.minecart.MinecartStationEntity;
import com.stardew.craft.entity.npc.StardewNpcEntity;
import com.stardew.craft.gingerisland.LeoMainlandArrival;
import com.stardew.craft.network.payload.FestivalMusicStatePayload;
import com.stardew.craft.network.payload.DesertBusFadePayload;
import com.stardew.craft.network.payload.OpenDesertFestivalQuestionPayload;
import com.stardew.craft.network.payload.OpenFestivalConfirmPayload;
import com.stardew.craft.sound.ModSounds;
import com.stardew.craft.time.StardewTimeManager;
import com.stardew.craft.warp.ModTeleport;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import com.stardew.craft.port.net.neoforged.neoforge.network.PacketDistributor;

import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static com.stardew.craft.festival.FestivalNpcActorRuntime.canonical;
import static com.stardew.craft.festival.FestivalNpcActorRuntime.yaw;

public final class SpiritEveFestivalService {
    public static final String FESTIVAL_ID = "fall27";
    private static final String OVERLAY_ID = "Town-Halloween";
    private static final String MOVEMENT_OWNER = "spirit_eve";
    private static final String ACTOR_TAG = "stardewcraft_spirit_eve_actor";
    private static final String MONSTER_TAG = "stardewcraft_spirit_eve_monster";
    private static final String MONSTER_PERSISTENT_FLAG = "stardewcraft_spirit_eve_monster";
    private static final String TAG_PARTICIPATING = "stardewcraft_spirit_eve_participating";
    private static final String TAG_MUSIC_SYNCED = "stardewcraft_spirit_eve_music_synced";
    private static final String QUESTION_CONTEXT_SHORTCUT = "spirit_eve_shortcut";
    private static final String SHORTCUT_MINECART_ID = "spirit_eve_shortcut";
    private static final String RETURN_MINECART_ID = "spirit_eve_return_display";
    private static final int SPAWN_RETRY_TICKS = 40;
    private static final int STATIC_VERIFY_TICKS = 20;
    private static final AABB VENUE_BOUNDS = inclusiveBox(new BlockPos(-36, 63, -77), new BlockPos(74, 85, 22));
    // Clear arrival space inside the shipped festival venue, independent of the approach direction.
    private static final Vec3 SAFE_ENTRY_RETURN = new Vec3(-15.5D, 64.0D, -6.5D);
    private static final AABB ENTRY_EXIT_BOUNDS = inclusiveBox(new BlockPos(-39, 84, -70), new BlockPos(78, 64, 29)).expandTowards(0.0D, -1.0D, 0.0D);
    static boolean atPierreCounter(ServerPlayer player) {
        int west = currentYear() % 2 == 0 ? -5 : -4;
        int front = currentYear() % 2 == 0 ? -10 : -11;
        return player.getX() >= west && player.getX() < west + 4
                && player.getZ() >= front && player.getZ() < front + 2.5
                && Math.abs(player.getY() - 64) < 1.5;
    }

    private static BlockPos shortcutPosition() {
        return currentYear() % 2 == 0 ? new BlockPos(33, 66, -59) : new BlockPos(68, 66, -60);
    }
    private static final Vec3 SHORTCUT_RETURN_TARGET = new Vec3(3.5D, 64.0D, -11.5D);
    private static int leoLayout;
    private static boolean evenYear;
    private static FestivalNpcActorRuntime actors = createRuntime(0);

    private static FestivalNpcActorRuntime createRuntime(int layout) {
        return new FestivalNpcActorRuntime(new FestivalNpcActorRuntime.Config(
            "Spirit's Eve", MOVEMENT_OWNER, ACTOR_TAG, "spirit_eve_", VENUE_BOUNDS,
            STATIC_VERIFY_TICKS, SPAWN_RETRY_TICKS, FestivalNpcActorRuntime.DEFAULT_ROTATE_TICKS,
            false, SpiritEveActors.residents(evenYear, layout != 0)
        ));
    }

    private record CartRide(long start, Vec3 origin) {}
    private static final Map<UUID, CartRide> CART_RIDES = new LinkedHashMap<>();
    private static final Map<UUID, Vec3> LAST_OUTSIDE_ENTRY = new LinkedHashMap<>();
    private static final Map<UUID, Vec3> LAST_INSIDE_ENTRY = new LinkedHashMap<>();
    private static final ActiveFestivalConfirmState CONFIRM_STATE = new ActiveFestivalConfirmState(SpiritEveFestivalService::onPlayerConfirmed);
    private static final Set<UUID> EXIT_VOTES = CONFIRM_STATE.votes(OpenFestivalConfirmPayload.Action.EXIT);
    private static final Set<UUID> EXIT_VOTE_PARTICIPANTS = CONFIRM_STATE.voteParticipants(OpenFestivalConfirmPayload.Action.EXIT);


    private SpiritEveFestivalService() {
    }

    public static void tick(ServerLevel level) {
        if (level == null) {
            return;
        }
        if (!isActiveSpiritEveDay() && !FestivalService.isDebugActiveFestival(FESTIVAL_ID)) {
            clearRuntimeState(level);
            return;
        }
        syncParticipantMusic(level);
        ensureFestivalMonsters(level);
        ensureRewardProps(level);
        for (ServerPlayer player : level.players()) {
            tickPlayer(level, player);
        }
    }

    public static void startDebugFestival(ServerLevel level) {
        if (level == null) {
            return;
        }
        FestivalService.setDebugActiveFestival(FESTIVAL_ID);

        CONFIRM_STATE.clearAll();
        LAST_OUTSIDE_ENTRY.clear();
        LAST_INSIDE_ENTRY.clear();
        for (ServerPlayer player : level.players()) {
            player.getPersistentData().putBoolean(TAG_PARTICIPATING, true);
            syncFestivalMusic(player, FestivalMusicStatePayload.SPIRITS_EVE);
            player.getPersistentData().putBoolean(TAG_MUSIC_SYNCED, true);
        }
        ensureFestivalMonsters(level);
        ensureRewardProps(level);
    }

    public static void restoreDebugFestival(ServerLevel level) {
        FestivalService.clearDebugActiveFestival(FESTIVAL_ID);
        if (level != null) {
            for (ServerPlayer player : level.players()) {
                player.getPersistentData().putBoolean(TAG_PARTICIPATING, false);
                clearClientStateIfNeeded(player);
            }
            restoreNpcs(level);
            removeFestivalMonsters(level);
            removeShortcutMinecarts(level);
        }
        clearFestivalState();

    }

    public static void onMapOverlayApplied(ServerLevel level) {
        ensureFestivalMonsters(level);
        ensureRewardProps(level);
    }

    public static void tickNpcActors(ServerLevel level) {
        if (level == null) {
            return;
        }
        boolean venueActive = (isActiveSpiritEveDay() && hasCurrentSessionParticipant(level))
            || FestivalService.isDebugActiveFestival(FESTIVAL_ID);
        tickActors(level, venueActive);
        if (!venueActive) {
            removeFestivalMonsters(level);
        }
    }

    public static void requestDebugNpcs(ServerLevel level) {
        if (level == null) {
            return;
        }
        selectRoster(level);
        actors.requestDebugStart(level);
        tickActors(level, true);
        ensureFestivalMonsters(level);
    }

    public static void restoreNpcs(ServerLevel level) {
        actors.restore(level);
        removeFestivalMonsters(level);
    }

    public static String debugNpcStatus(ServerLevel level) {
        StringBuilder message = new StringBuilder("Spirit's Eve NPC actors: ")
            .append(actors.isActorsActive() ? "ACTIVE" : "INACTIVE")
            .append(", definitions=").append(actors.actorIds().size());
        if (level == null) {
            return message.append(", level=null").toString();
        }
        int monsterCount = level.getEntitiesOfClass(LivingEntity.class, VENUE_BOUNDS.inflate(8.0D), SpiritEveFestivalService::isFestivalMonster).size();
        message.append(", monsters=").append(monsterCount);
        for (String npcId : actors.actorIds().stream().sorted().toList()) {
            StardewNpcEntity npc = actors.findActorEntity(level, npcId);
            message.append("\n - ").append(npcId)
                .append(": ").append(npc == null ? "missing" : fmt(npc.position()));
        }
        return message.toString();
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
        if (!isActiveSpiritEveDay() && !FestivalService.isDebugActiveFestival(FESTIVAL_ID)) {
            player.getPersistentData().putBoolean(TAG_PARTICIPATING, false);
            clearClientStateIfNeeded(player);
            return;
        }
        if (isParticipant(player)) {
            player.getPersistentData().putBoolean(TAG_PARTICIPATING, true);

            syncFestivalMusic(player, FestivalMusicStatePayload.SPIRITS_EVE);
            player.getPersistentData().putBoolean(TAG_MUSIC_SYNCED, true);
            return;
        }
        clearClientStateIfNeeded(player);
    }

    public static void onPlayerLogout(ServerPlayer player) {
        if (player == null) {
            return;
        }
        CART_RIDES.remove(player.getUUID());
        CONFIRM_STATE.clearPlayer(player.getUUID());
        LAST_OUTSIDE_ENTRY.remove(player.getUUID());
        LAST_INSIDE_ENTRY.remove(player.getUUID());
        if (!EXIT_VOTE_PARTICIPANTS.isEmpty()) {
            checkExitVote(player.serverLevel());
        }
    }

    public static void markFestivalDialogueSeen(ServerPlayer player, String npcId) {
    }

    public static void onPlayerConfirmed(ServerPlayer player, OpenFestivalConfirmPayload.Action action, boolean confirmed) {
        if (player == null || action == null) {
            return;
        }
        if (action == OpenFestivalConfirmPayload.Action.ENTER) {
            if (confirmed) {
                enterFestival(player);
            } else {
                moveToLastOutsideEntry(player.serverLevel(), player);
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
            moveToLastInsideEntry(player.serverLevel(), player);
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
        return FestivalDialogueService.resolveDialogueKey(FESTIVAL_ID, canonicalId,
            currentYear());
    }

    public static boolean tryOpenPierreFestivalShop(ServerPlayer player) {
        return ActiveFestivalShop.SPIRITS.open(player);
    }

    public static boolean tryOpenGoldenPumpkinChest(ServerPlayer player, BlockPos pos) {
        return SpiritEveMazeChest.open(player, pos);
    }

    public static boolean canOpenGoldenPumpkinChest(ServerPlayer player, BlockPos pos) {
        return SpiritEveMazeChest.canOpen(player, pos);
    }

    public static boolean tryUseShortcutMinecart(ServerPlayer player, MinecartStationEntity minecart) {
        if (!canUseShortcutMinecart(player, minecart)) {
            return false;
        }
        String stationId = minecart.getStationId();
        if (RETURN_MINECART_ID.equals(stationId) || !isParticipant(player)) {
            return true;
        }
        sendShortcutQuestion(player);
        return true;
    }

    public static boolean canUseShortcutMinecart(ServerPlayer player, MinecartStationEntity minecart) {
        if (player == null || minecart == null) {
            return false;
        }
        String stationId = minecart.getStationId();
        return RETURN_MINECART_ID.equals(stationId)
            || SHORTCUT_MINECART_ID.equals(stationId);
    }

    public static void handleQuestionResponse(ServerPlayer player, String context, String choiceId) {
        if (!QUESTION_CONTEXT_SHORTCUT.equals(context) || player == null || !isParticipant(player)) {
            return;
        }
        if (!"yes".equals(choiceId) || !player.blockPosition().closerThan(shortcutPosition(), 6.0D)) {
            return;
        }
        player.closeContainer();
        player.stopUsingItem();
        CART_RIDES.putIfAbsent(player.getUUID(), new CartRide(player.serverLevel().getGameTime(), player.position()));
    }

    private static void tickCartRide(ServerPlayer player, CartRide ride) {
        long elapsed = player.serverLevel().getGameTime() - ride.start();
        if (!isParticipant(player) || !player.isAlive()) {
            CART_RIDES.remove(player.getUUID());
            PacketDistributor.sendToPlayer(player, new DesertBusFadePayload((byte)1, 1));
            return;
        }
        if (elapsed < 40) {
            player.setDeltaMovement(Vec3.ZERO);
            if (player.position().distanceToSqr(ride.origin()) > .015) {
                player.connection.teleport(ride.origin().x,ride.origin().y,ride.origin().z,player.getYRot(),player.getXRot());
            }
            if (elapsed == 30) PacketDistributor.sendToPlayer(player, new DesertBusFadePayload((byte)0, 10));
            return;
        }
        CART_RIDES.remove(player.getUUID());
        player.playNotifySound(ModSounds.STAIRS_DOWN.get(), SoundSource.PLAYERS, 1.0F, 1.0F);
        ModTeleport.to(player, player.serverLevel(), SHORTCUT_RETURN_TARGET.x, SHORTCUT_RETURN_TARGET.y,
                SHORTCUT_RETURN_TARGET.z, yaw('S'), 0);
        player.setDeltaMovement(Vec3.ZERO);
        player.fallDistance = 0;
        PacketDistributor.sendToPlayer(player, new DesertBusFadePayload((byte)1, 10));
    }

    public static boolean isMainEventActive() {
        return false;
    }

    public static String debugStatus(ServerLevel level) {
        int participants = level == null ? 0 : (int) level.players().stream().filter(SpiritEveFestivalService::isParticipant).count();
        int musicSynced = level == null ? 0 : (int) level.players().stream()
            .filter(player -> player.getPersistentData().getBoolean(TAG_MUSIC_SYNCED))
            .count();
        boolean overlayApplied = level != null && FestivalMapOverlayManager.isApplied(level, OVERLAY_ID);
        return "Spirit's Eve: participants=" + participants
            + ", musicSynced=" + musicSynced
            + ", npcActors=" + (actors.isActorsActive() ? "active" : "inactive")
            + ", overlayApplied=" + overlayApplied
            + ", timeFreeze=" + FestivalService.isVenueClockPaused(FESTIVAL_ID)
            + ", overlayBounds=(-36,63,-77)..(74,85,22)"
            + ", entryExitBounds=(-39,64,-70)..(78,84,29)"
            + ", year=" + currentYear();
    }

    /** Town events must also wait while the evening map is still being applied. */
    public static boolean ownsTownArrival() {
        return FestivalService.isDebugActiveFestival(FESTIVAL_ID)
            || FestivalService.getActiveFestivalToday().filter(definition ->
                FESTIVAL_ID.equals(definition.id()) && FestivalService.currentTimeOfDay() >= definition.startTime()).isPresent();
    }

    private static boolean isActiveSpiritEveDay() {
        return FestivalService.getActiveFestivalToday()
            .filter(definition -> FESTIVAL_ID.equals(definition.id()))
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

    private static void clearRuntimeState(ServerLevel level) {

        for (ServerPlayer player : level.players()) {
            player.getPersistentData().putBoolean(TAG_PARTICIPATING, false);
            clearClientStateIfNeeded(player);
        }
        restoreNpcs(level);
        removeFestivalMonsters(level);
        removeShortcutMinecarts(level);
        clearFestivalState();
    }

    private static void syncParticipantMusic(ServerLevel level) {
        if (level == null) {
            return;
        }
        for (ServerPlayer player : level.players()) {
            boolean shouldPlay = isParticipant(player);
            boolean synced = player.getPersistentData().getBoolean(TAG_MUSIC_SYNCED);
            if (shouldPlay && !synced) {
                syncFestivalMusic(player, FestivalMusicStatePayload.SPIRITS_EVE);
                player.getPersistentData().putBoolean(TAG_MUSIC_SYNCED, true);
            } else if (!shouldPlay && synced) {
                clearClientStateIfNeeded(player);
            }
        }
    }

    private static void clearClientStateIfNeeded(ServerPlayer player) {
        if (player == null) {
            return;
        }
        if (player.getPersistentData().getBoolean(TAG_MUSIC_SYNCED)) {
            syncFestivalMusic(player, FestivalMusicStatePayload.RELEASE);
        }
        player.getPersistentData().putBoolean(TAG_MUSIC_SYNCED, false);
    }

    private static void syncFestivalMusic(ServerPlayer player, String track) {
        PacketDistributor.sendToPlayer(player, new FestivalMusicStatePayload(track));
    }

    private static void tickActors(ServerLevel level, boolean activeRequested) {
        if (activeRequested) {
            selectRoster(level);
        }
        actors.tick(level, activeRequested);
    }

    private static void selectRoster(ServerLevel level) {
        boolean nextEvenYear = currentYear() % 2 == 0;
        int layout = level != null && LeoMainlandArrival.hasMovedIn(level) ? (nextEvenYear ? 2 : 1) : 0;
        if (layout != leoLayout || nextEvenYear != evenYear) {
            actors.restore(level);
            evenYear = nextEvenYear;
            actors = createRuntime(layout);
            leoLayout = layout;
        }
    }


    private static void ensureFestivalMonsters(ServerLevel level) {
        if (level == null || level.dimension() != ModDimensions.STARDEW_VALLEY) {
            return;
        }
        boolean activeRequested = (isActiveSpiritEveDay() && hasCurrentSessionParticipant(level))
            || FestivalService.isDebugActiveFestival(FESTIVAL_ID)
            || actors.isDebugRequested();
        if (!activeRequested) {
            removeFestivalMonsters(level);
            return;
        }
        var exhibits = SpiritEveActors.exhibits(currentYear() % 2 == 0);
        var existing = level.getEntitiesOfClass(Mob.class, VENUE_BOUNDS, SpiritEveFestivalService::isFestivalMonster);
        for (int index = 0; index < exhibits.size(); index++) {
            var exhibit = exhibits.get(index);
            String tag = monsterSpawnTag(index);
            Mob mob = existing.stream().filter(m -> m.getTags().contains(tag) && m.getType() == exhibit.type().get())
                    .findFirst().orElse(null);
            if (mob == null) {
                var start = com.stardew.craft.port.PortJava.getFirst(exhibit.path());
                level.getChunkAt(BlockPos.containing(start.position()));
                mob = exhibit.type().get().create(level);
                if (mob == null) continue;
                mob.addTag(MONSTER_TAG);
                mob.addTag(ACTOR_TAG);
                mob.addTag(tag);
                mob.getPersistentData().putBoolean(MONSTER_PERSISTENT_FLAG, true);
                mob.setNoAi(true);
                mob.setInvulnerable(true);
                mob.setPersistenceRequired();
                mob.setSilent(true);
                mob.setCanPickUpLoot(false);
                mob.moveTo(start.position().x, start.position().y, start.position().z, start.yaw(), 0);
                if (!level.addFreshEntity(mob)) continue;
            }
            // Both the world-tick and an overlay-apply notification can reach this method.
            var data = mob.getPersistentData();
            long now = level.getGameTime();
            if (data.getLong("ExhibitLastTick") == now) continue;
            data.putLong("ExhibitLastTick", now);
            int step = Math.floorMod(data.getInt("ExhibitStep"), exhibit.path().size());
            var point = exhibit.path().get(step);
            mob.setYRot(point.yaw());
            mob.setYHeadRot(point.yaw());
            mob.setYBodyRot(point.yaw());
            var delta = point.position().subtract(mob.position()).multiply(1, 0, 1);
            if (delta.lengthSqr() > 0.0001) {
                mob.move(net.minecraft.world.entity.MoverType.SELF, delta.scale(Math.min(1, 0.075 / delta.length())));
            } else if (data.getInt("ExhibitPause") >= point.pauseTicks()) {
                data.putInt("ExhibitStep", (step + 1) % exhibit.path().size());
                data.putInt("ExhibitPause", 0);
            } else {
                data.putInt("ExhibitPause", data.getInt("ExhibitPause") + 1);
            }
        }
        for (Mob old : existing) {
            boolean valid = false;
            for (int i = 0; i < exhibits.size(); i++) {
                if (old.getTags().contains(monsterSpawnTag(i)) && old.getType() == exhibits.get(i).type().get()) {
                    valid = true;
                    break;
                }
            }
            if (!valid) old.discard();
        }
    }

    private static void removeFestivalMonsters(ServerLevel level) {
        if (level == null || level.dimension() != ModDimensions.STARDEW_VALLEY) {
            return;
        }
        level.getEntitiesOfClass(LivingEntity.class, VENUE_BOUNDS.inflate(8.0D), SpiritEveFestivalService::isFestivalMonster)
            .forEach(LivingEntity::discard);
    }

    private static boolean isFestivalMonster(LivingEntity entity) {
        return entity != null && (entity.getTags().contains(MONSTER_TAG)
            || entity.getPersistentData().getBoolean(MONSTER_PERSISTENT_FLAG));
    }

    private static String monsterSpawnTag(int index) {
        return MONSTER_TAG + "_" + index;
    }

    private static void ensureRewardProps(ServerLevel level) {
        if (level == null || level.dimension() != ModDimensions.STARDEW_VALLEY) {
            return;
        }
        boolean activeRequested = (isActiveSpiritEveDay() && hasCurrentSessionParticipant(level))
            || FestivalService.isDebugActiveFestival(FESTIVAL_ID)
            || actors.isDebugRequested();
        if (!activeRequested) {
            removeShortcutMinecarts(level);
            return;
        }
        ensureShortcutMinecart(level, shortcutPosition(), SHORTCUT_MINECART_ID);
    }

    private static void ensureShortcutMinecart(ServerLevel level, BlockPos pos, String stationId) {
        if (findShortcutMinecart(level, pos, stationId) != null) {
            return;
        }
        level.getChunkAt(pos);
        MinecartStationEntity minecart = new MinecartStationEntity(level, pos, stationId);
        minecart.addTag(ACTOR_TAG);
        minecart.addTag(stationId);
        if (!level.addFreshEntity(minecart)) {
            minecart.discard();
        }
    }

    private static MinecartStationEntity findShortcutMinecart(ServerLevel level, BlockPos pos, String stationId) {
        AABB box = new AABB(pos).inflate(0.75D, 1.5D, 0.75D);
        return level.getEntitiesOfClass(MinecartStationEntity.class, box, minecart ->
                minecart.isAlive() && stationId.equals(minecart.getStationId()))
            .stream()
            .min(Comparator.comparingInt(Entity::getId))
            .orElse(null);
    }

    private static void removeShortcutMinecarts(ServerLevel level) {
        if (level == null || level.dimension() != ModDimensions.STARDEW_VALLEY) {
            return;
        }
        level.getEntitiesOfClass(MinecartStationEntity.class, VENUE_BOUNDS.inflate(8.0D), minecart ->
                SHORTCUT_MINECART_ID.equals(minecart.getStationId()) || RETURN_MINECART_ID.equals(minecart.getStationId()))
            .forEach(MinecartStationEntity::discard);
    }

    static int currentYear() {
        StardewTimeManager time = StardewTimeManager.get();
        return time == null ? 1 : time.getCurrentYear();
    }

    private static void sendShortcutQuestion(ServerPlayer player) {
        PacketDistributor.sendToPlayer(player, new OpenDesertFestivalQuestionPayload(
            QUESTION_CONTEXT_SHORTCUT,
            0,
            "",
            Component.Serializer.toJson(Component.translatable("stardewcraft.festival.spirit_eve.shortcut.question")),
            List.of(
                response("yes", Component.translatable("stardewcraft.dialog.yes"), player),
                response("no", Component.translatable("stardewcraft.dialog.no"), player)
            )
        ));
    }

    private static OpenDesertFestivalQuestionPayload.ResponseOption response(String id, Component label, ServerPlayer player) {
        return new OpenDesertFestivalQuestionPayload.ResponseOption(
            id,
            Component.Serializer.toJson(label)
        );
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
            player.displayClientMessage(Component.translatable("message.stardewcraft.festival.spirit_eve.unavailable"), true);
            return;
        }

        player.getPersistentData().putBoolean(TAG_PARTICIPATING, true);
        player.getPersistentData().putBoolean(TAG_MUSIC_SYNCED, false);
        syncFestivalMusic(player, FestivalMusicStatePayload.SPIRITS_EVE);
        player.getPersistentData().putBoolean(TAG_MUSIC_SYNCED, true);
        Vec3 target = safeInsideEntryTarget(player, SAFE_ENTRY_RETURN);
        ModTeleport.to(player, player.serverLevel(), target.x, target.y, target.z, player.getYRot(), player.getXRot());
        player.setDeltaMovement(Vec3.ZERO);
        player.fallDistance = 0.0F;
        LAST_INSIDE_ENTRY.put(player.getUUID(), target);
        tickNpcActors(player.serverLevel());
        ensureFestivalMonsters(player.serverLevel());
        ensureRewardProps(player.serverLevel());
    }

    private static void tickPlayer(ServerLevel level, ServerPlayer player) {
        if (player == null || player.isSpectator() || player.level().dimension() != ModDimensions.STARDEW_VALLEY) {
            return;
        }
        var ride = CART_RIDES.get(player.getUUID());
        if (ride != null) {
            tickCartRide(player, ride);
            return;
        }
        boolean inside = isInsideVenue(player.position(), currentYear());
        if (isParticipant(player)) {
            if (!inside) {
                moveToLastInsideEntry(level, player);
                if (!EXIT_VOTES.contains(player.getUUID())) promptExit(player);
            } else if (player.onGround()) {
                LAST_INSIDE_ENTRY.put(player.getUUID(), player.position());
            }
            return;
        }

        if (!inside) {
            LAST_OUTSIDE_ENTRY.put(player.getUUID(), player.position());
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
        // Each entry attempt moves the player outside. Re-crossing must recover a
        // question displaced by another screen, even if its old reply never arrived.
        CONFIRM_STATE.reprompt(player, OpenFestivalConfirmPayload.Action.ENTER);
    }

    private static void promptExit(ServerPlayer player) {
        CONFIRM_STATE.prompt(player, OpenFestivalConfirmPayload.Action.EXIT);
    }

    static void moveToLastOutsideEntry(ServerLevel level, ServerPlayer player) {
        Vec3 target = LAST_OUTSIDE_ENTRY.get(player.getUUID());
        if (target == null || isInsideVenue(target, currentYear())) {
            target = pushOutsideEntry(player.position());
        }
        target = FestivalBoundaryReturn.findSafeOutside(player, ENTRY_EXIT_BOUNDS, target);
        ModTeleport.to(player, level, target.x, target.y, target.z, player.getYRot(), player.getXRot());
        player.setDeltaMovement(Vec3.ZERO);
        player.fallDistance = 0.0F;
        LAST_OUTSIDE_ENTRY.put(player.getUUID(), target);
    }

    private static void moveToLastInsideEntry(ServerLevel level, ServerPlayer player) {
        Vec3 target = LAST_INSIDE_ENTRY.get(player.getUUID());
        if (target == null && isInsideVenue(player.position(), currentYear())) target = player.position();
        target = safeInsideEntryTarget(player, target);
        ModTeleport.to(player, level, target.x, target.y, target.z, player.getYRot(), player.getXRot());
        player.setDeltaMovement(Vec3.ZERO);
        player.fallDistance = 0.0F;
        LAST_INSIDE_ENTRY.put(player.getUUID(), target);
    }

    private static Vec3 pushOutsideEntry(Vec3 current) {
        return FestivalBoundaryReturn.pushOutside(ENTRY_EXIT_BOUNDS, current);
    }

    private static Vec3 safeInsideEntryTarget(ServerPlayer player, Vec3 preferred) {
        int year = currentYear();
        Vec3 target = FestivalBoundaryReturn.findSafeInside(player, ENTRY_EXIT_BOUNDS,
            isInsideVenue(preferred, year) ? preferred : SAFE_ENTRY_RETURN, SAFE_ENTRY_RETURN);
        return isInsideVenue(target, year) ? target : SAFE_ENTRY_RETURN;
    }

    static boolean isInsideVenue(Vec3 position, int year) {
        if (position == null || position.y < 63 || position.y >= 69) return false;
        BlockPos cell = BlockPos.containing(position);
        int x = cell.getX();
        int z = cell.getZ();
        // Match the shared plaza perimeter and the open west entrance.
        if (z >= -11) {
            if (z < -7) return x >= -39 && x <= 36;
            if (z < 1) return x >= -36 && x <= 36;
            if (z < 9) return x >= -36 && x <= 14;
            if (z < 19) return x >= -33 && x <= 14;
            return z <= 22 && x >= -7 && x <= 14;
        }
        if (z >= -15) return x >= -13 && x <= 5;
        if (z >= -29) return x >= -9 && x <= 6;
        if (year % 2 == 0) {
            // The even route follows the shaped park and the north-east prize nook.
            if (z >= -31) return x >= -9 && x <= -6;
            if (z >= -33) return x >= -9 && x <= -6 || x >= 13 && x <= 37;
            if (z >= -35) return x >= -18 && x <= 37;
            if (z >= -51) return x >= (z >= -39 ? -18 : -24) && x <= 37;
            if (z == -52) return x >= -24 && x <= 37;
            if (z >= -60) return x >= -24 && (x <= 18 || x >= 31 && x <= 37);
            return z >= -65 && x >= -18 && x <= 18;
        }
        // The odd route keeps the original west maze and its long east minecart approach.
        if (x >= 42) {
            if (z >= -46 && z <= -42) return x <= 73;
            return x >= 65 && x <= 73 && z >= -61 && z < -46;
        }
        if (z >= -32) return x >= -9 && x <= 1;
        if (z == -33) return x >= -9 && x <= 22;
        if (z >= -41) return x >= -18 && x <= 38;
        if (z >= -54) return x >= -24 && x <= 41;
        if (z >= -57) return x >= -24 && x <= 18;
        return z >= -65 && x >= -18 && x <= 18;
    }

    private static Component blockedEntryMessage(ServerLevel level) {
        String key = FestivalService.isActiveFestivalEntryClosedForToday(level, FESTIVAL_ID)
            ? "message.stardewcraft.festival.ended"
            : "message.stardewcraft.festival.spirit_eve.setup";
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
        int voteCount = exitVoteCount(voters);
        if (voters.isEmpty()) {
            CONFIRM_STATE.clearVote(OpenFestivalConfirmPayload.Action.EXIT);
            return;
        }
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

        if (!participants.isEmpty()) {
            FestivalService.applyExitTime(level, FESTIVAL_ID);
        }
        for (ServerPlayer participant : participants) {
            participant.getPersistentData().putBoolean(TAG_PARTICIPATING, false);
            participant.getPersistentData().putBoolean(TAG_MUSIC_SYNCED, false);
            syncFestivalMusic(participant, FestivalMusicStatePayload.RELEASE);
            FestivalHomecoming.sendHome(participant, FESTIVAL_ID);
        }
        clearFestivalState();
        if (level != null) {
            restoreNpcs(level);
            removeFestivalMonsters(level);
            removeShortcutMinecarts(level);
            FestivalService.endFestival(level, FESTIVAL_ID);
        }
        if (!participants.isEmpty()) {
            FestivalService.syncExitClock();
        }
    }

    private static List<ServerPlayer> onlineParticipants(ServerLevel level) {
        if (level == null) {
            return List.of();
        }
        return level.players().stream().filter(SpiritEveFestivalService::isParticipant).toList();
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
            .filter(SpiritEveFestivalService::isParticipant)
            .toList();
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

    private static void clearFestivalState() {
        CART_RIDES.clear();
        LAST_OUTSIDE_ENTRY.clear();
        LAST_INSIDE_ENTRY.clear();
        CONFIRM_STATE.clearAll();

        actors.setDebugRequested(false);
    }

    private static String canonical(String npcId) {
        return npcId == null ? "" : npcId.trim().toLowerCase(Locale.ROOT);
    }

    private static String fmt(Vec3 position) {
        if (position == null) {
            return "null";
        }
        return String.format(Locale.ROOT, "(%.2f,%.2f,%.2f)", position.x, position.y, position.z);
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
