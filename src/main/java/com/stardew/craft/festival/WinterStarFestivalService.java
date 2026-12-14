package com.stardew.craft.festival;

import com.stardew.craft.port.PortItemStacks;
import com.stardew.craft.port.PortEntities;
import com.stardew.craft.server.ServerScopedState;
import com.stardew.craft.npc.NpcIds;
import com.stardew.craft.inventory.FarmBackpack;

import com.stardew.craft.core.ModDimensions;
import com.stardew.craft.network.payload.FestivalMusicStatePayload;
import com.stardew.craft.network.payload.OpenFestivalConfirmPayload;
import com.stardew.craft.network.payload.OpenObjectDialoguePayload;
import com.stardew.craft.network.payload.OpenWinterStarGiftPromptPayload;
import com.stardew.craft.network.payload.OpenWinterStarOverflowGiftPayload;
import com.stardew.craft.network.payload.OpenWinterStarRecipientThanksPayload;
import com.stardew.craft.network.payload.OpenWinterStarReturnGiftPayload;
import com.stardew.craft.entity.npc.StardewNpcEntity;
import com.stardew.craft.npc.runtime.NpcFriendshipDataManager;
import com.stardew.craft.npc.runtime.NpcInteractionService;
import com.stardew.craft.npc.runtime.NpcSpawnManager;
import com.stardew.craft.time.StardewTimeManager;
import com.stardew.craft.util.StardewDeterministicRandom;
import com.stardew.craft.warp.ModTeleport;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import com.stardew.craft.cutscene.server.ServerCutsceneTracker;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import com.stardew.craft.port.net.neoforged.neoforge.network.PacketDistributor;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

public final class WinterStarFestivalService {
    public static final String FESTIVAL_ID = "winter25";

    private static final String OVERLAY_ID = "Town-Christmas";
    private static final String TAG_PARTICIPATING = "stardewcraft_winter_star_participating";
    private static final String TAG_MUSIC_SYNCED = "stardewcraft_winter_star_music_synced";
    private static final String FLAG_GIFT_GIVEN_PREFIX = "winterStarGiftGiven";
    private static final String FLAG_GIFT_RECEIVED_PREFIX = "winterStarGiftReceived";
    // The pregen fence covers original entry tile (12,54); its east neighbour opens onto the square.
    private static final Vec3 SAFE_ENTRY_RETURN = new Vec3(-14.5D, 64.0D, -4.5D);
    private static final Vec3 AFTER_EXCHANGE = new Vec3(2.5D, 64.0D, 10.5D);
    private static final AABB ENTRY_EXIT_BOUNDS = inclusiveBox(
        new BlockPos(-57, 79, -57),
        new BlockPos(96, 63, 65)
    ).expandTowards(0.0D, -1.0D, 0.0D);
    private static final ActiveFestivalConfirmState CONFIRM_STATE = new ActiveFestivalConfirmState(WinterStarFestivalService::onPlayerConfirmed);
    private static final Set<UUID> EXIT_VOTES = CONFIRM_STATE.votes(OpenFestivalConfirmPayload.Action.EXIT);
    private static final Set<UUID> EXIT_VOTE_PARTICIPANTS = CONFIRM_STATE.voteParticipants(OpenFestivalConfirmPayload.Action.EXIT);
    private static final Map<UUID, Vec3> LAST_OUTSIDE_ENTRY = ServerScopedState.track("WinterStarFestivalService.LAST_OUTSIDE_ENTRY", new LinkedHashMap<>());
    private static final Map<UUID, Vec3> LAST_INSIDE_ENTRY = ServerScopedState.track("WinterStarFestivalService.LAST_INSIDE_ENTRY", new LinkedHashMap<>());
    private static final Map<UUID, Boolean> RETURN_GIFT_CUTSCENES = ServerScopedState.track("WinterStarFestivalService.RETURN_GIFT_CUTSCENES", new LinkedHashMap<>());
    private static final Set<UUID> RESUME_ON_LOGIN = ServerScopedState.track("WinterStarFestivalService.RESUME_ON_LOGIN", new java.util.LinkedHashSet<>());
    public static final String RETURN_GIFT_CUTSCENE_ID = "winter_star_secret_santa";
    // Data/Characters order is part of the per-player deterministic draw.
    private static final List<String> SECRET_FRIEND_CANDIDATES = List.of(
        "abigail", "caroline", "clint", "demetrius", "willy", "elliott", "emily",
        "evelyn", "george", "gus", "haley", "harvey", "jas", "jodi", "alex", "kent", "leah",
        "lewis", "linus", "marlon", "marnie", "maru", "pam", "penny", "pierre", "robin", "sam",
        "sebastian", "shane", "vincent", "leo"
    );

    private WinterStarFestivalService() {
    }

