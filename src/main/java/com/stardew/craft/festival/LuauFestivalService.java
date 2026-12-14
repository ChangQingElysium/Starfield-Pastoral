package com.stardew.craft.festival;

import com.stardew.craft.port.PortEntities;
import com.stardew.craft.server.ServerScopedState;
import com.stardew.craft.inventory.FarmBackpack;

import com.stardew.craft.core.ModDimensions;
import com.stardew.craft.entity.ModEntities;
import com.stardew.craft.entity.npc.StardewNpcEntity;
import com.stardew.craft.api.v1.item.StardewItemDataApi;
import com.stardew.craft.item.ModItems;
import com.stardew.craft.network.payload.FestivalMusicStatePayload;
import com.stardew.craft.network.payload.OpenFestivalConfirmPayload;
import com.stardew.craft.item.quality.QualityHelper;
import com.stardew.craft.npc.runtime.NpcCentralMovementService;
import com.stardew.craft.npc.runtime.NpcFriendshipDataManager;
import com.stardew.craft.npc.runtime.NpcInteractionService;
import com.stardew.craft.time.StardewTimeManager;
import com.stardew.craft.cutscene.server.ServerCutsceneTracker;
import com.stardew.craft.cutscene.network.CutsceneAnchorPayload;
import com.stardew.craft.gingerisland.LeoMainlandArrival;
import com.stardew.craft.warp.ModTeleport;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import com.stardew.craft.port.net.neoforged.neoforge.network.PacketDistributor;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static com.stardew.craft.festival.FestivalNpcActorRuntime.actor;
import static com.stardew.craft.festival.FestivalNpcActorRuntime.actorMap;
import static com.stardew.craft.npc.NpcIds.canonical;
import static com.stardew.craft.festival.FestivalNpcActorRuntime.point;
import static com.stardew.craft.festival.FestivalNpcActorRuntime.route;

public final class LuauFestivalService {
    public static final String FESTIVAL_ID = "summer11";
    private static final String OVERLAY_ID = "Beach-Luau";
    private static final String MAIN_EVENT_CUTSCENE_ID = "luau_main_event";
    private static final String MOVEMENT_OWNER = "luau";
    private static final String ACTOR_TAG = "stardewcraft_luau_actor";
    private static final String TAG_PARTICIPATING = "stardewcraft_luau_participating";
    private static final String TAG_MUSIC_SYNCED = "stardewcraft_luau_music_synced";
    private static final int STATIC_VERIFY_TICKS = 100;
    private static final int SPAWN_RETRY_TICKS = 100;

    private static final AABB ENTRY_EXIT_BOUNDS = inclusiveBox(new BlockPos(-3, 73, 83), new BlockPos(141, 59, 175)).expandTowards(0.0D, -1.0D, 0.0D);
    private static final AABB VENUE_BOUNDS = inclusiveBox(new BlockPos(27, 59, 88), new BlockPos(90, 63, 160));
    /** Each year's venue (LuauLayout): Pierre's counter and the soup pot move with the map. */
    static boolean evenYearMap() { return StardewTimeManager.get().getCurrentYear() % 2 == 0; }
    private static AABB box(int[] c) { return inclusiveBox(new BlockPos(c[0], c[1], c[2]), new BlockPos(c[3], c[4], c[5])); }
    static boolean inPierreShopZone(Vec3 position) { return box(LuauLayout.pierreCounter(evenYearMap())).contains(position); }
    private static AABB soupZone() { return box(LuauLayout.soupZone(evenYearMap())); }
    private static final Vec3 SAFE_ENTRY_RETURN = new Vec3(68.5D, 60.0D, 94.5D);
    public static final String LEO_LAYOUT_ANCHOR = "luau_leo_layout";
    private static final FestivalNpcActorRuntime.Hooks ACTOR_HOOKS = new FestivalNpcActorRuntime.Hooks() {
        @Override
        public boolean shouldResumeNpcSpawn(String npcId) {
            return !"governor".equals(npcId);
        }

        @Override
        public boolean shouldForceSpawnNpc(String npcId) {
            return !"governor".equals(npcId);
        }

        @Override
        public StardewNpcEntity createMissingActor(ServerLevel level,
                                                   FestivalNpcActorRuntime.ActorDefinition definition,
                                                   FestivalNpcActorRuntime.ActorRuntime actorRuntime) {
            if (!"governor".equals(definition.npcId())) {
                return null;
            }
            return spawnGovernor(level, definition.points().get(0));
        }

        @Override
        public void onActorBound(ServerLevel level, FestivalNpcActorRuntime.ActorDefinition definition,
                                 StardewNpcEntity npc, FestivalNpcActorRuntime.ActorRuntime runtime) {
            var action = LuauLayout.actions(evenYear).get(definition.npcId());
            if (action != null && !definition.hasRoute()
                    && (!action.asset().equals(npc.getStagedAnimation().getString("asset"))
                    || !action.clip().equals(npc.getStagedAnimation().getString("clip")))) {
                npc.setStagedAnimation(action.asset(), action.clip(), level.getGameTime());
            }
        }

        @Override
        public void onRestoreNpc(ServerLevel level, String npcId, StardewNpcEntity npc) {
            if ("governor".equals(npcId)) {
                npc.discard();
            } else {
                for (var actions : List.of(LuauLayout.actions(false), LuauLayout.actions(true))) {
                    var action = actions.get(npcId);
                    if (action != null) npc.clearStagedAnimation(action.clip());
                }
                FestivalNpcActorRuntime.Hooks.super.onRestoreNpc(level, npcId, npc);
            }
        }
    };
    private static int leoLayout;
    private static boolean evenYear;
    private static boolean kentAttends;
    private static FestivalNpcActorRuntime actors = createRuntime(0);