    public static void tick(ServerLevel level) {
        if (level == null) {
            return;
        }
        boolean activeDay = isActiveWinterStarDay();
        boolean debugActive = FestivalService.isDebugActiveFestival(FESTIVAL_ID);
        if (!activeDay && !debugActive && !WinterStarNpcService.isDebugRequested()) {
            clearRuntimeState(level);
            return;
        }
        syncParticipantMusic(level);
        if (activeDay || debugActive) {
            for (ServerPlayer player : level.players()) {
                tickPlayer(level, player);
            }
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
        clearSecretGiftProgress();
        for (ServerPlayer player : level.players()) {
            player.getPersistentData().putBoolean(TAG_PARTICIPATING, true);
            syncFestivalMusic(player, FestivalMusicStatePayload.CHRISTMAS_THEME);
            player.getPersistentData().putBoolean(TAG_MUSIC_SYNCED, true);
        }
        requestDebugNpcs(level);
    }

    public static void restoreDebugFestival(ServerLevel level) {
        FestivalService.clearDebugActiveFestival(FESTIVAL_ID);
        if (level != null) {
            for (ServerPlayer player : level.players()) {
                player.getPersistentData().remove(TAG_PARTICIPATING);
                clearClientStateIfNeeded(player);
            }
        }
        CONFIRM_STATE.clearAll();
        LAST_OUTSIDE_ENTRY.clear();
        LAST_INSIDE_ENTRY.clear();
        clearSecretGiftProgress();
        restoreNpcs(level);
    }

    public static void onMapOverlayApplied(ServerLevel level) {
        if (FestivalService.isDebugActiveFestival(FESTIVAL_ID) || WinterStarNpcService.isDebugRequested()) {
            WinterStarNpcService.tick(level, true);
        }
    }

    public static void tickNpcActors(ServerLevel level) {
        if (level == null) {
            return;
        }
        boolean overlayApplied = FestivalMapOverlayManager.isApplied(level, OVERLAY_ID);
        boolean debugActive = WinterStarNpcService.isDebugRequested() && overlayApplied;
        boolean venueActive = isActiveWinterStarDay()
            && overlayApplied
            && (FestivalService.isActiveFestivalEntryOpen(level, FESTIVAL_ID) || hasCurrentSessionParticipant(level));
        WinterStarNpcService.tick(level, debugActive || venueActive);
    }

    public static void requestDebugNpcs(ServerLevel level) {
        WinterStarNpcService.requestDebugStart(level);
    }

    public static void restoreNpcs(ServerLevel level) {
        WinterStarNpcService.restore(level);
    }

    public static boolean controlsNpc(String npcId) {
        return WinterStarNpcService.controlsNpc(npcId);
    }

    public static boolean isParticipant(ServerPlayer player) {
        return FestivalService.isVenueParticipant(player, FESTIVAL_ID, TAG_PARTICIPATING);
    }

    public static void onPlayerLogin(ServerPlayer player) {
        if (player == null) {
            return;
        }
        restoreLegacyAwards(player);
        var existing = isParticipant(player) ? prepareExchange(player) : currentRecord(player);
        if (existing != null && existing.contains("Gift")
                && (!existing.getBoolean("SceneFinished") || !existing.getBoolean("Received"))) {
            RESUME_ON_LOGIN.add(player.getUUID());
        }
        if (isParticipant(player) || (FestivalService.isDebugActiveFestival(FESTIVAL_ID)
            && player.level().dimension() == ModDimensions.STARDEW_VALLEY)) {
            player.getPersistentData().putBoolean(TAG_PARTICIPATING, true);
            syncFestivalMusic(player, FestivalMusicStatePayload.CHRISTMAS_THEME);
            player.getPersistentData().putBoolean(TAG_MUSIC_SYNCED, true);
        } else {
            player.getPersistentData().remove(TAG_PARTICIPATING);
            clearClientStateIfNeeded(player);
        }
    }

    public static void onPlayerLogout(ServerPlayer player) {
        if (player == null) {
            return;
        }
        CONFIRM_STATE.clearPlayer(player.getUUID());
        LAST_OUTSIDE_ENTRY.remove(player.getUUID());
        LAST_INSIDE_ENTRY.remove(player.getUUID());
        RETURN_GIFT_CUTSCENES.remove(player.getUUID());
        RESUME_ON_LOGIN.remove(player.getUUID());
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
            }
            return;
        }
        if (action == OpenFestivalConfirmPayload.Action.EXIT && isParticipant(player)) {
            if (confirmed) {
                castExitVote(player);
            } else {
                EXIT_VOTES.remove(player.getUUID());
            }
        }
    }

    public static String resolveDialogueKey(ServerPlayer player, String npcId) {
        if (player == null || !isParticipant(player) || !WinterStarNpcService.containsActor(npcId)) {
            return null;
        }
        String id = NpcIds.canonical(npcId);
        int year = year();
        var relationship = NpcFriendshipDataManager.get(player.serverLevel()).get(player.getUUID(), id);
        if (relationship != null && relationship.isMarried()) {
            String spouseKey = FestivalDialogueService.resolveDialogueKey(FESTIVAL_ID, id + "_spouse", year);
            if (spouseKey != null) return spouseKey;
        }
        return FestivalDialogueService.resolveDialogueKey(FESTIVAL_ID, id, year);
    }

    public static boolean tryPromptSecretGift(ServerPlayer player, StardewNpcEntity npc, String npcId) {
        return tryPromptSecretGift(player, npc, npcId, () -> {});
    }

    public static boolean tryPromptSecretGift(ServerPlayer player, StardewNpcEntity npc, String npcId, Runnable onOpened) {
        if (player == null || npc == null || npcId == null || !isInteractionEnabled(player)) {
            return false;
        }
        if (tryDeliverPendingReturnGift(player)) {
            onOpened.run();
            return true;
        }
        if (!canPromptSecretGift(player, npcId)) {
            return false;
        }
        com.stardew.craft.npc.data.NpcCapabilityProfile profile =
            com.stardew.craft.npc.data.NpcDataRegistry.capabilities().get(npcId.toLowerCase(java.util.Locale.ROOT));
        boolean female = profile != null && profile.gender() == com.stardew.craft.npc.data.NpcCapabilityProfile.GENDER_FEMALE;
        npc.facePlayerTemporarily(player, 60, () -> {
            PacketDistributor.sendToPlayer(player,
                new OpenWinterStarGiftPromptPayload(npcId, npc.getDisplayName().getString(), female));
            onOpened.run();
        });
        return true;
    }

    /** Read-only form of the secret-recipient prompt check. */
    public static boolean canPromptSecretGift(
            ServerPlayer player,
            String npcId
    ) {
        return player != null
                && npcId != null
                && isInteractionEnabled(player)
                && !hasSecretGiftCompleted(player)
                && npcId.equalsIgnoreCase(getSecretFriendId(player))
                && !isDivorced(player, npcId);
    }

    /** Utility.highlightSantaObjects accepts only trashable, giftable Data/Objects items. */
    public static boolean isEligibleSecretGift(ItemStack stack) {
        return com.stardew.craft.data.VanillaObjectCatalog.resolve(stack) != null
            && com.stardew.craft.inventory.InventoryTrashPolicy.canTrash(stack)
            && NpcInteractionService.canBeGivenAsGift(stack);
    }

    public static void handleSelectedSecretGift(ServerPlayer player, String npcId, int slot) {
        if (player == null || npcId == null || slot < 0 || slot >= FarmBackpack.capacity(player)
            || !canPromptSecretGift(player, npcId)) {
            return;
        }
        StardewNpcEntity recipient = NpcSpawnManager.getTrackedNpc(player.serverLevel(), npcId);
        ItemStack selected = player.getInventory().getItem(slot);
        Component itemName = selected.getHoverName().copy();
        if (recipient == null || !PortEntities.canInteractWithEntity(player, recipient, 1)) return;
        CompoundTag exchange = prepareExchange(player);
        ItemStack returnGift = createReturnGift(player, year(), exchange.getString("Giver"));
        if (returnGift.isEmpty()) return;
        boolean validGift = isEligibleSecretGift(selected);
        if (!validGift || (!debugExchange()
            && !NpcInteractionService.applyWinterStarSecretGift(player, recipient, npcId, selected))) {
            PacketDistributor.sendToPlayer(player,
                new OpenObjectDialoguePayload(Component.translatable("stardewcraft.festival.winter_star.invalid_gift")));
            return;
        }
        if (debugExchange()) {
            player.serverLevel().playSound(null, player.blockPosition(),
                com.stardew.craft.sound.ModSounds.GIVE_GIFT.get(),
                net.minecraft.sounds.SoundSource.PLAYERS, 1.0F, 1.0F);
        }

        exchange.put("Gift", com.stardew.craft.port.PortItemStacks.save(returnGift, player.level().registryAccess()));
        if (!debugExchange()) {
            addPersistentFlag(player, giftGivenFlag());
        }
        PacketDistributor.sendToPlayer(player, new OpenWinterStarRecipientThanksPayload(npcId, itemName));
    }

    public static void advanceReturnGift(ServerPlayer player) {
        if (player == null || !isInteractionEnabled(player)) return;
        if (RETURN_GIFT_CUTSCENES.getOrDefault(player.getUUID(), false)) {
            var record = currentRecord(player);
            if (record != null) finishOrShowOverflow(player, record);
        } else {
            tryDeliverPendingReturnGift(player);
        }
    }

    /** A confirmed scene end and a disconnected viewer have different recovery paths. */
    public static boolean onCutsceneCompleted(ServerPlayer player, String eventId) {
        if (player == null || !RETURN_GIFT_CUTSCENE_ID.equals(eventId)) return false;
        if (RETURN_GIFT_CUTSCENES.remove(player.getUUID()) == null) return true;
        var record = currentRecord(player);
        if (record != null && record.contains("Gift")) {
            record.putBoolean("SceneFinished", true);
            if (isParticipant(player)) {
                LAST_INSIDE_ENTRY.put(player.getUUID(), AFTER_EXCHANGE);
                moveToLastInsideEntry(player.serverLevel(), player, 0F, 0F);
            }
            finishOrShowOverflow(player, record);
        }
        return true;
    }

    public static boolean canFinishReturnGift(ServerPlayer player, String eventId) {
        if (!RETURN_GIFT_CUTSCENE_ID.equals(eventId)) return true;
        var record = currentRecord(player);
        return RETURN_GIFT_CUTSCENES.getOrDefault(player.getUUID(), false) && record != null && record.getBoolean("Received");
    }

    public static void onViewerWithdrawn(ServerPlayer player, String eventId) {
        if (RETURN_GIFT_CUTSCENE_ID.equals(eventId)) RETURN_GIFT_CUTSCENES.remove(player.getUUID());
    }

    public static void claimReturnGiftDuringCutscene(ServerPlayer player) {
        if (player == null || !RETURN_GIFT_CUTSCENES.containsKey(player.getUUID())) return;
        var record = currentRecord(player);
        if (record != null && record.contains("Gift")) {
            RETURN_GIFT_CUTSCENES.put(player.getUUID(), true);
            finishOrShowOverflow(player, record);
        }
    }

    public static boolean tryOpenPierreFestivalShop(ServerPlayer player) {
        return ActiveFestivalShop.WINTER_STAR.open(player);
    }

    public static boolean isMainEventActive() {
        return false;
    }

    /** Letters and the Skills page consult the current year's eligible residents when opened. */
    public static String getReminderRecipientId(ServerPlayer player) {
        return player == null ? "" : draw(player, year(), "");
    }

    public static String getSecretFriendId(ServerPlayer player) {
        if (player == null) return "";
        var record = currentRecord(player);
        if (record != null && record.contains("Recipient")) return record.getString("Recipient");
        return getReminderRecipientId(player);
    }

    public static String getGiftGiverId(ServerPlayer player) {
        if (player == null) return "";
        var record = currentRecord(player);
        if (record != null && record.contains("Giver")) return record.getString("Giver");
        return draw(player, year(), getSecretFriendId(player));
    }

    private static String draw(ServerPlayer player, int giftYear, String excluded) {
        long multiplayerId = player.getUUID().getMostSignificantBits() ^ player.getUUID().getLeastSignificantBits();
        return draw(player.server.overworld().getSeed(), giftYear, multiplayerId,
            com.stardew.craft.gingerisland.LeoMainlandArrival.hasMovedIn(player.serverLevel()), excluded,
            id -> !excluded.isEmpty() && isDivorced(player, id));
    }

    private static boolean isDivorced(ServerPlayer player, String npcId) {
        var relationship = NpcFriendshipDataManager.get(player.serverLevel()).get(player.getUUID(), npcId);
        return relationship != null && relationship.isDivorced();
    }

    static String draw(long seed, int year, long playerId, boolean leoMoved, String excluded) {
        return draw(seed, year, playerId, leoMoved, excluded, id -> false);
    }

    private static String draw(long seed, int year, long playerId, boolean leoMoved, String excluded,
                               java.util.function.Predicate<String> ineligible) {
        var random = StardewDeterministicRandom.createFromDoubles(seed / 2L, year, playerId, 0, 0);
        var candidates = new ArrayList<>(SECRET_FRIEND_CANDIDATES);
        if (!leoMoved) candidates.remove("leo");
        candidates.remove(excluded);
        candidates.removeIf(ineligible);
        // GetRandomNpc tests existence and sociability after each draw.
        while (!candidates.isEmpty()) {
            String selected = candidates.remove(random.nextInt(candidates.size()));
            if (!selected.equals("marlon") && !(selected.equals("kent") && year == 1)) return selected;
        }
        return excluded;
    }

    public static Component getSecretFriendDisplayName(ServerPlayer player) {
        String npcId = getSecretFriendId(player);
        return npcId.isBlank()
            ? Component.literal("???")
            : Component.translatable("entity.stardewcraft.npc." + npcId);
    }

    public static String debugStatus(ServerLevel level) {
        return "Feast of the Winter Star: overlay=" + OVERLAY_ID
            + ", overlayApplied=" + (level != null && FestivalMapOverlayManager.isApplied(level, OVERLAY_ID))
            + ", debug=" + FestivalService.isDebugActiveFestival(FESTIVAL_ID)
            + ", actors=" + WinterStarNpcService.debugStatus(level)
            + ", entryExit=" + ENTRY_EXIT_BOUNDS
            + ", shopZone=" + WinterStarNpcService.counter(year());
    }

    private static void tickPlayer(ServerLevel level, ServerPlayer player) {
        if (player == null || player.isSpectator() || player.level().dimension() != ModDimensions.STARDEW_VALLEY) {
            return;
        }
        boolean inside = ENTRY_EXIT_BOUNDS.contains(player.position());
        if (inside) {
            LAST_INSIDE_ENTRY.put(player.getUUID(), player.position());
        } else {
            LAST_OUTSIDE_ENTRY.put(player.getUUID(), player.position());
        }

        if (isParticipant(player)) {
            if (!inside) {
                CONFIRM_STATE.prompt(player, OpenFestivalConfirmPayload.Action.EXIT);
                moveToLastInsideEntry(level, player);
            }
            return;
        }
        if (!inside) {
            return;
        }
        if (!FestivalService.isActiveFestivalEntryOpen(level, FESTIVAL_ID)) {
            String key = FestivalService.isActiveFestivalEntryClosedForToday(level, FESTIVAL_ID)
                ? "message.stardewcraft.festival.ended"
                : "message.stardewcraft.festival.winter_star.setup";
            com.stardew.craft.network.payload.HudHintPayload.send(player, key);
            moveToLastOutsideEntry(level, player);
            return;
        }
        CONFIRM_STATE.prompt(player, OpenFestivalConfirmPayload.Action.ENTER);
        moveToLastOutsideEntry(level, player);
    }

    private static void enterFestival(ServerPlayer player) {
        if (player == null || player.level().dimension() != ModDimensions.STARDEW_VALLEY
            || FestivalService.openActiveFestival(player, FESTIVAL_ID).isEmpty()) {
            return;
        }
        player.getPersistentData().putBoolean(TAG_PARTICIPATING, true);
        prepareExchange(player);
        syncFestivalMusic(player, FestivalMusicStatePayload.CHRISTMAS_THEME);
        player.getPersistentData().putBoolean(TAG_MUSIC_SYNCED, true);
        LAST_INSIDE_ENTRY.put(player.getUUID(), SAFE_ENTRY_RETURN);
        moveToLastInsideEntry(player.serverLevel(), player, -90F, 0F);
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
        List<ServerPlayer> voters = onlineVoteParticipants(level);
        int voteCount = (int) voters.stream().filter(player -> EXIT_VOTES.contains(player.getUUID())).count();
        if (voters.isEmpty()) {
            CONFIRM_STATE.clearVote(OpenFestivalConfirmPayload.Action.EXIT);
            return;
        }
        if (voteCount >= voters.size()) {
            finishFestival(level);
        }
    }

    private static void finishFestival(ServerLevel level) {
        if (level == null) {
            return;
        }
        List<ServerPlayer> participants = onlineParticipants(level);
        if (!participants.isEmpty()) {
            FestivalService.applyExitTime(level, FESTIVAL_ID);
        }
        for (ServerPlayer participant : participants) {
            currentSession(level).ifPresent(session -> ServerCutsceneTracker.withdrawFestivalViewer(participant, session));
            participant.getPersistentData().remove(TAG_PARTICIPATING);
            clearClientStateIfNeeded(participant);
            FestivalHomecoming.sendHome(participant, FESTIVAL_ID);
        }
        CONFIRM_STATE.clearAll();
        LAST_OUTSIDE_ENTRY.clear();
        LAST_INSIDE_ENTRY.clear();
        clearSecretGiftProgress();
        restoreNpcs(level);
        FestivalService.endFestival(level, FESTIVAL_ID);
        if (!participants.isEmpty()) {
            FestivalService.syncExitClock();
        }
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
        moveToLastInsideEntry(level, player, player.getYRot(), player.getXRot());
    }

    private static void moveToLastInsideEntry(ServerLevel level, ServerPlayer player, float yaw, float pitch) {
        Vec3 target = LAST_INSIDE_ENTRY.get(player.getUUID());
        if (target == null || !ENTRY_EXIT_BOUNDS.contains(target)) {
            target = FestivalBoundaryReturn.pushInside(ENTRY_EXIT_BOUNDS, player.position());
        }
        Vec3 fallback = SAFE_ENTRY_RETURN;
        Vec3 safeTarget = FestivalBoundaryReturn.findSafeInside(player, ENTRY_EXIT_BOUNDS, target, fallback);
        if (safeTarget != null) {
            target = safeTarget;
        }
        ModTeleport.to(player, level, target.x, target.y, target.z, yaw, pitch);
        player.setDeltaMovement(Vec3.ZERO);
        player.fallDistance = 0.0F;
        LAST_INSIDE_ENTRY.put(player.getUUID(), target);
    }

    private static void syncParticipantMusic(ServerLevel level) {
        for (ServerPlayer player : level.players()) {
            if (isParticipant(player)) {
                if (!player.getPersistentData().getBoolean(TAG_MUSIC_SYNCED)) {
                    syncFestivalMusic(player, FestivalMusicStatePayload.CHRISTMAS_THEME);
                    player.getPersistentData().putBoolean(TAG_MUSIC_SYNCED, true);
                }
            } else {
                clearClientStateIfNeeded(player);
            }
        }
    }

    private static void clearClientStateIfNeeded(ServerPlayer player) {
        if (player.getPersistentData().getBoolean(TAG_MUSIC_SYNCED)) {
            syncFestivalMusic(player, FestivalMusicStatePayload.RELEASE);
        }
        player.getPersistentData().remove(TAG_MUSIC_SYNCED);
    }

    private static void syncFestivalMusic(ServerPlayer player, String track) {
        PacketDistributor.sendToPlayer(player, new FestivalMusicStatePayload(track));
    }

    private static void clearRuntimeState(ServerLevel level) {
        for (ServerPlayer player : level.players()) {
            player.getPersistentData().remove(TAG_PARTICIPATING);
            clearClientStateIfNeeded(player);
        }
        CONFIRM_STATE.clearAll();
        LAST_OUTSIDE_ENTRY.clear();
        LAST_INSIDE_ENTRY.clear();
        clearSecretGiftProgress();
        if (WinterStarNpcService.isActorsActive() || WinterStarNpcService.isDebugRequested()) {
            WinterStarNpcService.restore(level);
        }
    }

    private static void clearSecretGiftProgress() {
        WinterStarExchange.clearDebug();
        RETURN_GIFT_CUTSCENES.clear();
    }

    private static int year() { return StardewTimeManager.get().getCurrentYear(); }

    private static boolean debugExchange() {
        return FestivalService.isDebugActiveFestival(FESTIVAL_ID);
    }

    private static CompoundTag currentRecord(ServerPlayer player) {
        return WinterStarExchange.record(player, year(), false, debugExchange());
    }

    private static CompoundTag prepareExchange(ServerPlayer player) {
        var record = WinterStarExchange.record(player, year(), true, debugExchange());
        if (!record.contains("Recipient")) {
            var years = WinterStarExchange.years(player, true, debugExchange());
            for (String key : List.copyOf(years.getAllKeys())) {
                var old = years.getCompound(key);
                if (old != record && (!old.contains("Gift") || old.getBoolean("Received"))) years.remove(key);
            }
            assignPair(player, record, year());
        }
        return record;
    }

    private static void assignPair(ServerPlayer player, CompoundTag record, int giftYear) {
        String recipient = draw(player, giftYear, "");
        record.putInt("Year", giftYear);
        record.putString("Recipient", recipient);
        record.putString("Giver", draw(player, giftYear, recipient));
    }

    // Old versions saved the year of the offer and receipt, but kept the actual gift only in memory.
    private static void restoreLegacyAwards(ServerPlayer player) {
        var data = com.stardew.craft.player.PlayerDataManager.getPlayerData(player);
        for (String flag : data.getMailFlags()) {
            if (!flag.startsWith(FLAG_GIFT_GIVEN_PREFIX)) continue;
            int giftYear;
            try {
                giftYear = Integer.parseInt(flag.substring(FLAG_GIFT_GIVEN_PREFIX.length()));
            } catch (NumberFormatException ignored) {
                continue;
            }
            if (giftYear < 1 || giftYear > year() || data.hasMailFlag(FLAG_GIFT_RECEIVED_PREFIX + giftYear)) continue;
            var record = WinterStarExchange.record(player, giftYear, true, false);
            if (record.contains("Gift") || record.getBoolean("Received")) continue;
            if (!record.contains("Giver")) assignPair(player, record, giftYear);
            var gift = createReturnGift(player, giftYear, record.getString("Giver"));
            if (!gift.isEmpty()) record.put("Gift", com.stardew.craft.port.PortItemStacks.save(gift, player.level().registryAccess()));
        }
    }

    private static boolean tryDeliverPendingReturnGift(ServerPlayer player) {
        if (!hasSecretGiftCompleted(player)) return false;
        var record = prepareExchange(player);
        if (record.getBoolean("SceneFinished")) {
            if (record.getBoolean("Received")) return false;
            finishOrShowOverflow(player, record);
            return true;
        }
        ItemStack pending = WinterStarExchange.gift(player, record);
        if (pending.isEmpty()) return false;
        if (RETURN_GIFT_CUTSCENES.containsKey(player.getUUID()) || ServerCutsceneTracker.isActive(player.getUUID())) return true;
        String giver = record.getString("Giver");
        PacketDistributor.sendToPlayer(player, new OpenWinterStarReturnGiftPayload(
            giver, returnGiftDialogueKey(player, giver, false), returnGiftDialogueKey(player, giver, true),
            BuiltInRegistries.ITEM.getKey(pending.getItem()).toString(), pending.getCount()));
        RETURN_GIFT_CUTSCENES.put(player.getUUID(), false);
        ActiveFestivalHandlers.startCutsceneOrRecover(player, RETURN_GIFT_CUTSCENE_ID);
        return true;
    }

    private static void finishOrShowOverflow(ServerPlayer player, CompoundTag record) {
        if (record.getBoolean("Received") || (player.containerMenu.getCarried().isEmpty() && deliver(player, record, year()))) {
            PacketDistributor.sendToPlayer(player, new OpenWinterStarOverflowGiftPayload("", 0));
        } else {
            var remaining = record.contains("Remaining")
                ? PortItemStacks.parseOptional(player.level().registryAccess(), record.getCompound("Remaining"))
                : WinterStarExchange.gift(player, record);
            if (!remaining.isEmpty()) PacketDistributor.sendToPlayer(player, new OpenWinterStarOverflowGiftPayload(
                BuiltInRegistries.ITEM.getKey(remaining.getItem()).toString(), remaining.getCount()));
        }
    }

    private static boolean deliver(ServerPlayer player, CompoundTag record, int giftYear) {
        if (!WinterStarExchange.deliver(player, record)) return false;
        if (!debugExchange()) addPersistentFlag(player, FLAG_GIFT_RECEIVED_PREFIX + giftYear);
        return true;
    }

    /** Reconnects resume the visitor's scene. After closure only earned inventory is delivered. */
    static void recoverExchange(ServerPlayer player) {
        var all = WinterStarExchange.years(player, false, false);
        boolean resume = RESUME_ON_LOGIN.contains(player.getUUID());
        if (all == null && !resume) return;
        if (ServerCutsceneTracker.isActive(player.getUUID()) || player.containerMenu != player.inventoryMenu
                || !player.containerMenu.getCarried().isEmpty()) return;
        var venue = player.server.getLevel(ModDimensions.STARDEW_VALLEY);
        boolean stillAttending = currentSession(venue).map(session -> session.hasActiveParticipant(player.getUUID())).orElse(false);
        if (stillAttending && player.serverLevel() != venue) return;
        RESUME_ON_LOGIN.remove(player.getUUID());
        boolean inVenue = isInteractionEnabled(player);
        if (resume && inVenue) {
            prepareExchange(player);
            tryDeliverPendingReturnGift(player);
        }
        if (all == null) return;
        for (String key : List.copyOf(all.getAllKeys())) {
            var record = all.getCompound(key);
            if (!record.contains("Gift") || record.getBoolean("Received")) continue;
            int giftYear = record.getInt("Year");
            if (giftYear == year() && stillAttending) continue;
            if (WinterStarExchange.deliver(player, record)) {
                record.putBoolean("SceneFinished", true);
            if (isParticipant(player)) {
                LAST_INSIDE_ENTRY.put(player.getUUID(), AFTER_EXCHANGE);
                moveToLastInsideEntry(player.serverLevel(), player, 0F, 0F);
            }
                addPersistentFlag(player, FLAG_GIFT_RECEIVED_PREFIX + giftYear);
            }
        }
    }

    private static ItemStack createReturnGift(ServerPlayer player, int giftYear, String giver) {
        // In both winter25 scripts the giver starts at tile 29, walks one tile east,
        // then one west before addSecretSantaItem. The MC actor stays at their table.
        int giverX = 29;
        long saveId = player.server.overworld().getSeed();
        StardewDeterministicRandom random = StardewDeterministicRandom.createFromDoubles(
            saveId / 2L, giftYear, 25, 3, giverX);

        List<GiftSpec> gifts;
        switch (giver) {
            case "clint" -> gifts = List.of(
                new GiftSpec("iridium_bar", 1),
                new GiftSpec("gold_bar", 5),
                new GiftSpec(List.of("geode", "frozen_geode", "magma_geode").get(random.nextInt(3)), 5));
            case "willy" -> gifts = List.of(
                new GiftSpec("warp_totem_beach", 25),
                new GiftSpec("dressed_spinner", 1),
                new GiftSpec("magnet", 1));
            case "evelyn" -> gifts = List.of(new GiftSpec("cookie", 1));
            case "marnie" -> gifts = List.of(new GiftSpec("egg_white", 12));
            case "robin" -> gifts = List.of(
                new GiftSpec("wood_normal", 99),
                new GiftSpec("stone", 50),
                new GiftSpec("wood_hard", 25));
            case "jas", "vincent", "leo" -> gifts = List.of(
                new GiftSpec("clay", 1),
                new GiftSpec("ancient_doll", 1),
                new GiftSpec("rainbow_shell", 1),
                new GiftSpec(List.of("geode", "frozen_geode", "magma_geode").get(random.nextInt(3)), 1));
            default -> gifts = List.of(
                new GiftSpec("pumpkin_pie", 1), new GiftSpec("poppyseed_muffin", 1),
                new GiftSpec("blackberry_cobbler", 1), new GiftSpec("glow_ring", 1),
                new GiftSpec("deluxe_speed_gro", 10), new GiftSpec("purple_mushroom", 1),
                new GiftSpec("nautilus_shell", 1), new GiftSpec("wine", 1),
                new GiftSpec("beer", 1), new GiftSpec("tea_set", 1),
                new GiftSpec("pink_cake", 1), new GiftSpec("ruby", 1),
                new GiftSpec("emerald", 1), new GiftSpec("jade", 1));
        }
        GiftSpec selected = gifts.get(random.nextInt(gifts.size()));
        Item item = BuiltInRegistries.ITEM.get(new ResourceLocation("stardewcraft", selected.itemId()));
        return item == null || item == Items.AIR ? ItemStack.EMPTY : new ItemStack(item, selected.count());
    }

    private static String returnGiftDialogueKey(ServerPlayer player, String giver, boolean after) {
        com.google.gson.JsonObject dialogue = com.stardew.craft.npc.data.NpcDataRegistry.dialogues().get(giver);
        String customField = after ? "WinterStar_GiveGift_After" : "WinterStar_GiveGift_Before";
        var relationship = NpcFriendshipDataManager.get(player.serverLevel()).get(player.getUUID(), giver);
        if (dialogue != null && dialogue.has("entries")) dialogue = dialogue.getAsJsonObject("entries");
        if (relationship != null && (relationship.isRoommate() || relationship.isMarried())) {
            String field = customField + (relationship.isRoommate() ? "_Roommate" : "_Spouse");
            if (dialogue != null && dialogue.has(field)) customField = field;
        }
        if (dialogue != null && dialogue.has(customField) && dialogue.get(customField).isJsonPrimitive()) {
            return dialogue.get(customField).getAsString();
        }
        com.stardew.craft.npc.data.NpcCapabilityProfile profile =
            com.stardew.craft.npc.data.NpcDataRegistry.capabilities().get(giver);
        boolean child = profile != null && profile.age() == com.stardew.craft.npc.data.NpcCapabilityProfile.AGE_CHILD;
        if (child) return after ? "stardewcraft.festival.winter_star.giver.child_after" : "stardewcraft.festival.winter_star.giver.child_before";
        boolean rude = profile != null && profile.manners() == com.stardew.craft.npc.data.NpcCapabilityProfile.MANNERS_RUDE;
        if (rude) return after ? "stardewcraft.festival.winter_star.giver.rude_after" : "stardewcraft.festival.winter_star.giver.rude_before";
        return after ? "stardewcraft.festival.winter_star.giver.default_after" : "stardewcraft.festival.winter_star.giver.default_before";
    }

    private record GiftSpec(String itemId, int count) {
    }

    private static List<ServerPlayer> onlineParticipants(ServerLevel level) {
        return level == null ? List.of() : level.players().stream().filter(WinterStarFestivalService::isParticipant).toList();
    }

    private static List<ServerPlayer> onlineVoteParticipants(ServerLevel level) {
        if (level == null) {
            return List.of();
        }
        return level.players().stream().filter(player -> EXIT_VOTE_PARTICIPANTS.contains(player.getUUID())).toList();
    }

    private static boolean isActiveWinterStarDay() {
        StardewTimeManager time = StardewTimeManager.get();
        return FestivalService.getActiveFestivalForDate(time.getCurrentDay(), time.getCurrentSeason())
            .filter(definition -> FESTIVAL_ID.equalsIgnoreCase(definition.id()))
            .isPresent();
    }

    public static boolean isFormalFestivalDay() {
        return isActiveWinterStarDay();
    }

    private static boolean isInteractionEnabled(ServerPlayer player) {
        return isParticipant(player)
            && (isActiveWinterStarDay() || FestivalService.isDebugActiveFestival(FESTIVAL_ID));
    }

    private static boolean hasSecretGiftCompleted(ServerPlayer player) {
        if (player == null) {
            return false;
        }
        var record = currentRecord(player);
        return (record != null && (record.contains("Gift") || record.getBoolean("Received")))
            || (!debugExchange() && isActiveWinterStarDay()
                && com.stardew.craft.player.PlayerDataManager.getPlayerData(player).hasMailFlag(giftGivenFlag()));
    }

    private static void addPersistentFlag(ServerPlayer player, String flag) {
        com.stardew.craft.player.PlayerStardewData data =
            com.stardew.craft.player.PlayerDataManager.getPlayerData(player);
        if (data.hasMailFlag(flag)) {
            return;
        }
        data.addMailFlag(flag);
        com.stardew.craft.player.PlayerDataEventHandler.syncPlayerData(player, data);
    }

    private static String giftGivenFlag() {
        return FLAG_GIFT_GIVEN_PREFIX + StardewTimeManager.get().getCurrentYear();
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