    private static FestivalNpcActorRuntime createRuntime(int layout) {
        return new FestivalNpcActorRuntime(new FestivalNpcActorRuntime.Config(
            "Luau", MOVEMENT_OWNER, ACTOR_TAG, "luau_", VENUE_BOUNDS,
            STATIC_VERIFY_TICKS, SPAWN_RETRY_TICKS, FestivalNpcActorRuntime.DEFAULT_ROTATE_TICKS,
            false, createActors(layout)
        ), ACTOR_HOOKS);
    }

    private static void selectRoster(ServerLevel level) {
        boolean nextEvenYear = StardewTimeManager.get().getCurrentYear() % 2 == 0;
        int layout = level != null && LeoMainlandArrival.hasMovedIn(level) ? (nextEvenYear ? 2 : 1) : 0;
        boolean nextKent = StardewTimeManager.get().getCurrentYear() > 1;
        if (layout != leoLayout || nextEvenYear != evenYear || nextKent != kentAttends) {
            actors.restore(level);
            evenYear = nextEvenYear;
            kentAttends = nextKent;
            actors = createRuntime(layout);
            leoLayout = layout;
        }
    }

    private static final Map<UUID, Vec3> LAST_OUTSIDE_ENTRY = ServerScopedState.track("LuauFestivalService.LAST_OUTSIDE_ENTRY", new LinkedHashMap<>());
    private static final Map<UUID, Vec3> LAST_INSIDE_ENTRY = ServerScopedState.track("LuauFestivalService.LAST_INSIDE_ENTRY", new LinkedHashMap<>());
    private record SoupOffer(InteractionHand hand, ItemStack item, List<ItemStack> inventory, BlockPos clicked) {}
    private static final Map<UUID, SoupOffer> offers = ServerScopedState.track("LuauFestivalService.offers", new HashMap<>());
    private static LuauRound round = new LuauRound();
    private static FestivalSessionState boundSession;
    private static final String TASTING_DUE = "stardewcraft_luau_tasting_due";
    private static final ResourceLocation QUALITY_ICONS = new ResourceLocation("stardewcraft", "quality_icons");
    private static final ResourceLocation TASTE_RECEIPT = new ResourceLocation("stardewcraft", "luau_taste");
    private static final ResourceLocation SOUP_ACHIEVEMENT = new ResourceLocation("stardewcraft", "adventure/unforgettable_soup");
    private static final Set<UUID> debugTasted = ServerScopedState.track("LuauFestivalService.debugTasted", new HashSet<>());
    private static final ActiveFestivalConfirmState CONFIRM_STATE = new ActiveFestivalConfirmState(LuauFestivalService::onPlayerConfirmed);
    private static final Set<UUID> EXIT_VOTES = CONFIRM_STATE.votes(OpenFestivalConfirmPayload.Action.EXIT);
    private static final Set<UUID> EXIT_VOTE_PARTICIPANTS = CONFIRM_STATE.voteParticipants(OpenFestivalConfirmPayload.Action.EXIT);
    private static final Set<UUID> START_VOTES = CONFIRM_STATE.votes(OpenFestivalConfirmPayload.Action.LUAU_START);
    private static final Set<UUID> START_VOTE_PARTICIPANTS = CONFIRM_STATE.voteParticipants(OpenFestivalConfirmPayload.Action.LUAU_START);
    private static boolean mainEventActive;
    private static int mainEventReaction = 2;

    static {
        // Same state a fresh server process starts with; memory only, the world is already gone.
        com.stardew.craft.server.ServerScopedState.onStop("LuauFestivalService.session", () -> {
            clearFestivalState();
            actors.clearRuntime();
        });
    }

    private LuauFestivalService() {
    }

    public static void tick(ServerLevel level) {
        if (level == null) {
            return;
        }
        if (!isActiveLuauDay() && !FestivalService.isDebugActiveFestival(FESTIVAL_ID)) {
            clearRuntimeState(level);
            return;
        }
        bindVisit(level);
        if (boundSession != null && (boundSession.unreadableLuau()
            || (boundSession.phase() == FestivalSessionPhase.MAIN_EVENT && round.cast.isEmpty()))
            && !onlineParticipants(level).isEmpty()) {
            finishFestival(level);
            return;
        }
        syncParticipantMusic(level);
        for (ServerPlayer player : level.players()) {
            tickPlayer(level, player);
        }
        advanceCompletedCutscene(level);
    }

    public static void tickNpcActors(ServerLevel level) {
        if (level == null) {
            return;
        }
        boolean activeDay = isActiveLuauDay();
        boolean debugActive = actors.isDebugRequested() && FestivalMapOverlayManager.isApplied(level, OVERLAY_ID);
        boolean venueActive = activeDay
            && FestivalMapOverlayManager.isApplied(level, OVERLAY_ID)
            && (FestivalService.isActiveFestivalEntryOpen(level, FESTIVAL_ID) || hasCurrentSessionParticipant(level));
        tickActors(level, venueActive || debugActive);
    }

    public static void startDebugFestival(ServerLevel level) {
        if (level == null) {
            return;
        }
        clearFestivalState();
        FestivalService.setDebugActiveFestival(FESTIVAL_ID);

        CONFIRM_STATE.clearAll();
        LAST_OUTSIDE_ENTRY.clear();
        LAST_INSIDE_ENTRY.clear();
        for (ServerPlayer player : level.players()) {
            player.getPersistentData().putBoolean(TAG_PARTICIPATING, true);
        }
        requestDebugNpcs(level);
    }

    public static void restoreDebugFestival(ServerLevel level) {
        FestivalService.clearDebugActiveFestival(FESTIVAL_ID);
        if (level != null) {
            for (ServerPlayer player : level.players()) {
                player.getPersistentData().putBoolean(TAG_PARTICIPATING, false);
            }
        }
        clearFestivalState();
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
        actors.restore(level);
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
        bindVisit(level);
        var due = player.getPersistentData().getCompound(TASTING_DUE);
        if (!due.isEmpty() && (boundSession == null || boundSession.year() != due.getInt("Year")
            || !mainEventActive || !round.cast.contains(player.getUUID()))) {
            settleTasting(player, due);
        }
        if (!isActiveLuauDay()) {
            clearLuauClientStateIfNeeded(player);
            return;
        }
        if (isParticipant(player)) {
            player.getPersistentData().putBoolean(TAG_PARTICIPATING, true);

            syncFestivalMusic(player, FestivalMusicStatePayload.EVENT2);
            player.getPersistentData().putBoolean(TAG_MUSIC_SYNCED, true);
            if (mainEventActive && FestivalCutsceneBarrier.needsPlayback(player.getUUID(),
                round.cast, round.completed)) {
                startCeremonyFor(player, MAIN_EVENT_CUTSCENE_ID + "_" + mainEventReaction);
            }
            return;
        }
        clearLuauClientStateIfNeeded(player);
    }

    public static void onPlayerLogout(ServerPlayer player) {
        if (player == null) {
            return;
        }
        offers.remove(player.getUUID());
        CONFIRM_STATE.clearPlayer(player.getUUID());
        LAST_OUTSIDE_ENTRY.remove(player.getUUID());
        LAST_INSIDE_ENTRY.remove(player.getUUID());
        if (!EXIT_VOTE_PARTICIPANTS.isEmpty()) {
            checkExitVote(player.serverLevel());
        }
        if (!START_VOTE_PARTICIPANTS.isEmpty()) {
            checkStartVote(player.serverLevel());
        }
    }

    public static boolean isMainEventActive() {
        return mainEventActive;
    }

    public static void onCutsceneCompleted(ServerPlayer player, String eventId) {
        if (player == null || eventId == null) {
            return;
        }
        if (eventId.equals(MAIN_EVENT_CUTSCENE_ID + "_" + mainEventReaction) && mainEventActive
            && round.cast.contains(player.getUUID())) {
            onGovernorTaste(player, eventId);
            if (round.completed.add(player.getUUID())) changed(player.serverLevel());
        }
    }

    private static void advanceCompletedCutscene(ServerLevel level) {
        if (mainEventActive
            && FestivalCutsceneBarrier.ready(level, round.cast, round.completed, LuauFestivalService::isParticipant)) {
            finishFestival(level);
        }
    }

    public static void onPlayerConfirmed(ServerPlayer player, OpenFestivalConfirmPayload.Action action, boolean confirmed) {
        if (player == null) {
            return;
        }
        if (action == OpenFestivalConfirmPayload.Action.ENTER) {
            if (confirmed) {
                enterFestival(player);
            }
            return;
        }
        if (action == OpenFestivalConfirmPayload.Action.EXIT) {
            if (!isParticipant(player)) {
                return;
            }
            if (confirmed) {
                castExitVote(player);
            } else {
                EXIT_VOTES.remove(player.getUUID());
                player.displayClientMessage(Component.translatable("message.stardewcraft.festival.exit_vote_cancelled"), true);
            }
            return;
        }
        if (action == OpenFestivalConfirmPayload.Action.LUAU_ADD_SOUP) {
            if (confirmed) {
                addHeldItemToSoup(player);
            }
            offers.remove(player.getUUID());
            return;
        }
        if (action == OpenFestivalConfirmPayload.Action.LUAU_START) {
            if (confirmed) {
                castStartVote(player);
            }
        }
    }

    public static boolean tryOpenSoupContribution(ServerPlayer player, BlockPos clickedPos, InteractionHand hand) {
        if (hand == null || !canInteractWithSoup(player, clickedPos)) {
            return false;
        }
        bindVisit(player.serverLevel());
        if (mainEventActive || (boundSession != null && boundSession.unreadableLuau())) return true;
        if (round.ingredients.containsKey(player.getUUID())) {
            player.displayClientMessage(Component.translatable("message.stardewcraft.festival.luau.already_added"), true);
            return true;
        }
        ItemStack held = player.getItemInHand(hand);
        List<ItemStack> inventory = new ArrayList<>(36);
        for (int slot = 0; slot < FarmBackpack.capacity(player); slot++) {
            inventory.add(player.getInventory().getItem(slot).copyWithCount(1));
        }
        offers.put(player.getUUID(), new SoupOffer(hand, held.copyWithCount(1), inventory, clickedPos.immutable()));
        CONFIRM_STATE.reprompt(player, OpenFestivalConfirmPayload.Action.LUAU_ADD_SOUP);
        return true;
    }

    public static boolean canInteractWithSoup(ServerPlayer player, BlockPos clickedPos) {
        if (player == null || clickedPos == null || !isParticipant(player)) return false;
        var state = player.level().getBlockState(clickedPos);
        if (!(state.getBlock() instanceof com.stardew.craft.block.decor.LuauGeoFestivalDecorBlock pot)
            || !state.is(com.stardew.craft.block.ModBlocks.LUAU_SOUP_POT.get())) return false;
        BlockPos main = pot.findMainPos(player.level(), clickedPos, state);
        return main != null && soupZone().contains(Vec3.atCenterOf(main))
            && PortEntities.canInteractWithBlock(player, clickedPos, 1);
    }

    public static boolean hasPendingSoupContribution(ServerPlayer player, InteractionHand hand) {
        var offer = player == null ? null : offers.get(player.getUUID());
        return offer != null && offer.hand() == hand
            && CONFIRM_STATE.hasPrompt(player.getUUID(), OpenFestivalConfirmPayload.Action.LUAU_ADD_SOUP);
    }

    public static void markFestivalDialogueSeen(ServerPlayer player, String npcId) {
        if (player != null && "lewis".equals(canonical(npcId))) {
            bindVisit(player.serverLevel());
            if (isParticipant(player) && round.greeted.add(player.getUUID())) changed(player.serverLevel());
        }
    }

    public static boolean tryStartMainEvent(ServerPlayer player) {
        if (player == null || !isParticipant(player) || mainEventActive || !round.greeted.contains(player.getUUID())) {
            return false;
        }
        if (START_VOTES.contains(player.getUUID())) {
            List<ServerPlayer> voters = onlineVoteParticipants(player.serverLevel());
            int voteCount = voteCount(voters);
            player.displayClientMessage(Component.translatable("message.stardewcraft.festival.luau.start_vote_waiting", voteCount, voters.size()), true);
            return true;
        }
        CONFIRM_STATE.reprompt(player, OpenFestivalConfirmPayload.Action.LUAU_START);
        return true;
    }

    public static boolean tryOpenPierreFestivalShop(ServerPlayer player) {
        return ActiveFestivalShop.LUAU.open(player);
    }

    public static boolean canOpenPierreFestivalShop(ServerPlayer player) {
        return ActiveFestivalShop.LUAU.canOpen(player);
    }

    public static String resolveDialogueKey(ServerPlayer player, String npcId) {
        if (player == null || npcId == null || npcId.isBlank() || !isParticipant(player)) {
            return null;
        }
        String canonicalId = canonical(npcId);
        if (!actors.actorIds().contains(canonicalId)) {
            return null;
        }
        return FestivalDialogueService.resolveDialogueKey(FESTIVAL_ID, canonicalId);
    }

    /** The governor has a personal, finite dialogue stack for this visit and no friendship entry. */
    public static void greetGovernor(ServerPlayer player, StardewNpcEntity governor) {
        String key = resolveDialogueKey(player, "governor");
        if (key == null) return;
        var id = player.getUUID();
        var visit = round;
        var line = visit.nextGovernorLine(id, key, evenYear);
        if (line == null) return;
        governor.facePlayerTemporarily(player, 60, () -> {
            if (round != visit || mainEventActive || !isParticipant(player)
                    || !line.equals(visit.nextGovernorLine(id, key, evenYear))) return;
            NpcInteractionService.sendDialoguePacket(player, "governor", line, 0);
            visit.advanceGovernorLine(id);
            changed(player.serverLevel());
        });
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
            player.displayClientMessage(Component.translatable("message.stardewcraft.festival.luau.unavailable"), true);
            return;
        }

        player.getPersistentData().putBoolean(TAG_PARTICIPATING, true);
        bindVisit(player.serverLevel());
        player.getPersistentData().putBoolean(TAG_MUSIC_SYNCED, false);
        syncFestivalMusic(player, FestivalMusicStatePayload.EVENT2);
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
            if (!insideEntry && !mainEventActive) {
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

    private static void moveToLastOutsideEntry(ServerLevel level, ServerPlayer player) {
        Vec3 target = LAST_OUTSIDE_ENTRY.get(player.getUUID());
        if (isInsideEntryBounds(target) || target == null) {
            target = pushOutsideEntry(player.position());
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
            : "message.stardewcraft.festival.luau.setup";
        return Component.translatable(key);
    }

    public static String debugStatus(ServerLevel level) {
        StringBuilder message = new StringBuilder("Luau NPC actors: ")
            .append(actors.isActorsActive() ? "ACTIVE" : "INACTIVE")
            .append(", debugRequested=").append(actors.isDebugRequested())
            .append(", tracked=").append(actors.runtimes().size()).append('/').append(actors.actorIds().size());
        if (level == null) {
            return message.toString();
        }
        for (FestivalNpcActorRuntime.ActorDefinition definition : actors.actors().values()) {
            StardewNpcEntity npc = actors.findActorEntity(level, definition.npcId());
            message.append('\n').append(definition.npcId())
                .append(" pos=").append(npc == null ? "<missing>" : fmt(npc.position()))
                .append(" route=").append(definition.routeTargets().size());
        }
        return message.toString();
    }

    private static void addHeldItemToSoup(ServerPlayer player) {
        contribute(player, -1);
    }

    public static void selectSoupIngredient(ServerPlayer player, UUID prompt, int slot) {
        if (ActiveFestivalConfirmState.consumePrompt(player.getUUID(), OpenFestivalConfirmPayload.Action.LUAU_ADD_SOUP, prompt) != CONFIRM_STATE) return;
        if (slot >= 0 && slot < FarmBackpack.capacity(player)) contribute(player, slot);
        offers.remove(player.getUUID());
    }

    private static void contribute(ServerPlayer player, int slot) {
        if (player == null || !isParticipant(player) || mainEventActive) return;
        if (round.ingredients.containsKey(player.getUUID())) {
            player.displayClientMessage(Component.translatable("message.stardewcraft.festival.luau.already_added"), true);
            return;
        }
        var offer = offers.remove(player.getUUID());
        if (offer == null || !canInteractWithSoup(player, offer.clicked())) return;
        ItemStack held = slot < 0 ? player.getItemInHand(offer.hand()) : player.getInventory().getItem(slot);
        ItemStack expected = slot < 0 ? offer.item() : offer.inventory().get(slot);
        if (!ItemStack.isSameItemSameTags(held, expected) || !canAddToSoup(held)) {
            player.displayClientMessage(Component.translatable("message.stardewcraft.festival.luau.invalid_item"), true);
            return;
        }
        var ingredient = held.copyWithCount(1);
        var metadata = StardewItemDataApi.resolve(ingredient).orElse(null);
        boolean shorts = isMayorShorts(ingredient);
        if (metadata == null && !shorts) return;
        int quality = QualityHelper.getQuality(ingredient);
        round.ingredients.put(player.getUUID(), new LuauRound.Ingredient(
            BuiltInRegistries.ITEM.getKey(ingredient.getItem()).toString(), quality,
            metadata == null ? 0 : metadata.baseSellPrice(), metadata == null ? -300 : metadata.edibility(), shorts));
        changed(player.serverLevel());
        // 原版 addItemToLuauSoup：幸运紫短裤投入后仍还给玩家，其余物品消耗 1 个
        if (!player.getAbilities().instabuild && !isMayorShorts(held)) {
            held.shrink(1);
        }
        player.level().playSound(null, player.blockPosition(), SoundEvents.GENERIC_SPLASH, SoundSource.PLAYERS, 0.8F, 1.0F);
        Component itemName = ingredient.getHoverName();
        player.displayClientMessage(Component.translatable("message.stardewcraft.festival.luau.added_self", itemName), false);
        if (!shorts) {
            Component label = soupChatName(ingredient, quality);
            player.server.getPlayerList().broadcastSystemMessage(Component.translatable(
                "message.stardewcraft.festival.luau.added_broadcast",
                com.stardew.craft.player.PlayerDisplayName.get(player), label), false);
        }
    }

    private static Component soupChatName(ItemStack ingredient, int quality) {
        String glyph = switch (quality) {
            case QualityHelper.SILVER -> "\uE400";
            case QualityHelper.GOLD -> "\uE401";
            case QualityHelper.IRIDIUM, 4 -> "\uE402";
            default -> "";
        };
        if (glyph.isEmpty()) return ingredient.getHoverName();
        // Some item classes already prefix their display name with the written quality.
        var display = ingredient.copy();
        QualityHelper.setQuality(display, QualityHelper.NORMAL);
        var icon = Component.literal(glyph).withStyle(style -> style.withFont(QUALITY_ICONS));
        return display.getHoverName().copy().append(" (").append(icon).append(")");
    }

    public static boolean canAddToSoup(ItemStack stack) {
        if (stack == null || stack.isEmpty()) {
            return false;
        }
        if (isMayorShorts(stack)) {
            return true;
        }
        // 原版 Utility.highlightLuauSoupItems：edibility == -300 或 Category -7（料理）不可投入，仅紫短裤例外
        if (stack.getItem() instanceof com.stardew.craft.item.cooking.CookingDishItem
                || StardewItemDataApi.isCategory(stack, COOKING_CATEGORY)) {
            return false;
        }
        return StardewItemDataApi.resolve(stack).map(data -> data.edibility() != -300).orElse(false);
    }

    private static final net.minecraft.resources.ResourceLocation COOKING_CATEGORY =
            new net.minecraft.resources.ResourceLocation("stardewcraft", "cooking");

    private static boolean isMayorShorts(ItemStack stack) {
        return (stack.is(ModItems.LUCKY_PURPLE_SHORTS.get()) || stack.is(ModItems.TRIMMED_LUCKY_PURPLE_SHORTS.get()));
    }

    private static void castStartVote(ServerPlayer player) {
        if (player == null || !isParticipant(player) || mainEventActive) {
            return;
        }
        List<ServerPlayer> online = onlineParticipants(player.serverLevel());
        CONFIRM_STATE.castVote(
                OpenFestivalConfirmPayload.Action.LUAU_START,
                player.getUUID(),
                online.stream().map(ServerPlayer::getUUID).toList());
        checkStartVote(player.serverLevel());
    }

    private static void checkStartVote(ServerLevel level) {
        List<ServerPlayer> voters = onlineVoteParticipants(level);
        int voteCount = voteCount(voters);
        if (voters.isEmpty() || voteCount >= voters.size()) {
            startMainEvent(level);
            return;
        }
        for (ServerPlayer participant : voters) {
            if (!START_VOTES.contains(participant.getUUID())) {
                CONFIRM_STATE.prompt(participant, OpenFestivalConfirmPayload.Action.LUAU_START);
            }
            participant.displayClientMessage(Component.translatable("message.stardewcraft.festival.luau.start_vote_waiting", voteCount, voters.size()), true);
        }
    }

    private static void castExitVote(ServerPlayer player) {
        if (player == null || !isParticipant(player) || mainEventActive) {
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

    private static void startMainEvent(ServerLevel level) {
        if (level == null || mainEventActive) {
            return;
        }
        List<ServerPlayer> participants = onlineParticipants(level);
        if (participants.isEmpty()) {
            return;
        }
        var tasting = round.taste(participants.size());
        int reaction = tasting.reaction();
        String eventId = MAIN_EVENT_CUTSCENE_ID + "_" + reaction;
        if (!participants.stream().allMatch(participant ->
                ServerCutsceneTracker.canStartEvent(participant, eventId))) {
            CONFIRM_STATE.clearDialog(OpenFestivalConfirmPayload.Action.LUAU_START);
            CONFIRM_STATE.clearVote(OpenFestivalConfirmPayload.Action.LUAU_START);
            for (ServerPlayer participant : participants) {
                participant.displayClientMessage(Component.translatable(
                        "message.stardewcraft.festival.luau.unavailable"), true);
            }
            return;
        }
        mainEventActive = true;
        offers.clear();
        CONFIRM_STATE.clearDialog(OpenFestivalConfirmPayload.Action.LUAU_ADD_SOUP);
        CONFIRM_STATE.clearDialog(OpenFestivalConfirmPayload.Action.LUAU_START);
        CONFIRM_STATE.clearVote(OpenFestivalConfirmPayload.Action.LUAU_START);
        selectRoster(level);
        round.leoLayout = leoLayout;
        mainEventReaction = reaction;
        round.cast.clear();
        round.cast.addAll(participants.stream().map(ServerPlayer::getUUID).toList());
        round.completed.clear();
        changed(level);
        setSessionPhase(level, FestivalSessionPhase.MAIN_EVENT);
        for (ServerPlayer participant : participants) {
            if (boundSession != null) {
                var due = new CompoundTag();
                due.putInt("Year", boundSession.year());
                due.putInt("Reaction", reaction);
                due.putIntArray("Changes", tasting.changes());
                participant.getPersistentData().put(TASTING_DUE, due);
            }
            startCeremonyFor(participant, eventId);
        }
    }

    private static void startCeremonyFor(ServerPlayer player, String eventId) {
        int year = boundSession == null ? StardewTimeManager.get().getCurrentYear() : boundSession.year();
        boolean even = year % 2 == 0;
        int index = round.cast.stream().sorted().toList().indexOf(player.getUUID());
        if (index >= 0) {
            var seat = LuauFarmerSeats.get(player.serverLevel(), even, index);
            if (seat != null) player.connection.teleport(seat.x() + 0.5, seat.y(), seat.z() + 0.5, seat.yaw(), 0);
        }
        PacketDistributor.sendToPlayer(player, new CutsceneAnchorPayload(LEO_LAYOUT_ANCHOR, round.leoLayout, even ? 1 : 0, year));
        ActiveFestivalHandlers.startCutsceneOrRecover(player, eventId);
    }

    private static List<ServerPlayer> onlineParticipants(ServerLevel level) {
        if (level == null) {
            return List.of();
        }
        return level.players().stream().filter(LuauFestivalService::isParticipant).toList();
    }

    private static List<ServerPlayer> onlineVoteParticipants(ServerLevel level) {
        if (level == null) {
            return List.of();
        }
        if (START_VOTE_PARTICIPANTS.isEmpty()) {
            return onlineParticipants(level);
        }
        return level.players().stream()
            .filter(player -> START_VOTE_PARTICIPANTS.contains(player.getUUID()))
            .filter(LuauFestivalService::isParticipant)
            .toList();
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
            .filter(LuauFestivalService::isParticipant)
            .toList();
    }

    private static int voteCount(List<ServerPlayer> voters) {
        int count = 0;
        for (ServerPlayer voter : voters) {
            if (START_VOTES.contains(voter.getUUID())) {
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

    private static List<ServerPlayer> onlineSnapshotParticipants(ServerLevel level, Set<UUID> snapshot) {
        if (level == null || snapshot == null || snapshot.isEmpty()) {
            return List.of();
        }
        return level.players().stream()
            .filter(player -> snapshot.contains(player.getUUID()))
            .filter(LuauFestivalService::isParticipant)
            .toList();
    }

    private static void finishFestival(ServerLevel level) {
        List<ServerPlayer> participants = onlineParticipants(level);
        setSessionPhase(level, FestivalSessionPhase.ENDING);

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
        restoreNpcs(level);
        if (level != null) {
            FestivalService.endFestival(level, FESTIVAL_ID);
        }
        if (!participants.isEmpty()) {
            FestivalService.syncExitClock();
        }
    }

    // Social Town residents in Data/Characters, including Kent once the player has met him.
    private static final Set<String> TOWN_REGION_NPCS = Set.of(
        "abigail", "caroline", "clint", "demetrius", "willy", "elliott", "emily",
        "evelyn", "george", "gus", "haley", "harvey", "jas", "jodi", "alex", "kent",
        "leah", "lewis", "linus", "marnie", "maru", "pam", "penny", "pierre",
        "robin", "sam", "sebastian", "shane", "vincent"
    );

    public static void onGovernorTaste(ServerPlayer player, String eventId) {
        if (!mainEventActive || !(MAIN_EVENT_CUTSCENE_ID + "_" + mainEventReaction).equals(eventId)
            || !round.cast.contains(player.getUUID()) || !isParticipant(player)) return;
        if (boundSession == null) {
            if (FestivalService.isDebugActiveFestival(FESTIVAL_ID) && debugTasted.add(player.getUUID())) {
                var tasting = round.taste(round.cast.size());
                applyTasting(player, tasting.reaction(), tasting.changes());
            }
            return;
        }
        var due = player.getPersistentData().getCompound(TASTING_DUE);
        if (due.getInt("Year") == boundSession.year()) settleTasting(player, due);
        else if (boundSession.addRewardClaim(TASTE_RECEIPT, player.getUUID())) {
            // A resumed participant may have an older player save than the festival's cast snapshot.
            var tasting = round.taste(round.cast.size());
            applyTasting(player, tasting.reaction(), tasting.changes());
            changed(player.serverLevel());
        }
    }

    private static void settleTasting(ServerPlayer player, CompoundTag due) {
        var data = FestivalWorldData.get(player.serverLevel());
        var session = data.getSession(FESTIVAL_ID).filter(s -> s.year() == due.getInt("Year")).orElse(null);
        if (session == null || session.addRewardClaim(TASTE_RECEIPT, player.getUUID())) {
            var changes = java.util.Arrays.stream(due.getIntArray("Changes")).boxed().toList();
            applyTasting(player, due.getInt("Reaction"), changes);
            if (session != null) data.setDirty();
        }
        player.getPersistentData().remove(TASTING_DUE);
    }

    private static void applyTasting(ServerPlayer player, int reaction, List<Integer> changes) {
        var manager = NpcFriendshipDataManager.get(player.serverLevel());
        for (int delta : changes) {
            for (String npc : TOWN_REGION_NPCS) {
                if (manager.get(player.getUUID(), npc) != null) {
                    NpcInteractionService.applyScriptFriendship(player, npc, delta);
                }
            }
        }
        if (reaction == 4) {
            com.stardew.craft.player.HatShopAchievements.tastedBestLuauSoup(player);
            var achievement = player.server.getAdvancements().getAdvancement(SOUP_ACHIEVEMENT);
            if (achievement != null) player.getAdvancements().award(achievement, "taste");
        }
    }

    private static void clearFestivalState() {
        LAST_OUTSIDE_ENTRY.clear();
        LAST_INSIDE_ENTRY.clear();
        round = new LuauRound();
        boundSession = null;
        debugTasted.clear();
        offers.clear();
        CONFIRM_STATE.clearAll();
        mainEventActive = false;
        mainEventReaction = 2;

    }

    private static void bindVisit(ServerLevel level) {
        if (FestivalService.isDebugActiveFestival(FESTIVAL_ID)) return;
        var session = currentSession(level).orElse(null);
        if (session == boundSession) return;
        clearFestivalState();
        boundSession = session;
        if (session != null && session.luau() != null) {
            round = session.luau();
            mainEventActive = session.phase() == FestivalSessionPhase.MAIN_EVENT && !round.cast.isEmpty();
            if (mainEventActive) mainEventReaction = round.taste(round.cast.size()).reaction();
        }
    }

    private static void changed(ServerLevel level) {
        if (boundSession != null && !boundSession.unreadableLuau()) {
            boundSession.setLuau(round);
            FestivalWorldData.get(level).setDirty();
        }
    }

    private static void clearRuntimeState(ServerLevel level) {
        if (level != null) {
            for (ServerPlayer player : level.players()) {
                clearLuauClientStateIfNeeded(player);
            }
        }
        if (boundSession != null || mainEventActive || !offers.isEmpty()) clearFestivalState();
    }

    private static void clearLuauClientStateIfNeeded(ServerPlayer player) {
        if (player == null) {
            return;
        }
        boolean hadLuauState = player.getPersistentData().getBoolean(TAG_PARTICIPATING)
            || player.getPersistentData().getBoolean(TAG_MUSIC_SYNCED);
        if (!hadLuauState) {
            return;
        }
        player.getPersistentData().putBoolean(TAG_PARTICIPATING, false);
        if (player.getPersistentData().getBoolean(TAG_MUSIC_SYNCED)) {
            syncFestivalMusic(player, FestivalMusicStatePayload.RELEASE);
        }
        player.getPersistentData().putBoolean(TAG_MUSIC_SYNCED, false);
    }

    private static void syncParticipantMusic(ServerLevel level) {
        if (level == null || mainEventActive) {
            return;
        }
        for (ServerPlayer player : level.players()) {
            boolean shouldPlay = isParticipant(player);
            boolean alreadySynced = player.getPersistentData().getBoolean(TAG_MUSIC_SYNCED);
            if (shouldPlay && !alreadySynced) {
                player.getPersistentData().putBoolean(TAG_MUSIC_SYNCED, true);
                syncFestivalMusic(player, FestivalMusicStatePayload.EVENT2);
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

    private static void tickActors(ServerLevel level, boolean activeRequested) {
        if (activeRequested && !actors.isActorsActive()) {
            selectRoster(level);
        }
        actors.tick(level, activeRequested,!mainEventActive);
    }

    private static StardewNpcEntity spawnGovernor(ServerLevel level, FestivalNpcActorRuntime.Waypoint point) {
        StardewNpcEntity npc = ModEntities.STARDEW_NPC.get().create(level);
        if (npc == null) {
            return null;
        }
        npc.setNpcId("governor");
        npc.moveTo(point.position().x, point.position().y, point.position().z, point.yaw(), 0.0F);
        npc.setCustomNameVisible(false);
        NpcCentralMovementService.snapToSurface(level, npc);
        if (!level.addFreshEntity(npc)) {
            return null;
        }
        return npc;
    }

    private static boolean isActiveLuauDay() {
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

    private static Map<String, FestivalNpcActorRuntime.ActorDefinition> createActors(int layout) {
        // Original Set-Up layer and advancedMove loops for this year (LuauLayout); Leo only once he lives in town.
        List<FestivalNpcActorRuntime.ActorDefinition> definitions = new ArrayList<>();
        var governor = LuauLayout.governorSetUp(evenYear);
        definitions.add(actor("governor", point(governor.x(), governor.y(), governor.z(), governor.facing())));
        var routes = LuauLayout.routes(evenYear);
        for (var seat : LuauLayout.setUp(evenYear)) {
            if ("leo".equals(seat.npc()) && layout == 0) continue;
            if ("kent".equals(seat.npc()) && !kentAttends) continue;
            var start = seat.waypoint();
            var legs = routes.get(seat.npc());
            if (legs == null) {
                definitions.add(actor(seat.npc(), start));
                continue;
            }
            List<FestivalNpcActorRuntime.Waypoint> points = new ArrayList<>();
            points.add(start);
            for (var leg : legs) {
                var p = point(leg.x(), leg.y(), leg.z(), leg.facing());
                points.add(leg.pauseTicks() > 0 ? p.pauseFor(leg.pauseTicks()) : p);
            }
            definitions.add(route(seat.npc(), true, 0, points.toArray(FestivalNpcActorRuntime.Waypoint[]::new)));
        }
        return actorMap(definitions);
    }
}
