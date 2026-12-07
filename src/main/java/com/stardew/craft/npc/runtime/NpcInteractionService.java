package com.stardew.craft.npc.runtime;

import com.stardew.craft.port.PortItemData;
import com.stardew.craft.shop.IceCreamCounter;
import com.stardew.craft.festival.desert.DesertFestivalVendorService;
import com.stardew.craft.shop.BlacksmithService;
import com.stardew.craft.shop.ClinicService;
import com.stardew.craft.shop.GuntherService;
import com.stardew.craft.shop.MarlonService;
import com.stardew.craft.shop.MarnieService;
import com.stardew.craft.shop.PierreService;
import com.stardew.craft.shop.RobinService;
import com.stardew.craft.shop.SaloonService;
import com.stardew.craft.shop.SandyService;
import com.stardew.craft.shop.WillyService;
import com.stardew.craft.shop.ShopInteractionBindings;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.stardew.craft.item.quality.QualityHelper;
import com.stardew.craft.item.trinket.StardewTrinketItem;
import com.stardew.craft.gingerisland.BirdieTrades;
import com.stardew.craft.emote.EmoteCatalog;
import com.stardew.craft.emote.EmoteType;
import com.stardew.craft.entity.npc.StardewNpcEntity;
import com.stardew.craft.book.BookPowerEffects;
import com.stardew.craft.api.v1.item.StardewItemDataApi;
import com.stardew.craft.core.ModTags;
import com.stardew.craft.npc.data.NpcCapabilityProfile;
import com.stardew.craft.npc.data.NpcDialoguePart;
import com.stardew.craft.npc.data.NpcActivityCatalog;
import com.stardew.craft.npc.data.NpcDataRegistry;
import com.stardew.craft.npc.data.NpcScheduleDialogueSource;
import com.stardew.craft.npc.data.NpcSocialRules;
import com.stardew.craft.network.payload.EmoteBroadcastPayload;
import com.stardew.craft.network.payload.OpenNpcDialogueScreenPayload;
import com.stardew.craft.network.payload.SyncNpcFriendshipStatusPayload;
import com.stardew.craft.player.PlayerDataManager;
import com.stardew.craft.player.PlayerStardewDataAPI;
import com.stardew.craft.time.StardewTimeManager;
import com.stardew.craft.weather.WeatherManager;
import com.stardew.craft.api.v1.npc.StardewNpcGifts;
import com.stardew.craft.item.ModItems;
import com.stardew.craft.network.payload.OpenObjectDialoguePayload;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import com.stardew.craft.port.net.neoforged.neoforge.network.PacketDistributor;

import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

@SuppressWarnings("null")
public final class NpcInteractionService {
    /** Friendship points per heart level (Stardew Valley canonical value). */
    static final int POINTS_PER_HEART = 250;
    /** Number of days per season. */
    static final int DAYS_PER_SEASON = 28;
    /** Number of seasons per year. */
    static final int SEASONS_PER_YEAR = 4;
    /** Total days per year (4 seasons × 28 days). */
    static final int DAYS_PER_YEAR = SEASONS_PER_YEAR * DAYS_PER_SEASON;

    private static final String[] WEEKDAY_SHORT = {"Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun"};
    private static final String STARDROP_TEA_ID = "stardewcraft:stardrop_tea";
    private static final String GOLDEN_PUMPKIN_ID = "stardewcraft:golden_pumpkin";
    private static final String MAGIC_ROCK_CANDY_ID = "stardewcraft:magic_rock_candy";
    private static final String VANILLA_OBJECTS_RESOURCE = "data/stardewcraft/npc/vanilla/data/objects.json";
    private static final Set<String> NON_GIFTABLE_TYPE_KEYS = Set.of(
        "stardewcraft.type.tool",
        "stardewcraft.type.weapon",
        "stardewcraft.type.weapon.sword",
        "stardewcraft.type.weapon.dagger",
        "stardewcraft.type.weapon.club",
        "stardewcraft.type.weapon.slingshot",
        "stardewcraft.type.ring",
        "stardewcraft.type.boots",
        "stardewcraft.type.furniture",
        "stardewcraft.type.special_furniture",
        "stardewcraft.type.furniture_painting",
        "stardewcraft.type.utility",
        "stardewcraft.type.scarecrow",
        "stardewcraft.type.special"
    );
    private static final Map<UUID, String> ACTIVE_DIALOGUE_NPC_BY_PLAYER = new HashMap<>();
    private static final Map<String, Integer> ACTIVE_DIALOGUE_LOCK_COUNTS = new HashMap<>();
    private record DialogueBinding(net.minecraft.resources.ResourceKey<Level> dimension,UUID actor) {}
    private static final Map<UUID,DialogueBinding> DIALOGUE_BINDINGS=new HashMap<>();

    /** Reading a dialogue has no arbitrary deadline; invalid actor/player contexts do. */
    public static void tickDialogueSessions(net.minecraft.server.MinecraftServer server) {
        if(server.getTickCount()%20!=0) return;
        for(var entry:java.util.List.copyOf(DIALOGUE_BINDINGS.entrySet())) {
            var player=server.getPlayerList().getPlayer(entry.getKey());
            var binding=entry.getValue();
            boolean invalid=player==null || !player.isAlive() || !player.level().dimension().equals(binding.dimension());
            if(!invalid && binding.actor()!=null) {
                var actor=player.serverLevel().getEntity(binding.actor());
                invalid=actor==null || actor.isRemoved() || !actor.isAlive() || player.distanceToSqr(actor)>64;
            }
            if(invalid) endDialogueSession(entry.getKey(),null);
        }
        for (var player : server.getPlayerList().getPlayers()) {
            if (!ACTIVE_DIALOGUE_NPC_BY_PLAYER.containsKey(player.getUUID())) {
                NpcGiftReturns.openPending(player);
                com.stardew.craft.item.cosmetic.EmilyClothingGift.openPending(player);
            }
        }
    }
    private static volatile Map<String, Boolean> vanillaObjectGiftabilityByName;

    private NpcInteractionService() {
    }

    /**
     * Mirrors the mutation pipeline's visible outcome without opening UI,
     * consuming held items, or advancing friendship/quest state.
     */
    public static InteractionHintProbe probeInteractionHint(
            ServerPlayer player,
            StardewNpcEntity npc
    ) {
        if (player == null || npc == null
                || npc.getNpcId() == null || npc.getNpcId().isBlank() || npc.isSleepingOnSchedule()) {
            return InteractionHintProbe.NONE;
        }
        String npcId = npc.getNpcId().trim().toLowerCase(Locale.ROOT);
        if (player.getMainHandItem().is(com.stardew.craft.item.ModItems.MOVIE_TICKET.get())) {
            return new InteractionHintProbe(com.stardew.craft.communitycenter.CinemaInvitations.canInvite(player, npcId)
                    ? InteractionHintKind.GIFT : InteractionHintKind.TALK, false);
        }
        var friendship = NpcFriendshipDataManager.get(player.serverLevel()).get(player.getUUID(), npcId);
        int dayKey = currentDayKey();
        boolean talkedToday = friendship != null && friendship.lastTalkDayKey() == dayKey;
        var activeFestival =
                com.stardew.craft.festival.ActiveFestivalHandlers
                        .getParticipating(player).orElse(null);
        if (activeFestival != null) {
            boolean secretGift =
                    com.stardew.craft.festival.WinterStarFestivalService
                            .FESTIVAL_ID.equalsIgnoreCase(
                                    activeFestival.festivalId())
                    && com.stardew.craft.festival.WinterStarFestivalService
                            .canPromptSecretGift(player, npcId);
            return secretGift
                    ? new InteractionHintProbe(
                            InteractionHintKind.GIFT, false)
                    : new InteractionHintProbe(
                            InteractionHintKind.TALK, talkedToday);
        }

        ItemStack held = player.getMainHandItem();
        if (held.is(com.stardew.craft.item.ModItems.PIERRES_MISSING_STOCKLIST.get())) {
            boolean accepting = "pierre".equals(npcId) && !com.stardew.craft.shop.PierreStocklist.returned(player);
            return new InteractionHintProbe(accepting ? InteractionHintKind.GIFT : InteractionHintKind.TALK, false);
        }

        if ("gil".equals(npcId)) {
            return com.stardew.craft.shop.GilService.canReach(player)
                    ? new InteractionHintProbe(InteractionHintKind.TALK, false) : InteractionHintProbe.NONE;
        }
        if ("henchman".equals(npcId)) {
            boolean gift =
                    com.stardew.craft.world.HenchmanService
                            .canOfferVoidMayonnaise(player, held);
            return new InteractionHintProbe(
                    gift ? InteractionHintKind.GIFT
                            : InteractionHintKind.TALK,
                    !gift && talkedToday);
        }
        if (com.stardew.craft.casino.CasinoAccessService.BOUNCER_NPC_ID.equals(npcId)) {
            return new InteractionHintProbe(InteractionHintKind.TALK,
                    com.stardew.craft.casino.CasinoAccessService.isBouncerConversationDone(player));
        }
        if ("joja_cashier".equals(npcId)
                || "morris".equals(npcId)
                || com.stardew.craft.casino.CasinoContentService
                        .MR_QI_NPC_ID.equals(npcId)
                || com.stardew.craft.casino.CasinoContentService
                        .STATUE_VENDOR_NPC_ID.equals(npcId)) {
            return new InteractionHintProbe(
                    InteractionHintKind.TALK, talkedToday);
        }

        if ("willy".equals(npcId)
                && com.stardew.craft.festival.desert.DesertFestivalWillyFishingService
                        .canCompleteFishingReport(player, npcId)) {
            return new InteractionHintProbe(InteractionHintKind.TALK, false);
        }
        if (DesertFestivalVendorService.shouldUseVendorDialogue(player, npcId)) {
            return new InteractionHintProbe(
                    InteractionHintKind.TALK, talkedToday);
        }

        if (!held.isEmpty()
                && (com.stardew.craft.specialorder.SpecialOrderManager
                            .canDeliverToNpc(player, npcId, held)
                    || findMatchingDeliveryQuest(player, npcId, held)
                            != null)) {
            return new InteractionHintProbe(
                    InteractionHintKind.GIFT, false);
        }

        if (isShopInteractionContext(player, npcId, npc)) {
            return new InteractionHintProbe(
                    InteractionHintKind.TALK, talkedToday);
        }

        if (!NpcSocialRules.canSocialize(npcId, player)) {
            return InteractionHintProbe.NONE;
        }

        if (!held.isEmpty()
                && NpcSocialRules.canReceiveGifts(npcId, player)
                && canOfferGift(player, npcId, held)) {
            return new InteractionHintProbe(
                    InteractionHintKind.GIFT, false);
        }

        return new InteractionHintProbe(
                InteractionHintKind.TALK,
                talkedToday && !hasPendingConversation(player, npc, npcId, friendship, dayKey));
    }

    private static boolean hasPendingConversation(
            ServerPlayer player, StardewNpcEntity npc, String npcId,
            NpcFriendshipDataManager.FriendshipState friendship, int dayKey
    ) {
        var topics = NpcDialogueEventData.get(player.server);
        if (topics.hasQueuedDialogue(player.getUUID(), npcId)) return true;
        if (!friendship.isDivorced() && !resolveScheduleDialogue(player, player.serverLevel(), npc, npcId).isBlank()) {
            return true;
        }
        if (friendship.isMarried()) {
            String homeLine = MarriedHomeDialogue.peek(player, npc, npcId, friendship, dialogueSheet(player, npcId));
            if (homeLine != null) return !homeLine.isBlank();
        }
        return friendship.hasDeferredDailyDialogue(dayKey)
                || pendingLeoDepartureDialogue(player, npcId, topics, dayKey) != null;
    }

    private static boolean isShopInteractionContext(
            ServerPlayer player,
            String npcId,
            StardewNpcEntity npc
    ) {
        return DesertFestivalVendorService.shouldUseVendorDialogue(player, npcId)
                || ShopInteractionBindings.canOpenNpc(player, npcId)
                || regularCounter(player, npcId, npc) != null;
    }

    @FunctionalInterface
    private interface CounterInteraction {
        InteractionResult open(ServerPlayer player, StardewNpcEntity npc);
    }

    /** Each counter supplies its customer area, duty condition and service menu to both the hint and right click. */
    private static CounterInteraction regularCounter(ServerPlayer player, String npcId, StardewNpcEntity npc) {
        if (IceCreamCounter.canServe(player, npc)) return IceCreamCounter::open;
        return switch (npcId) {
            case "clint" -> BlacksmithService.isPlayerAtCounter(player) ? BlacksmithService::handleBlacksmithInteraction : null;
            case "harvey" -> ClinicService.isPlayerAtCounter(player) ? ClinicService::handleClinicInteraction : null;
            case "gus" -> SaloonService.canServeAtCounter(player, npc) ? SaloonService::handleSaloonInteraction : null;
            case "pierre" -> PierreService.isPlayerAtCounter(player) ? PierreService::handlePierreInteraction : null;
            case "marnie" -> MarnieService.isPlayerAtCounter(player) && MarnieService.tendingCounter(npc)
                    ? MarnieService::handleMarnieInteraction : null;
            case "willy" -> WillyService.isPlayerAtCounter(player) ? WillyService::handleWillyInteraction : null;
            case "gunther" -> GuntherService.isPlayerAtCounter(player) ? GuntherService::handleGuntherInteraction : null;
            case "marlon" -> MarlonService.isPlayerAtCounter(player) || MarlonService.isPlayerAtDesertFestivalBooth(player)
                    ? MarlonService::handleMarlonInteraction : null;
            case "robin" -> RobinService.isPlayerAtCounter(player) ? RobinService::handleCarpenterInteraction : null;
            case "sandy" -> {
                if (!SandyService.isPlayerAtCounter(player)) yield null;
                if (player.getMainHandItem().isEmpty()) {
                    String queued = NpcDialogueEventData.get(player.server).peekQueuedDialogue(player.getUUID(), npcId);
                    if ("event.sandy_oasis_welcome.visit_again".equals(queued)
                            || com.stardew.craft.casino.CasinoAccessService.SANDY_MEMBERSHIP_LINE.equals(queued)) yield null;
                }
                var duty = NpcRuntimeDataManager.get(player.serverLevel()).states().get(npcId);
                yield duty == null || "sandy_oasis_counter".equals(duty.namedPointId())
                        ? SandyService::handleSandyInteraction : null;
            }
            default -> null;
        };
    }

    public enum InteractionHintKind {
        GIFT,
        TALK
    }

    public record InteractionHintProbe(
            InteractionHintKind kind,
            boolean done
    ) {
        private static final InteractionHintProbe NONE =
                new InteractionHintProbe(null, false);

        public boolean visible() {
            return kind != null;
        }
    }

    public static boolean isInNpcDialogue(ServerPlayer player) {
        return ACTIVE_DIALOGUE_NPC_BY_PLAYER.containsKey(player.getUUID());
    }

    public static boolean isDialogueMovementLocked(String npcId) {
        if (npcId == null || npcId.isBlank()) {
            return false;
        }
        return ACTIVE_DIALOGUE_LOCK_COUNTS.getOrDefault(npcId.trim().toLowerCase(Locale.ROOT), 0) > 0;
    }

    public static void handleDialogueClosed(ServerPlayer player, String npcId) {
        if (player == null) {
            return;
        }
        if (npcId != null && npcId.equals(ACTIVE_DIALOGUE_NPC_BY_PLAYER.get(player.getUUID()))) {
            BirdieTrades.closed(player, npcId);
        }
        endDialogueSession(player.getUUID(), npcId);
    }

    public static void onPlayerLogout(ServerPlayer player) {
        if (player == null) {
            return;
        }
        endDialogueSession(player.getUUID(), null);
    }

    public static void onServerStopped() {
        ACTIVE_DIALOGUE_NPC_BY_PLAYER.keySet().forEach(BirdieTrades::cancel);
        NpcQuestionAuthority.clear();
        ACTIVE_DIALOGUE_NPC_BY_PLAYER.clear();
        ACTIVE_DIALOGUE_LOCK_COUNTS.clear();
        DIALOGUE_BINDINGS.clear();
    }

    public static void cancelNpcSessions(String npcId) {
        for(var entry:java.util.List.copyOf(ACTIVE_DIALOGUE_NPC_BY_PLAYER.entrySet()))
            if(entry.getValue().equals(npcId)) endDialogueSession(entry.getKey(),npcId);
    }

    private static void beginDialogueSession(ServerPlayer player, String npcId) {
        if (player == null || npcId == null || npcId.isBlank()) {
            return;
        }

        UUID playerId = player.getUUID();
        String normalizedNpcId = npcId.trim().toLowerCase(Locale.ROOT);
        String previousNpcId = ACTIVE_DIALOGUE_NPC_BY_PLAYER.get(playerId);
        if (normalizedNpcId.equals(previousNpcId)) {
            return;
        }

        endDialogueSession(playerId, previousNpcId);
        ACTIVE_DIALOGUE_NPC_BY_PLAYER.put(playerId, normalizedNpcId);
        var actor=NpcSpawnManager.getTrackedNpc(player.serverLevel(),normalizedNpcId);
        DIALOGUE_BINDINGS.put(playerId,new DialogueBinding(player.level().dimension(),actor==null?null:actor.getUUID()));
        ACTIVE_DIALOGUE_LOCK_COUNTS.merge(normalizedNpcId, 1, Integer::sum);
    }

    private static void endDialogueSession(UUID playerId, String expectedNpcId) {
        if (playerId == null) {
            return;
        }

        String activeNpcId = ACTIVE_DIALOGUE_NPC_BY_PLAYER.get(playerId);
        if (activeNpcId == null) {
            return;
        }

        if (expectedNpcId != null && !expectedNpcId.isBlank()) {
            String normalizedExpectedNpcId = expectedNpcId.trim().toLowerCase(Locale.ROOT);
            if (!normalizedExpectedNpcId.equals(activeNpcId)) {
                return;
            }
        }

        if ("pierre".equals(activeNpcId)) com.stardew.craft.shop.PierreStocklist.finishDialogue(playerId);
        BirdieTrades.cancel(playerId);
        NpcQuestionAuthority.close(playerId);
        ACTIVE_DIALOGUE_NPC_BY_PLAYER.remove(playerId);
        DIALOGUE_BINDINGS.remove(playerId);
        ACTIVE_DIALOGUE_LOCK_COUNTS.computeIfPresent(activeNpcId, (key, count) -> count <= 1 ? null : count - 1);
    }

    private static InteractionResult interactAtFestival(ServerPlayer serverPlayer, StardewNpcEntity npc,
                                                        String npcId, com.stardew.craft.festival.ActiveFestivalHandler activeFestival) {
        if (activeFestival.blocksNpcInteractionDuringMainEvent()) return InteractionResult.SUCCESS;
        if (npcId.equals("pierre") && activeFestival.tryOpenPierreFestivalShop(serverPlayer)) return InteractionResult.SUCCESS;
        if ("governor".equals(npcId) && "summer11".equals(activeFestival.festivalId())) {
            com.stardew.craft.festival.LuauFestivalService.greetGovernor(serverPlayer, npc);
            return InteractionResult.SUCCESS;
        }
        var dayContext = currentDayContext(serverPlayer.serverLevel());
        var friendshipManager = NpcFriendshipDataManager.get(serverPlayer.serverLevel());
        var state = friendshipManager.getOrCreate(serverPlayer.getUUID(), npcId);
        if (isLewis(npcId) && activeFestival.tryStartMainEvent(serverPlayer)) {
            return InteractionResult.SUCCESS;
        }
        if ("spring13".equalsIgnoreCase(activeFestival.festivalId())
            && tryHandleEggFestivalDialogue(serverPlayer, npc, npcId, state, dayContext, friendshipManager)) {
            return InteractionResult.SUCCESS;
        }
        if ("spring24".equalsIgnoreCase(activeFestival.festivalId())) {
            if (com.stardew.craft.festival.FlowerDanceService.canAskNpcToDance(npcId)
                && com.stardew.craft.festival.FlowerDanceService.hasFestivalDialogueSeen(serverPlayer, npcId)
                && com.stardew.craft.festival.FlowerDanceService.isNpcDancePartnerTaken(serverPlayer, npcId)) {
                sendDialoguePacket(serverPlayer, npcId, flowerDanceNpcDialogueKey(npcId, "flowerdance_taken"), state.points());
                return InteractionResult.SUCCESS;
            }
            if (com.stardew.craft.festival.FlowerDanceService.tryOpenNpcDanceInvite(serverPlayer, npcId)) {
                return InteractionResult.SUCCESS;
            }
            if (tryHandleFlowerDanceDialogue(serverPlayer, npc, npcId, state, dayContext, friendshipManager)) {
                return InteractionResult.SUCCESS;
            }
        }
        if ("summer11".equalsIgnoreCase(activeFestival.festivalId())
            && tryHandleLuauDialogue(serverPlayer, npc, npcId, state, dayContext, friendshipManager)) {
            return InteractionResult.SUCCESS;
        }
        if ("summer28".equalsIgnoreCase(activeFestival.festivalId())
            && tryHandleMoonlightJelliesDialogue(serverPlayer, npc, npcId, state, dayContext, friendshipManager)) {
            return InteractionResult.SUCCESS;
        }
        if ("fall16".equalsIgnoreCase(activeFestival.festivalId())
            && tryHandleFairDialogue(serverPlayer, npc, npcId, state, dayContext, friendshipManager)) {
            return InteractionResult.SUCCESS;
        }
        if ("fall27".equalsIgnoreCase(activeFestival.festivalId())
            && tryHandleSpiritEveDialogue(serverPlayer, npc, npcId, state, dayContext, friendshipManager)) {
            return InteractionResult.SUCCESS;
        }
        if ("winter8".equalsIgnoreCase(activeFestival.festivalId())
            && tryHandleFestivalOfIceDialogue(serverPlayer, npc, npcId, state, dayContext, friendshipManager)) {
            return InteractionResult.SUCCESS;
        }
        if ("winter25".equalsIgnoreCase(activeFestival.festivalId())
            && tryHandleWinterStarDialogue(serverPlayer, npc, npcId, state, dayContext, friendshipManager)) {
            return InteractionResult.SUCCESS;
        }
        return InteractionResult.SUCCESS;
    }

    public static InteractionResult onInteract(net.minecraft.world.entity.player.Player player,
                                               StardewNpcEntity npc,
                                               InteractionHand hand) {
        if (!(player instanceof ServerPlayer serverPlayer)) {
            return InteractionResult.PASS;
        }
        Level level = serverPlayer.level();
        if (!(level instanceof ServerLevel serverLevel)) {
            return InteractionResult.PASS;
        }

        String npcId = npc.getNpcId() == null ? "" : npc.getNpcId().trim().toLowerCase(Locale.ROOT);
        if (npcId.isBlank()) {
            return InteractionResult.PASS;
        }
        if (npc.isSleepingOnSchedule()) {
            PacketDistributor.sendToPlayersTrackingEntity(npc, new EmoteBroadcastPayload(npc.getId(), EmoteCatalog.SLEEP_FRAME));
            return InteractionResult.CONSUME;
        }
        if (com.stardew.craft.communitycenter.CinemaInvitations.offer(serverPlayer, npc, npcId, hand))
            return InteractionResult.SUCCESS;
        var festival = com.stardew.craft.festival.ActiveFestivalHandlers.getParticipating(serverPlayer).orElse(null);
        if (festival != null) return interactAtFestival(serverPlayer, npc, npcId, festival);

        InteractionResult addonResult = com.stardew.craft.api.v1.npc.StardewNpcInteractions
                .dispatch(serverPlayer, npc, hand);
        if (addonResult != InteractionResult.PASS) {
            return addonResult;
        }
        var stocklist = serverPlayer.getItemInHand(hand);
        if (stocklist.is(com.stardew.craft.item.ModItems.PIERRES_MISSING_STOCKLIST.get())) {
            if ("pierre".equals(npcId) && com.stardew.craft.shop.PierreStocklist.deliver(serverPlayer, stocklist)) {
                serverPlayer.playNotifySound(com.stardew.craft.sound.ModSounds.GIVE_GIFT.get(),
                        net.minecraft.sounds.SoundSource.PLAYERS, 1F, 1F);
                var friendship = NpcFriendshipDataManager.get(serverLevel).getOrCreate(serverPlayer.getUUID(), npcId);
                sendDialoguePacket(serverPlayer, npcId, "stardewcraft.stocklist.returned", friendship.points());
            } else {
                com.stardew.craft.network.ObjectDialogueService.show(serverPlayer, "stardewcraft.stocklist.puzzled", npc.getName());
            }
            return InteractionResult.SUCCESS;
        }
        if ("gil".equals(npcId)) return com.stardew.craft.shop.GilService.interact(serverPlayer);
        // Joja-line NPCs: 不进入通用好感/打招呼流程。
        if ("joja_cashier".equals(npcId)) {
            return com.stardew.craft.shop.JojaMartService.handleJojaInteraction(serverPlayer, npc);
        }
        // Morris — 对话 + 入会 + CD form 流程，全在 MorrisService 内部。
        if ("morris".equals(npcId)) {
            return com.stardew.craft.joja.MorrisService.handle(serverPlayer, npc);
        }
        if (com.stardew.craft.casino.CasinoAccessService.BOUNCER_NPC_ID.equals(npcId)) {
            return com.stardew.craft.casino.CasinoAccessService.interactBouncer(
                    serverPlayer, npc, hand);
        }
        if (com.stardew.craft.casino.CasinoContentService.MR_QI_NPC_ID.equals(npcId)) {
            return com.stardew.craft.casino.CasinoContentService.interactMrQi(serverPlayer, npc);
        }
        if (com.stardew.craft.casino.CasinoContentService.STATUE_VENDOR_NPC_ID.equals(npcId)) {
            return com.stardew.craft.casino.CasinoContentService.interactStatueVendor(serverPlayer, npc);
        }
        ItemStack held = serverPlayer.getItemInHand(hand);
        if ("henchman".equals(npcId)) {
            return com.stardew.craft.world.HenchmanService.handleInteraction(serverPlayer, npc, hand);
        }

        DayContext dayContext = currentDayContext(serverLevel);

        NpcFriendshipDataManager friendshipManager = NpcFriendshipDataManager.get(serverLevel);
        boolean knownKrobus = "krobus".equals(npcId) && friendshipManager.get(serverPlayer.getUUID(), npcId) != null;
        NpcFriendshipDataManager.FriendshipState state = friendshipManager.getOrCreate(serverPlayer.getUUID(), npcId);
        state.normalizeGiftWeek(dayContext.weekKey());
        if (serverPlayer.getPersistentData().contains("SlingshotHit_" + npcId)
                && serverPlayer.getPersistentData().getInt("SlingshotHit_" + npcId) == currentDayKey()) {
            serverPlayer.getPersistentData().remove("SlingshotHit_" + npcId);
            String reaction = resolveDialogueTextByKey(dialogueSheet(serverPlayer, npcId), "HitBySlingshot", currentDayKey());
            if (reaction == null || reaction.isBlank()) reaction = "message.stardewcraft.slingshot.npc_hit_"
                    + serverPlayer.getRandom().nextInt(2);
            sendDialoguePacket(serverPlayer, npcId, reaction, state.points());
            return InteractionResult.SUCCESS;
        }


        if (com.stardew.craft.festival.desert.DesertFestivalWillyFishingService.tryCompleteFishingReport(serverPlayer, npc, npcId)) {
            return InteractionResult.SUCCESS;
        }

        // ═══════════════════════════════════════════════════════════════
        // SDV parity: QUEST DELIVERY 最高优先级 —
        // 玩家拿着正好匹配「已接受的交付任务」的物品 + 右键 target NPC，
        // 直接弹出 "确定要把 X 交给 Y 来完成 Z 吗？" 对话框，
        // **优先于** 店铺柜台 / 送礼流程。不符合则走下面的正常逻辑。
        // ═══════════════════════════════════════════════════════════════
        boolean returnedLostItem = switch (npcId) {
            case "lewis" -> returnLostItem(serverPlayer, npc, npcId, held, "102", ModItems.LUCKY_PURPLE_SHORTS.get());
            case "linus" -> returnLostItem(serverPlayer, npc, npcId, held, "107", ModItems.BLACKBERRY_BASKET.get());
            case "robin" -> returnLostItem(serverPlayer, npc, npcId, held, "100", ModItems.LOST_AXE.get());
            default -> false;
        };
        if (returnedLostItem) {
            return InteractionResult.SUCCESS;
        }
        if (!held.isEmpty()) {
            if (BirdieTrades.offer(serverPlayer, npc, hand, state.points())) return InteractionResult.SUCCESS;
            var specialOrderDelivery = com.stardew.craft.specialorder.SpecialOrderManager.recordNpcDelivery(serverPlayer, npcId, held);
            if (specialOrderDelivery.delivered()) {
                faceForConversation(npc, serverPlayer, () -> {
                    if (!specialOrderDelivery.messageKey().isBlank()) {
                        sendDialoguePacket(serverPlayer, npcId, specialOrderDelivery.messageKey(), 0, false);
                    }
                });
                return InteractionResult.SUCCESS;
            }
            com.stardew.craft.quest.StardewQuest matchingQuest =
                findMatchingDeliveryQuest(serverPlayer, npcId, held);
            if (matchingQuest != null) {
                faceForConversation(npc, serverPlayer, () -> {
                    String questTitleJson;
                    try {
                        questTitleJson = net.minecraft.network.chat.Component.Serializer.toJson(
                            matchingQuest.getTitleComponent());
                    } catch (Exception e) {
                        questTitleJson = "\"" + matchingQuest.getTitleComponent().getString() + "\"";
                    }
                    PacketDistributor.sendToPlayer(serverPlayer,
                        new com.stardew.craft.network.payload.OpenQuestDeliveryConfirmPayload(
                            npcId,
                            matchingQuest.getId(),
                            held.getDescriptionId(),
                            npc.getDisplayName().getString(),
                            questTitleJson
                        ));
                });
                return InteractionResult.SUCCESS;
            }
        }

        if (knownKrobus
                && com.stardew.craft.shop.ShadowShopService.tryHandleDarkTalisman(serverPlayer, npc)) {
            return InteractionResult.SUCCESS;
        }

        // Quest deliveries take precedence. A customer at a staffed counter gets service before gifting.
        if (DesertFestivalVendorService.openVendorShop(serverPlayer, DesertFestivalVendorService.vendorSlotFor(npcId))
                || ShopInteractionBindings.tryOpenNpc(serverPlayer, npcId)) {
            com.stardew.craft.quest.StardewQuestEvents.fireNpcSocialized(serverPlayer, npcId);
            return InteractionResult.SUCCESS;
        }
        CounterInteraction counter = regularCounter(serverPlayer, npcId, npc);
        if (counter != null) {
            com.stardew.craft.quest.StardewQuestEvents.fireNpcSocialized(serverPlayer, npcId);
            return counter.open(serverPlayer, npc);
        }
        // Wizard tower hub: intercept wizard NPC for quest/teleport dialogue
        if (npcId.equals("wizard")) {
            if (com.stardew.craft.interior.WizardQuestHandler.handleWizardInteraction(serverPlayer)) {
                return InteractionResult.SUCCESS;
            }
        }

        if (!NpcSocialRules.canSocialize(npcId, serverPlayer)) {
            return InteractionResult.SUCCESS;
        }

        boolean hasGiftableHeld =
                NpcSocialRules.canReceiveGifts(npcId, serverPlayer)
                        && canOfferGift(serverPlayer, npcId, held);
        com.stardew.craft.api.v1.npc.StardewNpcGifts.Confirmation giftConfirmation =
                com.stardew.craft.api.v1.npc.StardewNpcGifts.Confirmation
                        .REQUIRE_CONFIRMATION;
        if (hasGiftableHeld) {
            ResourceLocation publicNpcId =
                    com.stardew.craft.api.v1.npc.StardewNpcInteractions
                            .normalizeNpcId(npcId);
            if (publicNpcId != null) {
                giftConfirmation =
                        com.stardew.craft.api.v1.internal.npc.StardewNpcGiftRegistry
                                .confirmation(
                                        new com.stardew.craft.api.v1.npc.StardewNpcGifts
                                                .OfferContext(
                                                serverPlayer,
                                                npc,
                                                publicNpcId,
                                                hand,
                                                held));
                if (giftConfirmation
                        == com.stardew.craft.api.v1.npc.StardewNpcGifts
                                .Confirmation.SKIP_GIFT) {
                    hasGiftableHeld = false;
                }
            }
        }

        // ═══════════════════════════════════════════════════════════════
        // SDV parity: HEART EVENT CHECK — before gifts/dialogue, check
        // if this NPC has a pending interact_npc cutscene event.
        // If so, trigger it instead of opening normal dialogue.
        // ═══════════════════════════════════════════════════════════════
        {
            String pendingEvent = com.stardew.craft.cutscene.server.ServerPreconditionEvaluator
                    .findPendingNpcEvent(serverPlayer, npcId);
            boolean deferKrobusEventUntilAfterTalk = npcId.equals("krobus")
                    && !hasGiftableHeld
                    && state.lastTalkDayKey() != dayContext.dayKey();
            if (pendingEvent != null && !deferKrobusEventUntilAfterTalk) {
                com.stardew.craft.cutscene.server.ServerCutsceneTracker.startEvent(serverPlayer, pendingEvent);
                return InteractionResult.SUCCESS;
            }
        }

        // Gift flow: if player is holding an item, ask for confirmation before gifting
        // SDV parity: you CAN gift Dwarf without understanding, but friendship won't increase
        // and the response dialogue will be garbled (handled in receiveGift / response)
        if (hasGiftableHeld) {
            if ((!held.is(ModItems.BOUQUET.get()) && !held.is(ModItems.WILTED_BOUQUET.get()) && !isProposalPendant(held, npcId) && firstGreenRainGiftRefusal(serverPlayer, npc))
                    || giftConfirmation == com.stardew.craft.api.v1.npc.StardewNpcGifts
                            .Confirmation.GIVE_IMMEDIATELY) {
                handleConfirmedGift(serverPlayer, npcId);
                return InteractionResult.SUCCESS;
            }
            // NPC smoothly turns to face the player, then opens gift confirm screen
            String npcDisplayName = net.minecraft.network.chat.Component.Serializer.toJson(npc.getName());
            String itemDisplayNameJson = serializeGiftItemDisplayName(held, serverLevel);
            faceForConversation(npc, serverPlayer, () -> {
                PacketDistributor.sendToPlayer(serverPlayer,
                    new com.stardew.craft.network.payload.OpenGiftConfirmPayload(npcId, itemDisplayNameJson, npcDisplayName));
            });
            return InteractionResult.SUCCESS;
        }

        if (state.takeWipedGreeting()) {
            var key = resolveDialogueTextByKey(dialogueSheet(serverPlayer, npcId), "WipedMemory", dayContext.dayKey());
            if (key == null) key = "stardewcraft.family.memory.greeting";
            var dialogueEvents = NpcDialogueEventData.get(serverPlayer.server);
            dialogueEvents.replaceCurrentDialogue(serverPlayer.getUUID(), npcId, null);
            var part = key.equals("stardewcraft.family.memory.greeting") ? new NpcDialoguePart(key, 0, 2) : NpcDialoguePart.parse(key);
            if (part != null && part.next() != null)
                dialogueEvents.queueDialogue(serverPlayer.getUUID(), npcId, part.next().reference());
            grantDailyConversationPoints(npcId, state, dayContext, serverPlayer);
            friendshipManager.setDirty();
            syncFriendshipStatus(serverPlayer, npcId, state, dayContext);
            sendDialoguePacket(serverPlayer, npcId, part == null ? key : part.reference(), state.points());
            return InteractionResult.SUCCESS;
        }
        var farmerData = PlayerDataManager.getPlayerData(serverPlayer);
        if (state.isMarried() && state.points() >= 3125 && !farmerData.hasMailFlag(SpouseStardropParcel.RECEIPT)) {
            String line = resolveDialogueTextByKey(dialogueSheet(serverPlayer, npcId), "SpouseStardrop", dayContext.dayKey());
            String giftLine = line == null ? "stardewcraft.family.spouse_stardrop" : line;
            if (SpouseStardropParcel.consume(serverPlayer)) {
                sendDialoguePacket(serverPlayer, npcId, giftLine, state.points());
                return InteractionResult.SUCCESS;
            }
        }

        if (WornShortsReaction.applies(serverPlayer, npc)) {
            if (state.lastTalkDayKey() != dayContext.dayKey()) {
                // NPC.checkAction grants the ordinary first greeting before suppressing its dialogue box.
                grantDailyConversationPoints(npcId, state, dayContext, serverPlayer);
                NpcFriendshipRewardService.applyEligibleRewards(serverPlayer, npcId, state.points());
                friendshipManager.setDirty();
                syncFriendshipStatus(serverPlayer, npcId, state, dayContext);
            }
            WornShortsReaction.interact(npc, serverPlayer);
            return InteractionResult.SUCCESS;
        }

        String scheduleDialogue = state.isDivorced() ? "" : resolveScheduleDialogue(serverPlayer, serverLevel, npc, npcId);
        boolean talkedToday = state.lastTalkDayKey() == dayContext.dayKey();
        boolean vendorGreeting = !talkedToday && com.stardew.craft.festival.desert.DesertFestivalVendorService
                .shouldUseVendorDialogue(serverPlayer, npcId);
        var topics = NpcDialogueEventData.get(serverPlayer.server);
        if (!vendorGreeting && tryGroupDatingReaction(serverPlayer, npc, state, dayContext, topics)) {
            return InteractionResult.SUCCESS;
        }
        if (!vendorGreeting && state.isDating() && state.weddingDay() == 0
                && tryDatingReaction(serverPlayer, npc, state, dayContext, topics)) {
            return InteractionResult.SUCCESS;
        }
        String queuedDialogue = vendorGreeting ? "" : topics.takeQueuedDialogue(serverPlayer.getUUID(), npcId);
        if (!vendorGreeting && queuedDialogue.isEmpty() && scheduleDialogue.isBlank() && state.isMarried()) {
            String homeLine = MarriedHomeDialogue.next(serverPlayer,npc,npcId,state,dialogueSheet(serverPlayer,npcId));
            if (homeLine != null) {
                if (homeLine.isEmpty()) {
                    if (SpouseAffection.interact(serverPlayer,npc,npcId,state,dayContext.dayKey()))
                        syncFriendshipStatus(serverPlayer,npcId,state,dayContext);
                } else {
                    grantConversationFriendship(npcId,state,dayContext,homeLine,serverPlayer);
                    friendshipManager.setDirty();
                    syncFriendshipStatus(serverPlayer,npcId,state,dayContext);
                    NpcFriendshipRewardService.applyEligibleRewards(serverPlayer,npcId,state.points());
                    com.stardew.craft.quest.StardewQuestEvents.fireNpcSocialized(serverPlayer,npcId);
                    int points = state.points();
                    faceForConversation(npc,serverPlayer,() -> sendDialoguePacket(serverPlayer,npcId,homeLine,points));
                }
                return InteractionResult.SUCCESS;
            }
        }
        boolean dailyDialogueDue = state.hasDeferredDailyDialogue(dayContext.dayKey())
                && scheduleDialogue.isBlank() && queuedDialogue.isBlank();
        if (talkedToday && !dailyDialogueDue) {
            if (!queuedDialogue.isBlank()) {
                syncFriendshipStatus(serverPlayer, npcId, state, dayContext);
                com.stardew.craft.quest.StardewQuestEvents.fireNpcSocialized(serverPlayer, npcId);
                faceForConversation(npc, serverPlayer,
                        () -> sendDialoguePacket(serverPlayer, npcId, queuedDialogue, state.points()));
                return InteractionResult.SUCCESS;
            }
            if (scheduleDialogue.isBlank() && state.isMarried()
                    && SpouseAffection.interact(serverPlayer,npc,npcId,state,dayContext.dayKey())) {
                syncFriendshipStatus(serverPlayer,npcId,state,dayContext);
                return InteractionResult.SUCCESS;
            }
            String leoReply = pendingLeoDepartureDialogue(serverPlayer, npcId, topics, dayContext.dayKey());
            if (leoReply != null) {
                topics.markConsumed(serverPlayer.getUUID(), npcId, "LeoDeparture");
                sendDialoguePacket(serverPlayer, npcId, leoReply, state.points());
                return InteractionResult.SUCCESS;
            }
            if (npcId.equals("dwarf")
                    && !hasGiftableHeld
                    && com.stardew.craft.shop.DwarfService.canUnderstandDwarves(serverPlayer)) {
                InteractionResult dwarfResult = com.stardew.craft.shop.DwarfService.handleDwarfInteraction(serverPlayer, npc);
                if (dwarfResult == InteractionResult.SUCCESS) {
                    return InteractionResult.SUCCESS;
                }
            }
            syncFriendshipStatus(serverPlayer, npcId, state, dayContext);
            // 当天已对话过不再加好感，但仍要触发任务事件
            // （SDV: 杀完怪/做完条件后回来找 NPC 复命的场景）
            com.stardew.craft.quest.StardewQuestEvents.fireNpcSocialized(serverPlayer, npcId);
            if (isLewis(npcId) && !hasGiftableHeld && scheduleDialogue.isBlank()) {
                faceForConversation(npc, serverPlayer, () -> LewisCivicService.openMenu(serverPlayer));
                return InteractionResult.SUCCESS;
            }
            if (npcId.equals("krobus") && !hasGiftableHeld
                    && com.stardew.craft.sewer.KrobusUnsealEffectService.isInSewer(npc)) {
                return com.stardew.craft.shop.ShadowShopService.handleKrobusInteraction(serverPlayer, npc);
            }
            if (!scheduleDialogue.isBlank()) {
                int points = state.points();
                String line = nextScheduleDialogue(serverPlayer, npcId, scheduleDialogue);
                faceForConversation(npc, serverPlayer,
                    () -> sendDialoguePacket(serverPlayer, npcId, line, points));
            }
            return InteractionResult.SUCCESS;
        }

        String dialogueText;
        if (vendorGreeting) dialogueText = "stardewcraft.festival.desertfestival.dialogue.vendor";
        else if (!queuedDialogue.isBlank()) dialogueText = queuedDialogue;
        else dialogueText = nextScheduleDialogue(serverPlayer, npcId, scheduleDialogue);
        if (dialogueText.isBlank()) {
            dialogueText = loadCurrentDialogue(serverPlayer, npcId, state, dayContext);
            state.clearDeferredDailyDialogue();
        } else if (!talkedToday) {
            var part = NpcDialoguePart.parse(queuedDialogue);
            String key = part == null ? queuedDialogue : part.translationKey();
            if (state.weddingDay() <= 0 || !key.startsWith("stardewcraft.marriage."))
                state.deferDailyDialogue(dayContext.dayKey());
        }

        // SDV parity: Dwarf dialogue is garbled if player doesn't have translation guide
        boolean garbleDwarvish = npcId.equals("dwarf") && !com.stardew.craft.shop.DwarfService.canUnderstandDwarves(serverPlayer);
        grantConversationFriendship(npcId, state, dayContext, dialogueText, serverPlayer);
        if (!garbleDwarvish) {
            NpcFriendshipRewardService.applyEligibleRewards(serverPlayer, npcId, state.points());
        }
        friendshipManager.setDirty();
        syncFriendshipStatus(serverPlayer, npcId, state, dayContext);
        // Quest: NPC socialized (first conversation of the day)
        com.stardew.craft.quest.StardewQuestEvents.fireNpcSocialized(serverPlayer, npcId);
        int points = state.points();
        final String finalDialogueText = dialogueText;
        final boolean finalGarble = garbleDwarvish;
        var sheet = dialogueSheet(serverPlayer, npcId);
        if (sheet != null && sheet.get("no_turn") instanceof com.google.gson.JsonArray noTurn
                && noTurn.asList().stream().anyMatch(entry -> entry.isJsonPrimitive()
                    && entry.getAsString().equals(finalDialogueText))) {
            sendDialoguePacket(serverPlayer, npcId, finalDialogueText, points, finalGarble);
        } else {
            faceForConversation(npc, serverPlayer, () ->
                    sendDialoguePacket(serverPlayer, npcId, finalDialogueText, points, finalGarble));
        }
        return InteractionResult.SUCCESS;
    }

    private static String pendingLeoDepartureDialogue(ServerPlayer player, String npcId,
                                                       NpcDialogueEventData topics, int dayKey) {
        if (!npcId.equals("leo") || !topics.activeKeys(player.getUUID(), npcId).contains("LeoDeparture")) {
            return null;
        }
        String line = resolveDialogueTextByKey(dialogueSheet(player, npcId), "LeoDeparture", dayKey);
        return line == null || line.isBlank() ? null : line;
    }

    private static boolean tryHandleEggFestivalDialogue(ServerPlayer player,
                                                        StardewNpcEntity npc,
                                                        String npcId,
                                                        NpcFriendshipDataManager.FriendshipState state,
                                                        DayContext dayContext,
                                                        NpcFriendshipDataManager friendshipManager) {
        String dialogueText = com.stardew.craft.festival.EggFestivalNpcService.resolveDialogueKey(player, npcId);
        if (dialogueText == null || dialogueText.isBlank()) {
            return false;
        }

        openFestivalDialogueAfterFacing(player, npc, npcId, state, dayContext, friendshipManager,
            dialogueText, true);
        return true;
    }

    private static boolean tryHandleFlowerDanceDialogue(ServerPlayer player,
                                                        StardewNpcEntity npc,
                                                        String npcId,
                                                        NpcFriendshipDataManager.FriendshipState state,
                                                        DayContext dayContext,
                                                        NpcFriendshipDataManager friendshipManager) {
        String dialogueText = com.stardew.craft.festival.FlowerDanceNpcService.resolveDialogueKey(player, npcId);
        if (dialogueText == null || dialogueText.isBlank()) {
            return false;
        }

        openFestivalDialogueAfterFacing(player, npc, npcId, state, dayContext, friendshipManager,
            dialogueText, true);
        return true;
    }

    private static boolean tryHandleLuauDialogue(ServerPlayer player,
                                                 StardewNpcEntity npc,
                                                 String npcId,
                                                 NpcFriendshipDataManager.FriendshipState state,
                                                 DayContext dayContext,
                                                 NpcFriendshipDataManager friendshipManager) {
        String dialogueText = com.stardew.craft.festival.LuauFestivalService.resolveDialogueKey(player, npcId);
        if (dialogueText == null || dialogueText.isBlank()) {
            return false;
        }

        openFestivalDialogueAfterFacing(player, npc, npcId, state, dayContext, friendshipManager,
            dialogueText, true);
        return true;
    }

    private static boolean tryHandleMoonlightJelliesDialogue(ServerPlayer player,
                                                             StardewNpcEntity npc,
                                                             String npcId,
                                                             NpcFriendshipDataManager.FriendshipState state,
                                                             DayContext dayContext,
                                                             NpcFriendshipDataManager friendshipManager) {
        String dialogueText = com.stardew.craft.festival.MoonlightJelliesFestivalService.resolveDialogueKey(player, npcId);
        if (dialogueText == null || dialogueText.isBlank()) {
            return false;
        }

        openFestivalDialogueAfterFacing(player, npc, npcId, state, dayContext, friendshipManager,
            dialogueText, true);
        return true;
    }

    private static boolean tryHandleFairDialogue(ServerPlayer player,
                                                 StardewNpcEntity npc,
                                                 String npcId,
                                                 NpcFriendshipDataManager.FriendshipState state,
                                                 DayContext dayContext,
                                                 NpcFriendshipDataManager friendshipManager) {
        String dialogueText = com.stardew.craft.festival.FairFestivalService.resolveDialogueKey(player, npcId);
        if (dialogueText == null || dialogueText.isBlank()) {
            return false;
        }

        openFestivalDialogueAfterFacing(player, npc, npcId, state, dayContext, friendshipManager,
            dialogueText, true);
        return true;
    }

    private static boolean tryHandleSpiritEveDialogue(ServerPlayer player,
                                                      StardewNpcEntity npc,
                                                      String npcId,
                                                      NpcFriendshipDataManager.FriendshipState state,
                                                      DayContext dayContext,
                                                      NpcFriendshipDataManager friendshipManager) {
        String dialogueText = com.stardew.craft.festival.SpiritEveFestivalService.resolveDialogueKey(player, npcId);
        if (dialogueText == null || dialogueText.isBlank()) {
            return false;
        }

        openFestivalDialogueAfterFacing(player, npc, npcId, state, dayContext, friendshipManager,
            dialogueText, true);
        return true;
    }

    private static boolean tryHandleFestivalOfIceDialogue(ServerPlayer player,
                                                          StardewNpcEntity npc,
                                                          String npcId,
                                                          NpcFriendshipDataManager.FriendshipState state,
                                                          DayContext dayContext,
                                                          NpcFriendshipDataManager friendshipManager) {
        String dialogueText = com.stardew.craft.festival.FestivalOfIceService.resolveDialogueKey(player, npcId);
        if (dialogueText == null || dialogueText.isBlank()) {
            return false;
        }

        openFestivalDialogueAfterFacing(player, npc, npcId, state, dayContext, friendshipManager,
            dialogueText, true);
        return true;
    }

    private static boolean tryHandleWinterStarDialogue(ServerPlayer player,
                                                        StardewNpcEntity npc,
                                                        String npcId,
                                                        NpcFriendshipDataManager.FriendshipState state,
                                                        DayContext dayContext,
                                                        NpcFriendshipDataManager friendshipManager) {
        String dialogueText = com.stardew.craft.festival.WinterStarFestivalService.resolveDialogueKey(player, npcId);
        boolean formalFestivalDay = com.stardew.craft.festival.WinterStarFestivalService.isFormalFestivalDay();
        if (com.stardew.craft.festival.WinterStarFestivalService.tryPromptSecretGift(player, npc, npcId, () -> {
            if (formalFestivalDay && NpcSocialRules.canSocialize(npcId, player)
                && state.lastTalkDayKey() != dayContext.dayKey()) {
                grantConversationFriendship(npcId, state, dayContext,
                    dialogueText == null || dialogueText.isBlank() ? "winter_star_secret_gift" : dialogueText, player);
                NpcFriendshipRewardService.applyEligibleRewards(player, npcId, state.points());
                friendshipManager.setDirty();
                syncFriendshipStatus(player, npcId, state, dayContext);
                com.stardew.craft.quest.StardewQuestEvents.fireNpcSocialized(player, npcId);
            }
        })) {
            return true;
        }
        if (dialogueText == null || dialogueText.isBlank()) {
            return false;
        }

        openFestivalDialogueAfterFacing(player, npc, npcId, state, dayContext, friendshipManager,
            dialogueText, formalFestivalDay);
        return true;
    }

    private static void openFestivalDialogueAfterFacing(ServerPlayer player,
                                                        StardewNpcEntity npc,
                                                        String npcId,
                                                        NpcFriendshipDataManager.FriendshipState state,
                                                        DayContext dayContext,
                                                        NpcFriendshipDataManager friendshipManager,
                                                        String dialogueText,
                                                        boolean canGainFriendship) {
        // A rejected/cancelled turn must not consume either the daily conversation or festival dialogue.
        faceForConversation(npc, player, () -> {
            if (canGainFriendship && NpcSocialRules.canSocialize(npcId, player)
                && state.lastTalkDayKey() != dayContext.dayKey()) {
                grantConversationFriendship(npcId, state, dayContext, dialogueText, player);
                NpcFriendshipRewardService.applyEligibleRewards(player, npcId, state.points());
                friendshipManager.setDirty();
            }
            sendDialoguePacket(player, npcId, dialogueText, state.points(), false);
            markActiveFestivalDialogueSeen(player, npcId);
            syncFriendshipStatus(player, npcId, state, dayContext);
            com.stardew.craft.quest.StardewQuestEvents.fireNpcSocialized(player, npcId);
        });
    }

    private static boolean isLewis(String npcId) {
        return "lewis".equals(npcId == null ? "" : npcId.trim().toLowerCase(Locale.ROOT));
    }

    private static void markActiveFestivalDialogueSeen(ServerPlayer player, String npcId) {
        com.stardew.craft.festival.ActiveFestivalHandlers.getParticipating(player)
            .ifPresent(handler -> handler.onNpcDialogueSeen(player, npcId));
    }

    /** LostItemQuest.OnNpcSocialized accepts the lost item from the farmer's inventory. */
    private static boolean returnLostItem(ServerPlayer player, StardewNpcEntity npc, String npcId, ItemStack held,
                                          String questId, net.minecraft.world.item.Item item) {
        var quests = com.stardew.craft.quest.QuestManager.of(player);
        var quest = quests == null ? null : quests.getQuest(questId);
        String itemId = net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(item).toString();
        if (quest == null || !quest.matchesItemDelivery(npcId, itemId)) return false;
        var inventory = player.getInventory();
        int ordinarySlot = -1;
        for (int slot = 0; slot < inventory.getContainerSize(); slot++) {
            if (inventory.getItem(slot).is(item)) {
                ordinarySlot = slot;
                break;
            }
        }
        // LostItemQuest.OnNpcSocialized runs before NPC.tryToReceiveActiveObject.
        if (ordinarySlot < 0 && !(isLewis(npcId) && held.is(ModItems.TRIMMED_LUCKY_PURPLE_SHORTS.get()))) {
            return false;
        }
        if (!quests.deliverQuestItem(quest, player, npcId, itemId, 1)) return false;
        if (ordinarySlot >= 0) {
            inventory.removeItem(ordinarySlot, 1);
        } else {
            held.shrink(1);
            if ("IslandSouth".equals(com.stardew.craft.gingerisland.IslandClimate.authoredCoast(player.level(), player.blockPosition()))) {
                NpcDialogueEventData.get(player.server).activate(player.getUUID(),
                        com.stardew.craft.gingerisland.ResortVisitors.LEWIS_SHORTS_DIALOGUE, 28);
            }
        }
        inventory.setChanged();
        showDeliveryReply(player, npc, npcId, quest);
        return true;
    }

    /**
     * 找到当前玩家已接受、未完成、未销毁、且 target NPC + itemId 与手上物品匹配的
     * 交付任务。返回第一个匹配，没有则返回 null。
     */
    @javax.annotation.Nullable
    private static com.stardew.craft.quest.StardewQuest findMatchingDeliveryQuest(
            ServerPlayer player, String npcId, ItemStack held) {
        if (held.isEmpty()) return null;
        String itemId = net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(held.getItem()).toString();
        com.stardew.craft.quest.QuestManager mgr = com.stardew.craft.quest.QuestManager.of(player);
        if (mgr == null) return null;
        for (com.stardew.craft.quest.StardewQuest q : mgr.getQuestLog()) {
            if (q.matchesItemDelivery(npcId, itemId)
                    && held.getCount() >= requiredDeliveryCount(q)) {
                return q;
            }
        }
        return null;
    }

    static int requiredDeliveryCount(com.stardew.craft.quest.StardewQuest quest) {
        int total = quest.getTotalObjectiveCount();
        if (total <= 1) {
            return 1;
        }
        return Math.max(1, total - Math.max(0, quest.getCurrentObjectiveCount()));
    }

    /**
     * 玩家在 "送X给Y完成任务?" 对话框点"是"后，服务端执行交付。
     * 重新校验（手上还拿着、任务还在）后消耗物品 + 完成任务 + 播 SDV questComplete 音效。
     */
    public static void handleConfirmedQuestDelivery(ServerPlayer player, String npcId, String questId) {
        Level level = player.level();
        if (!(level instanceof ServerLevel serverLevel)) return;
        StardewNpcEntity npcEntity = NpcSpawnManager.getTrackedNpc(serverLevel, npcId);
        if (npcEntity != null && npcEntity.isSleepingOnSchedule()) return;

        ItemStack held = player.getMainHandItem();
        if (held.isEmpty()) held = player.getOffhandItem();
        if (held.isEmpty()) return;

        com.stardew.craft.quest.StardewQuest matching = findMatchingDeliveryQuest(player, npcId, held);
        if (matching == null || !com.stardew.craft.quest.QuestDataLoader.idsEqual(matching.getId(), questId)) {
            // 玩家在等对话框期间换了物品 / 改了任务 — 静默丢弃
            return;
        }

        String itemId = net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(held.getItem()).toString();
        int deliveryCount = requiredDeliveryCount(matching);
        if (!com.stardew.craft.quest.QuestManager.of(player).deliverQuestItem(matching, player, npcId, itemId, deliveryCount)) {
            return;
        }
        if (!player.getAbilities().instabuild) {
            held.shrink(deliveryCount);
        }

        // SDV parity: "questComplete" — QuestCompletePayload.handleClient 会广播给
        // 完成任务的玩家自己（在 QuestManager.cleanupDestroyed 发包时触发），
        // 这里不再额外播声。

        // 让 NPC 说一句感谢台词
        if (npcEntity != null) {
            showDeliveryReply(player, npcEntity, npcId, matching);
        }
    }

    /**
     * Called from ConfirmGiftPayload when the player confirms giving a gift.
     * Re-validates that the player is still holding an item and processes the gift.
     *
     * SDV parity: Quest item delivery is checked FIRST (NPC.tryToReceiveActiveObject).
     * If a delivery quest matches, the item is consumed by the quest and gift taste
     * processing is entirely skipped.
     */
    public static void handleConfirmedGift(ServerPlayer player, String npcId) {
        Level level = player.level();
        if (!(level instanceof ServerLevel serverLevel)) return;

        ItemStack held = player.getMainHandItem();
        if (held.isEmpty()) {
            held = player.getOffhandItem();
        }
        if (held.isEmpty() || held.is(ModItems.MOVIE_TICKET.get())) return;

        net.minecraft.world.entity.Entity npcEntity =
                NpcSpawnManager.getTrackedNpc(serverLevel, npcId);
        if (npcEntity == null) {
            ResourceLocation resolvedNpcId =
                    com.stardew.craft.api.v1.npc.StardewNpcInteractions
                            .normalizeNpcId(npcId);
            if (resolvedNpcId != null) {
                npcEntity = com.stardew.craft.api.v1.internal.npc.StardewNpcEntityRegistry
                        .resolve(serverLevel, resolvedNpcId);
            }
        }
        if (npcEntity == null || npcEntity instanceof StardewNpcEntity npc && npc.isSleepingOnSchedule()) return;

        String giftItemId = net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(held.getItem()).toString();

        // ── SDV parity: quest delivery intercept (before gift taste processing) ──
        // In SDV NPC.tryToReceiveActiveObject, OnItemOfferedToNpc is checked first.
        // If a delivery quest matches, the item is consumed by the quest; no gift processing.
        com.stardew.craft.quest.StardewQuest matchingQuest = findMatchingDeliveryQuest(player, npcId, held);
        int deliveryCount = matchingQuest == null ? 1 : requiredDeliveryCount(matchingQuest);
        boolean questConsumed = matchingQuest != null
            && com.stardew.craft.quest.StardewQuestEvents.fireItemOfferedToNpc(
                player, npcId, giftItemId, deliveryCount);
        if (questConsumed) {
            // Quest consumed the item — shrink held stack and send quest-specific dialogue
            if (!player.getAbilities().instabuild) {
                held.shrink(deliveryCount);
            }
            showDeliveryReply(player, npcEntity, npcId, matchingQuest);
            return;
        }

        if (!canOfferGift(player, npcId, held) || !NpcSocialRules.canReceiveGifts(npcId, player)) {
            return;
        }

        // ── Normal gift processing (no quest matched) ──
        DayContext dayContext = currentDayContext(serverLevel);
        NpcFriendshipDataManager friendshipManager = NpcFriendshipDataManager.get(serverLevel);
        NpcFriendshipDataManager.FriendshipState state =
                friendshipManager.get(player.getUUID(), npcId);
        boolean existingFriendship = state != null;
        if (state == null) {
            state = new NpcFriendshipDataManager.FriendshipState();
        }

        ResourceLocation publicNpcId =
                com.stardew.craft.api.v1.npc.StardewNpcInteractions
                        .normalizeNpcId(npcId);
        if (publicNpcId != null
                && !com.stardew.craft.api.v1.internal.npc.StardewNpcGiftRegistry
                        .before(new com.stardew.craft.api.v1.npc.StardewNpcGifts
                                .BeforeContext(
                                player,
                                npcEntity,
                                publicNpcId,
                                held,
                                friendshipSnapshot(state)))) {
            return;
        }
        if (!existingFriendship) {
            state = friendshipManager.getOrCreate(player.getUUID(), npcId);
        }
        state.normalizeGiftWeek(dayContext.weekKey());

        // SDV NPC.tryToReceiveActiveObject completes Quest 25 before applying
        // daily/weekly gift-limit rejection or consuming the item. Addon vetoes
        // run first so a denied gift has no core side effects.
        com.stardew.craft.quest.QuestManager quests =
                com.stardew.craft.quest.QuestManager.of(player);
        boolean bouquet = held.is(ModItems.BOUQUET.get()) || held.is(ModItems.WILTED_BOUQUET.get());
        boolean pendant = isProposalPendant(held, npcId);
        boolean coldShoulder = !bouquet && !pendant
                && groupDatingKey(player, npcId, NpcDialogueEventData.get(player.server), true) != null;
        if (!coldShoulder && !bouquet && !pendant && quests != null) {
            quests.completeActiveQuest("25", player);
        }

        GiftProcessResult giftResult;
        if (coldShoulder) {
            PacketDistributor.sendToPlayersTrackingEntity(npcEntity, new EmoteBroadcastPayload(npcEntity.getId(), 12));
            giftResult = GiftProcessResult.rejected(null, held.copy(), StardewNpcGifts.Status.REJECTED_RELATIONSHIP, state.points());
        } else if (pendant) {
            giftResult = held.is(ModItems.VOID_GHOST_PENDANT.get())
                    ? offerRoommatePendant(player, held, npcId, state) : offerPendant(player, held, npcId, state);
        } else if (bouquet) {
            giftResult = offerBouquet(player, npcEntity, held, npcId, state);
        } else {
            giftResult = receiveGift(player, npcEntity, held, npcId, state, dayContext);
        }
        if (publicNpcId != null) {
            com.stardew.craft.api.v1.internal.npc.StardewNpcGiftRegistry.after(
                    new com.stardew.craft.api.v1.npc.StardewNpcGifts.Result(
                            player,
                            npcEntity,
                            publicNpcId,
                            giftResult.gift(),
                            giftResult.status(),
                            giftResult.taste() == null
                                    ? null
                                    : com.stardew.craft.api.v1.npc.StardewNpcGifts
                                            .Taste.valueOf(
                                            giftResult.taste().name()),
                            giftResult.tasteSource(),
                            giftResult.birthday(),
                            giftResult.friendshipDelta(),
                            giftResult.resultingPoints()));
        }
        NpcFriendshipRewardService.applyEligibleRewards(player, npcId, state.points());
        friendshipManager.setDirty();
        syncFriendshipStatus(player, npcId, state, dayContext);
        if (giftResult.responseText() == null) return; // Object dialogue was already sent.
        boolean garbleGift = npcId.equals("dwarf") && !com.stardew.craft.shop.DwarfService.canUnderstandDwarves(player);
        if (giftResult.status() == StardewNpcGifts.Status.ACCEPTED)
            NpcGiftReturns.deliver(player, npcId, giftResult.responseText(), giftResult.gift());
        sendDialoguePacket(
                player,
                npcId,
                giftResult.responseText(),
                state.points(),
                garbleGift);
    }

    /**
     * Vanilla recipient.receiveGift(... updateGiftLimitInfo:false,
     * friendshipChangeMultiplier:5, showResponse:false).
     */
    public static boolean applyWinterStarSecretGift(ServerPlayer player, StardewNpcEntity npcEntity,
                                                     String npcId, ItemStack gift) {
        if (player == null || npcEntity == null || gift == null || gift.isEmpty() || !canBeGivenAsGift(gift)) {
            return false;
        }
        ServerLevel level = player.serverLevel();
        DayContext dayContext = currentDayContext(level);
        NpcFriendshipDataManager friendshipManager = NpcFriendshipDataManager.get(level);
        NpcFriendshipDataManager.FriendshipState state =
                friendshipManager.get(player.getUUID(), npcId);
        boolean existingFriendship = state != null;
        if (state == null) {
            state = new NpcFriendshipDataManager.FriendshipState();
        }
        ResourceLocation publicNpcId =
                com.stardew.craft.api.v1.npc.StardewNpcInteractions
                        .normalizeNpcId(npcId);
        if (publicNpcId != null
                && !com.stardew.craft.api.v1.internal.npc.StardewNpcGiftRegistry
                        .before(new com.stardew.craft.api.v1.npc.StardewNpcGifts
                                .BeforeContext(
                                player,
                                npcEntity,
                                publicNpcId,
                                gift,
                                friendshipSnapshot(state)))) {
            return false;
        }
        if (!existingFriendship) {
            state = friendshipManager.getOrCreate(player.getUUID(), npcId);
        }
        ItemStack giftSnapshot = gift.copy();
        GiftTasteResult tasteResult = getGiftTasteForThisItem(gift, npcId);
        GiftTaste taste = tasteResult.taste();

        int delta = giftFriendshipDelta(gift, taste, 5.0F);
        delta = BookPowerEffects.applyFriendshipGain(PlayerDataManager.getPlayerData(player), delta);
        state.addPoints(delta, getMaxFriendshipPointsFor(npcId, state));
        PlayerDataManager.getPlayerData(player).revealGiftTaste(npcId, VanillaGiftTasteResolver.objectToken(gift));
        PlayerStardewDataAPI.recordGiftGiven(player);
        if (!player.getAbilities().instabuild) {
            gift.shrink(1);
        }
        if (taste == GiftTaste.LOVED && !isStardropTea(giftSnapshot)) com.stardew.craft.specialorder.QiChallengeOrders.recordLovedGift(player);
        level.playSound(null, player.blockPosition(),
            com.stardew.craft.sound.ModSounds.GIVE_GIFT.get(),
            net.minecraft.sounds.SoundSource.PLAYERS, 1.0F, 1.0F);
        broadcastGiftEmote(npcEntity, taste, giftSnapshot);
        if (publicNpcId != null) {
            com.stardew.craft.api.v1.internal.npc.StardewNpcGiftRegistry.after(
                    new com.stardew.craft.api.v1.npc.StardewNpcGifts.Result(
                            player,
                            npcEntity,
                            publicNpcId,
                            giftSnapshot,
                            com.stardew.craft.api.v1.npc.StardewNpcGifts.Status
                                    .ACCEPTED,
                            com.stardew.craft.api.v1.npc.StardewNpcGifts.Taste
                                    .valueOf(taste.name()),
                            tasteResult.source(),
                            false,
                            delta,
                            Math.max(0, state.points())));
        }
        NpcFriendshipRewardService.applyEligibleRewards(player, npcId, state.points());
        friendshipManager.setDirty();
        syncFriendshipStatus(player, npcId, state, dayContext);
        return true;
    }

    public static void handleFlowerDanceNpcInviteResponse(ServerPlayer player, java.util.UUID askId, boolean confirmed) {
        if (player == null || !(player.level() instanceof ServerLevel serverLevel)) return;
        String canonicalNpcId = com.stardew.craft.festival.FlowerDanceService.consumeNpcOffer(player, askId);
        if (canonicalNpcId.isEmpty() || !confirmed) return;
        if (!com.stardew.craft.festival.FlowerDanceService.canAskNpcToDance(canonicalNpcId)) {
            return;
        }

        NpcFriendshipDataManager friendshipManager = NpcFriendshipDataManager.get(serverLevel);
        NpcFriendshipDataManager.FriendshipState state = friendshipManager.getOrCreate(player.getUUID(), canonicalNpcId);
        DayContext dayContext = currentDayContext(serverLevel);
        state.normalizeGiftWeek(dayContext.weekKey());

        if (com.stardew.craft.festival.FlowerDanceService.hasDancePartner(player)) {
            sendDialoguePacket(player, canonicalNpcId, "message.stardewcraft.festival.flower_dance.already_have_partner", state.points());
            return;
        }
        if (com.stardew.craft.festival.FlowerDanceService.isNpcDancePartnerTaken(player, canonicalNpcId)) {
            sendDialoguePacket(player, canonicalNpcId, flowerDanceNpcDialogueKey(canonicalNpcId, "flowerdance_taken"), state.points());
            return;
        }
        // Event.cs danceAsk: a spouse always accepts, without the 250 points; otherwise 1000 points and not
        // married to another farmer.
        boolean spouse = state.isMarried();
        if (!spouse && (state.points() < 1000 || friendshipManager.isMarriedToOther(player.getUUID(), canonicalNpcId))) {
            sendDialoguePacket(player, canonicalNpcId, flowerDanceNpcDialogueKey(canonicalNpcId, "flowerdance_decline"), state.points());
            return;
        }
        if (!com.stardew.craft.festival.FlowerDanceService.setNpcDancePartner(player, canonicalNpcId)) {
            sendDialoguePacket(player, canonicalNpcId, flowerDanceNpcDialogueKey(canonicalNpcId, "flowerdance_taken"), state.points());
            return;
        }

        if (!spouse && com.stardew.craft.festival.FlowerDanceService.claimDanceFriendship(player, canonicalNpcId)) {
            applyScriptFriendship(player, canonicalNpcId, 250);
        }
        sendDialoguePacket(player, canonicalNpcId,
                flowerDanceNpcDialogueKey(canonicalNpcId, spouse ? "flowerdance_accept_spouse" : "flowerdance_accept"), state.points());
    }

    private static String flowerDanceNpcDialogueKey(String npcId, String suffix) {
        return "stardewcraft.npc." + npcId + "." + suffix;
    }

    /** A visiting actor shares the town resident's daily conversation and friendship record. */
    public static int talkToVisitingActor(ServerPlayer player, String npcId) {
        var manager = NpcFriendshipDataManager.get(player.serverLevel());
        var state = manager.getOrCreate(player.getUUID(), npcId);
        var day = currentDayContext(player.serverLevel());
        if (NpcSocialRules.canSocialize(npcId, player) && state.lastTalkDayKey() != day.dayKey()) {
            grantDailyConversationPoints(npcId, state, day, player);
            manager.setDirty();
            NpcFriendshipRewardService.applyEligibleRewards(player, npcId, state.points());
            syncFriendshipStatus(player, npcId, state, day);
            com.stardew.craft.quest.StardewQuestEvents.fireNpcSocialized(player, npcId);
        }
        return state.points();
    }

    public static void applyScriptFriendship(ServerPlayer player, String npcId, int points) {
        var level = player.serverLevel();
        var manager = NpcFriendshipDataManager.get(level);
        var state = manager.getOrCreate(player.getUUID(), npcId);
        int adjustment = com.stardew.craft.book.BookPowerEffects.applyFriendshipGain(
                PlayerDataManager.getPlayerData(player), points);
        state.addPoints(adjustment, getMaxFriendshipPointsFor(npcId, state));
        manager.setDirty();
        NpcFriendshipRewardService.applyEligibleRewards(player, npcId, state.points());
        syncFriendshipStatus(player, npcId, state, currentDayContext(level));
    }

    public static boolean canBuyBouquet(ServerPlayer player) {
        var friendships = NpcFriendshipDataManager.get(player.serverLevel()).getPointsForPlayer(player.getUUID());
        return friendships.entrySet().stream().anyMatch(entry ->
                entry.getValue() >= 8 * POINTS_PER_HEART && isDatableNpc(entry.getKey()));
    }

    static boolean isDatableNpc(String npcId) {
        NpcCapabilityProfile profile = NpcDataRegistry.capabilities().get(npcId);
        return com.stardew.craft.api.v1.npc.StardewNpcProfiles.resolve(npcId)
                .map(definition -> definition.profile().datable())
                .orElse(profile != null && profile.datable());
    }

    public static int getMaxFriendshipPointsFor(String npcId) {
        return getMaxFriendshipPointsFor(npcId, null);
    }

    public static int getMaxFriendshipPointsFor(String npcId, NpcFriendshipDataManager.FriendshipState state) {
        if (state != null && state.isMarried()) return 15 * POINTS_PER_HEART - 1;
        int maxHearts = (state == null || !state.isDating()) && isDatableNpc(npcId) ? 8 : 10;
        // Vanilla formula: (maxHearts + 1) * POINTS_PER_HEART - 1
        // Thus 8 hearts -> 9 * 250 - 1 = 2249 points (which safely renders as 8 hearts and no more)
        return (maxHearts + 1) * POINTS_PER_HEART - 1;
    }

    /** NPC.getHitByPlayer: react without treating a projectile as lethal NPC damage. */
    public static void onSlingshotHit(ServerPlayer player, com.stardew.craft.entity.npc.StardewNpcEntity npc) {
        String id = npc.getNpcId();
        var manager = NpcFriendshipDataManager.get(player.serverLevel());
        var state = manager.get(player.getUUID(), id);
        var emote = EmoteCatalog.byId("angry");
        if (emote != null) PacketDistributor.sendToAllPlayers(
                new EmoteBroadcastPayload(npc.getId(), EmoteCatalog.getBubbleBaseIndex(emote)));
        if (state != null) {
            state.addPoints(-30, Integer.MAX_VALUE);
            manager.setDirty();
            syncFriendshipStatus(player, id, state, currentDayContext(player.serverLevel()));
            player.getPersistentData().putInt("SlingshotHit_" + id, currentDayKey());
        }
        npc.level().playSound(null, npc.blockPosition(), com.stardew.craft.sound.ModSounds.HIT_ENEMY.get(),
                net.minecraft.sounds.SoundSource.NEUTRAL, 1, 1);
    }

    private static void syncFriendshipStatus(ServerPlayer player,
                                             String npcId,
                                             NpcFriendshipDataManager.FriendshipState state,
                                             DayContext dayContext) {
        com.stardew.craft.player.HatShopAchievements.friendships(player);
        int points = Math.max(0, state.points());
        int hearts = Math.max(0, Math.min(14, points / POINTS_PER_HEART));
        int giftsThisWeek = Math.max(0, Math.min(2, state.giftsThisWeek()));
        boolean giftedToday = state.lastGiftDayKey() == dayContext.dayKey();
        boolean talkedToday = state.lastTalkDayKey() == dayContext.dayKey();
        PacketDistributor.sendToPlayer(player, new SyncNpcFriendshipStatusPayload(
            npcId,
            points,
            hearts,
            giftsThisWeek,
            giftedToday,
            talkedToday, state.isDating(), state.weddingDay(), state.isMarried(),
                NpcFriendshipDataManager.get(player.serverLevel()).socialRelationship(player.getUUID(), npcId, state)
        ));
    }

    private static void grantConversationFriendship(String npcId,
                                                    NpcFriendshipDataManager.FriendshipState state,
                                                    DayContext dayContext,
                                                    String dialogueText,
                                                    net.minecraft.server.level.ServerPlayer player) {
        if (state.lastTalkDayKey() == dayContext.dayKey()) {
            return;
        }
        if (dialogueText == null || dialogueText.isBlank() || "...".equals(dialogueText)) {
            return;
        }
        grantDailyConversationPoints(npcId, state, dayContext, player);
    }

    private static void grantDailyConversationPoints(String npcId, NpcFriendshipDataManager.FriendshipState state,
                                                    DayContext dayContext, ServerPlayer player) {
        state.setLastTalkDayKey(dayContext.dayKey());
        if (state.isDivorced()) return;
        if ("dwarf".equals(npcId) && !com.stardew.craft.shop.DwarfService.canUnderstandDwarves(player)) {
            return;
        }
        // SDV NPC.cs:2933 — Blessing of Friendship: 寒暄好感 60（默认 20）
        int amount = (player != null && player.hasEffect(com.stardew.craft.effect.ModMobEffects.STATUE_OF_BLESSINGS_4.get())) ? 60 : 20;
        amount = BookPowerEffects.applyFriendshipGain(PlayerDataManager.getPlayerData(player), amount);
        state.addPoints(amount, getMaxFriendshipPointsFor(npcId, state));
    }

    private static boolean isStardropTea(ItemStack held) {
        return STARDROP_TEA_ID.equals(normalizeItemId(held));
    }

    private static boolean isAlwaysGiftableSpecial(ItemStack held) {
        String id = normalizeItemId(held);
        return STARDROP_TEA_ID.equals(id)
            || GOLDEN_PUMPKIN_ID.equals(id)
            || MAGIC_ROCK_CANDY_ID.equals(id);
    }

    public static boolean canBeGivenAsGift(ItemStack held) {
        if (BirdieTrades.isQuestItem(held)) return false;
        if (held.isEmpty()) {
            return false;
        }
        if (held.is(ModItems.MERMAIDS_PENDANT.get()) || held.is(ModItems.VOID_GHOST_PENDANT.get()) || isAlwaysGiftableSpecial(held)) {
            return true;
        }
        if (held.is(ModTags.Items.TOOLS)) {
            return false;
        }

        String typeKey = StardewItemDataApi.getTypeKey(held);
        if (!typeKey.isBlank()) {
            String normalizedTypeKey = typeKey.trim().toLowerCase(Locale.ROOT);
            if (normalizedTypeKey.startsWith("stardewcraft.tool.")
                    || NON_GIFTABLE_TYPE_KEYS.contains(normalizedTypeKey)) {
                return false;
            }
        } else {
            return false;
        }

        Boolean vanillaGiftability = findVanillaObjectGiftability(held);
        return vanillaGiftability == null || vanillaGiftability;
    }

    private static String serializeGiftItemDisplayName(ItemStack held, ServerLevel level) {
        try {
            return net.minecraft.network.chat.Component.Serializer.toJson(
                held.getHoverName());
        } catch (Exception e) {
            return held.getHoverName().getString();
        }
    }

    private static Boolean findVanillaObjectGiftability(ItemStack held) {
        Map<String, Boolean> giftabilityByName = vanillaObjectGiftabilityByName;
        if (giftabilityByName == null) {
            giftabilityByName = loadVanillaObjectGiftabilityByName();
            vanillaObjectGiftabilityByName = giftabilityByName;
        }
        if (giftabilityByName.isEmpty()) {
            return null;
        }

        ResourceLocation itemId = net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(held.getItem());
        String path = itemId.getPath();
        Boolean found = giftabilityByName.get(normalizeVanillaObjectName(path));
        if (found != null) {
            return found;
        }
        if (path.endsWith("_item")) {
            found = giftabilityByName.get(normalizeVanillaObjectName(path.substring(0, path.length() - "_item".length())));
        }
        return found;
    }

    private static Map<String, Boolean> loadVanillaObjectGiftabilityByName() {
        try (InputStream stream = NpcInteractionService.class.getClassLoader().getResourceAsStream(VANILLA_OBJECTS_RESOURCE)) {
            if (stream == null) {
                return Collections.emptyMap();
            }
            try (InputStreamReader reader = new InputStreamReader(stream, StandardCharsets.UTF_8)) {
                JsonObject root = JsonParser.parseReader(reader).getAsJsonObject();
                Map<String, Boolean> out = new HashMap<>();
                for (Map.Entry<String, JsonElement> entry : root.entrySet()) {
                    if (!entry.getValue().isJsonObject()) {
                        continue;
                    }
                    JsonObject objectData = entry.getValue().getAsJsonObject();
                    boolean canBeGift = !objectData.has("CanBeGivenAsGift")
                            || objectData.get("CanBeGivenAsGift").getAsBoolean();
                    String normalizedKey = normalizeVanillaObjectName(entry.getKey());
                    if (!normalizedKey.isBlank()) {
                        out.put(normalizedKey, canBeGift);
                    }
                    if (objectData.has("Name") && objectData.get("Name").isJsonPrimitive()) {
                        String normalizedName = normalizeVanillaObjectName(objectData.get("Name").getAsString());
                        if (!normalizedName.isBlank()) {
                            out.merge(normalizedName, canBeGift, (oldValue, newValue) -> oldValue && newValue);
                        }
                    }
                }
                return Collections.unmodifiableMap(out);
            }
        } catch (Exception exception) {
            return Collections.emptyMap();
        }
    }

    private static String normalizeVanillaObjectName(String raw) {
        if (raw == null || raw.isBlank()) {
            return "";
        }
        StringBuilder normalized = new StringBuilder(raw.length());
        for (int i = 0; i < raw.length(); i++) {
            char c = Character.toLowerCase(raw.charAt(i));
            if (Character.isLetterOrDigit(c)) {
                normalized.append(c);
            }
        }
        return normalized.toString();
    }

    private static boolean isProposalPendant(ItemStack held, String npcId) {
        return held.is(ModItems.MERMAIDS_PENDANT.get())
                || ("krobus".equals(npcId) && held.is(ModItems.VOID_GHOST_PENDANT.get()));
    }

    static boolean canOfferGift(ServerPlayer player, String npcId, ItemStack held) {
        if (!"krobus".equals(npcId) || !held.is(ModItems.VOID_GHOST_PENDANT.get())) return canBeGivenAsGift(held);
        String reason = roommateRefusal(player);
        return reason == null || relationshipLine(dialogueSheet(player, npcId), reason, "RejectRoommateProposal", null) != null;
    }

    private static String roommateRefusal(ServerPlayer player) {
        var data = NpcFriendshipDataManager.get(player.serverLevel());
        var id = player.getUUID();
        if ("krobus".equals(data.committedPartner(id))) return "RejectRoommateProposal_AlreadyAccepted";
        if (data.isClaimed("krobus")) return "RejectRoommateProposal_NpcWithSomeoneElse";
        if (data.hasCommitment(id)) return "RejectRoommateProposal_PlayerWithSomeoneElse";
        var state = data.get(id, "krobus");
        if (state == null || state.points() < 2500) return "RejectRoommateProposal_LowFriendship";
        return NpcMarriage.hasUpgradedHome(player) ? null : "RejectRoommateProposal_SmallHouse";
    }

    private static GiftProcessResult offerRoommatePendant(ServerPlayer player, ItemStack held, String npcId,
                                                         NpcFriendshipDataManager.FriendshipState state) {
        var gift = held.copy();
        var data = NpcFriendshipDataManager.get(player.serverLevel());
        var home = NpcMarriage.proposalHome(player);
        String reason = roommateRefusal(player);
        if (reason != null) return GiftProcessResult.rejected(
                relationshipLine(dialogueSheet(player, npcId), reason, "RejectRoommateProposal", null),
                gift, StardewNpcGifts.Status.REJECTED_RELATIONSHIP, state.points());
        if (home == null || !data.engage(player.getUUID(), npcId, NpcMarriage.nextWeddingDay(player), home.getInstanceId()))
            return GiftProcessResult.rejected(null, gift, StardewNpcGifts.Status.REJECTED_RELATIONSHIP, state.points());
        var topics = NpcDialogueEventData.get(player.server);
        topics.replaceCurrentDialogue(player.getUUID(), npcId, "stardewcraft.marriage.krobus0");
        topics.removeRelationshipTopic(player.getUUID(), datingTopic(npcId));
        state.clearDeferredDailyDialogue();
        int before = state.points();
        state.addPoints(1, getMaxFriendshipPointsFor(npcId, state));
        held.shrink(1);
        return new GiftProcessResult("stardewcraft.marriage.krobus_accept", gift, StardewNpcGifts.Status.RELATIONSHIP_CHANGED,
                null, "", false, state.points() - before, state.points());
    }

    private static GiftProcessResult offerPendant(ServerPlayer player, ItemStack held, String npcId,
                                                  NpcFriendshipDataManager.FriendshipState state) {
        var data = NpcFriendshipDataManager.get(player.serverLevel());
        int before = state.points();
        var gift = held.copy();
        boolean accepted = false;
        String reply;
        var sheet = dialogueSheet(player, npcId);
        var partner = data.committedPartner(player.getUUID());
        boolean male = com.stardew.craft.api.v1.npc.StardewNpcProfiles.resolve(npcId)
                .map(def -> def.profile().gender() == 0).orElse(true);
        var home = NpcMarriage.proposalHome(player);
        boolean objectRefusal = false;
        if (npcId.equals(partner)) {
            reply = relationshipLine(sheet, "RejectMermaidPendant_AlreadyAccepted_" + (state.isMarried() ? "Married" : "Engaged"),
                    "RejectMermaidPendant_AlreadyAccepted", null);
        } else if (data.hasCommitment(player.getUUID())) {
            boolean married = data.marriedPartnerKey(player.getUUID()) != null;
            int line = (married ? 3967 : 3965) + player.getRandom().nextInt(2);
            reply = relationshipLine(sheet, "RejectMermaidPendant_PlayerWithSomeoneElse", "RejectMermaidPendant", pendantLine(line, male));
        } else if (!isDatableNpc(npcId) || data.isClaimed(npcId) || state.isDivorced() || before < 1500) {
            objectRefusal = player.getRandom().nextBoolean();
            String key = !isDatableNpc(npcId) ? "NotDatable" : state.isDivorced() ? "Divorced"
                    : data.isClaimed(npcId) ? "NpcWithSomeoneElse" : "Under8Hearts";
            reply = relationshipLine(sheet, "RejectMermaidPendant_" + key, "RejectMermaidPendant",
                    male ? "stardewcraft.marriage.unavailable" : pendantLine(3970, false));
        } else if (before < 2500) {
            boolean again = state.wasProposalRejected();
            int line = (again ? 3974 : 3972) + player.getRandom().nextInt(2);
            reply = relationshipLine(sheet, "RejectMermaidPendant_Under10Hearts", again ? "RejectMermaidPendant" : null,
                    pendantLine(line, male));
            if (again) reply = relationshipLine(sheet, "RejectMermaidPendant_Under10Hearts_AskedAgain", null, reply);
            state.rejectProposal(getMaxFriendshipPointsFor(npcId, state));
        } else if (home == null) {
            objectRefusal = player.getRandom().nextBoolean();
            reply = relationshipLine(sheet, "RejectMermaidPendant_NeedHouseUpgrade", "RejectMermaidPendant",
                    "stardewcraft.marriage.need_home");
        } else {
            accepted = data.engage(player.getUUID(), npcId, NpcMarriage.nextWeddingDay(player), home.getInstanceId());
            reply = accepted ? "stardewcraft.marriage.accept" : "stardewcraft.marriage.unavailable";
            if (accepted) {
                if (player.server.isDedicatedServer() || player.server.getPlayerCount() > 1) {
                    var display = com.stardew.craft.api.v1.npc.StardewNpcDisplays.resolve(npcId);
                    var name = display == null ? Component.literal(npcId) : Component.translatable(display.nameTranslationKey());
                    player.server.getPlayerList().broadcastSystemMessage(Component.translatable(
                            "stardewcraft.marriage.chat_engaged", com.stardew.craft.player.PlayerDisplayName.get(player), name), false);
                }
                state.addPoints(1, getMaxFriendshipPointsFor(npcId, state));
                var topics = NpcDialogueEventData.get(player.server);
                // engagementResponse clears CurrentDialogue before pushing the fiancé's first personal line.
                topics.replaceCurrentDialogue(player.getUUID(),npcId,engagementDialogue(sheet,0));
                state.clearDeferredDailyDialogue();
                topics.removeRelationshipTopic(player.getUUID(), datingTopic(npcId));
                if (!player.getAbilities().instabuild) {
                    held.shrink(1);
                }
            }
        }
        if (objectRefusal) {
            var display = com.stardew.craft.api.v1.npc.StardewNpcDisplays.resolve(npcId);
            var name = display == null ? Component.literal(npcId) : Component.translatable(display.nameTranslationKey());
            PacketDistributor.sendToPlayer(player, new OpenObjectDialoguePayload(Component.translatable("stardewcraft.marriage.declined", name)));
            reply = null;
        }
        return new GiftProcessResult(reply, gift, accepted ? StardewNpcGifts.Status.RELATIONSHIP_CHANGED
                : StardewNpcGifts.Status.REJECTED_RELATIONSHIP, null, "", false, state.points() - before, state.points());
    }

    private static String relationshipLine(JsonObject sheet, String key, String alternate, String fallback) {
        String reply = resolveDialogueTextByKey(sheet, key, currentDayKey());
        if (reply == null && alternate != null) reply = resolveDialogueTextByKey(sheet, alternate, currentDayKey());
        return reply == null ? fallback : reply;
    }

    private static String pendantLine(int line, boolean male) {
        return switch (line) {
            case 3972 -> "stardewcraft.marriage.need_home";
            case 3973 -> "stardewcraft.marriage.low";
            case 3974 -> "stardewcraft.marriage.again";
            case 3965, 3966, 3968, 3975 -> "stardewcraft.marriage.line_" + line + (male ? "_male" : "_female");
            default -> "stardewcraft.marriage.line_" + line;
        };
    }

    private static GiftProcessResult offerBouquet(ServerPlayer player, net.minecraft.world.entity.Entity npc,
                                                  ItemStack held, String npcId, NpcFriendshipDataManager.FriendshipState state) {
        boolean wilted = held.is(ModItems.WILTED_BOUQUET.get());
        boolean datable = isDatableNpc(npcId);
        boolean claimed = NpcFriendshipDataManager.get(player.serverLevel()).isClaimed(npcId);
        boolean accepted = datable && !state.isDivorced() && (wilted
                ? state.isDating() && !state.isMarried()
                : !claimed && !state.isDating() && state.points() >= 2000);
        int before = state.points();
        var gift = held.copy();
        var sheet = dialogueSheet(player, npcId);
        Component name = npc.getName();
        String dialogue = null;
        String notice = null;

        if (accepted) {
            var topics = NpcDialogueEventData.get(player.server);
            String topic = datingTopic(npcId);
            int emote = 20;
            if (wilted) {
                state.endDating();
                topics.replaceCurrentDialogue(player.getUUID(), npcId, null);
                state.clearDeferredDailyDialogue();
                topics.removeRelationshipTopic(player.getUUID(), topic);
                dialogue = resolveDialogueTextByKey(sheet, "breakUp", currentDayKey());
                player.displayClientMessage(Component.translatable("stardewcraft.bouquet.ended", name), true);
                emote = switch (npcId) {
                    case "maru", "haley" -> 12;
                    case "shane", "alex" -> -1;
                    default -> 28;
                };
            } else {
                state.beginDating();
                state.addPoints(BookPowerEffects.applyFriendshipGain(PlayerDataManager.getPlayerData(player), 25),
                        getMaxFriendshipPointsFor(npcId, state));
                topics.activate(player.getUUID(), topic);
                topics.activate(player.getUUID(), "dating");
                dialogue = bouquetReply(player, npcId, sheet, "AcceptBouquet", null, 3962);
                if (dialogue.startsWith("stardewcraft.bouquet.line_")) {
                    var first = new NpcDialoguePart(dialogue, 0, 2);
                    topics.queueDialogue(player.getUUID(), npcId, first.next().reference());
                    dialogue = first.reference();
                }
            }
            if (!player.getAbilities().instabuild) held.shrink(1);
            if (emote >= 0) PacketDistributor.sendToPlayersTrackingEntity(npc, new EmoteBroadcastPayload(npc.getId(), emote));
            if (player.server.isDedicatedServer() || player.server.getPlayerCount() > 1) {
                String key = wilted ? "stardewcraft.bouquet.chat_breakup" : "stardewcraft.bouquet.chat_dating";
                player.server.getPlayerList().broadcastSystemMessage(Component.translatable(key,
                        com.stardew.craft.player.PlayerDisplayName.get(player), name), false);
            }
        } else if (wilted) {
            notice = "stardewcraft.bouquet.meaningless";
        } else if ((!datable || claimed && state.weddingDay() == 0) && player.getRandom().nextBoolean()) {
            notice = "stardewcraft.bouquet.cannot_date";
        } else if (!datable || claimed && state.weddingDay() == 0) {
            dialogue = bouquetReply(player, npcId, sheet, datable ? "RejectBouquet_NpcAlreadyMarried" : "RejectBouquet_NotDatable", "RejectBouquet", 3956);
        } else if (state.isDating()) {
            dialogue = resolveDialogueTextByKey(sheet, "RejectBouquet_AlreadyAccepted_" + (state.isMarried() ? "Married" : state.weddingDay() > 0 ? "Engaged" : "Dating"), currentDayKey());
            if (dialogue == null) dialogue = resolveDialogueTextByKey(sheet, "RejectBouquet_AlreadyAccepted", currentDayKey());
            if (dialogue == null) notice = "stardewcraft.bouquet.already_dating";
        } else if (state.isDivorced()) {
            dialogue = relationshipLine(sheet, "RejectBouquet_Divorced", "RejectBouquet", "stardewcraft.bouquet.divorced");
        } else if (before < 1000) {
            dialogue = bouquetReply(player, npcId, sheet, "RejectBouquet_VeryLowHearts", "RejectBouquet", 3958);
        } else {
            dialogue = bouquetReply(player, npcId, sheet, "RejectBouquet_LowHearts", "RejectBouquet", 3960);
        }
        if (notice != null) PacketDistributor.sendToPlayer(player,
                new OpenObjectDialoguePayload(Component.translatable(notice, name)));
        return new GiftProcessResult(dialogue, gift, accepted ? StardewNpcGifts.Status.RELATIONSHIP_CHANGED
                : StardewNpcGifts.Status.REJECTED_RELATIONSHIP, null, "", false, state.points() - before, state.points());
    }

    private static String bouquetReply(ServerPlayer player, String npcId, JsonObject sheet, String key,
                                       String alternate, int firstSourceLine) {
        String text = resolveDialogueTextByKey(sheet, key, currentDayKey());
        if (text == null && alternate != null) text = resolveDialogueTextByKey(sheet, alternate, currentDayKey());
        if (text != null) return text;
        int line = firstSourceLine + player.getRandom().nextInt(2);
        boolean gendered = line == 3957 || line == 3959 || line >= 3962;
        int gender = com.stardew.craft.api.v1.npc.StardewNpcProfiles.resolve(npcId)
                .map(definition -> definition.profile().gender()).orElseGet(() -> {
                    var profile = NpcDataRegistry.capabilities().get(npcId);
                    return profile == null ? 0 : profile.gender();
                });
        return "stardewcraft.bouquet.line_" + line + (gendered ? (gender == 0 ? "_male" : "_female") : "");
    }

    // NPC.tryToReceiveActiveObject. The core relationship system currently supports dating.
    private static boolean firstGreenRainGiftRefusal(ServerPlayer player, net.minecraft.world.entity.Entity npc) {
        return StardewTimeManager.get().getCurrentYear() == 1
                && WeatherManager.isGreenRainAt(player.serverLevel(), npc.blockPosition());
    }

    private static GiftProcessResult receiveGift(
            ServerPlayer player,
            net.minecraft.world.entity.Entity npcEntity,
            ItemStack held,
            String npcId,
            NpcFriendshipDataManager.FriendshipState state,
            DayContext dayContext
    ) {
        ItemStack giftSnapshot = held.copy();
        boolean stardropTea = isStardropTea(held);
        boolean birthday = isNpcBirthday(npcId, dayContext);

        if (firstGreenRainGiftRefusal(player, npcEntity)) {
            player.displayClientMessage(Component.literal(".........").withStyle(net.minecraft.ChatFormatting.RED), true);
            return GiftProcessResult.rejected(null, giftSnapshot, StardewNpcGifts.Status.REJECTED_GREEN_RAIN, state.points());
        }

        if (state.isDivorced()) {
            var line = resolveDialogueTextByKey(dialogueSheet(player,npcId), "RejectGift_Divorced", dayContext.dayKey());
            return GiftProcessResult.rejected(line == null ? "stardewcraft.family.divorced_gift" : line,
                    giftSnapshot, StardewNpcGifts.Status.REJECTED_RELATIONSHIP, state.points());
        }
        // StardropTea bypasses daily & weekly limits (vanilla parity)
        if (!stardropTea) {
            if (state.lastGiftDayKey() == dayContext.dayKey()) {
                return GiftProcessResult.rejected(
                        "stardewcraft.npc.generic.gift.already_today",
                        giftSnapshot,
                        com.stardew.craft.api.v1.npc.StardewNpcGifts.Status
                                .REJECTED_DAILY_LIMIT,
                        state.points());
            }
            if (!state.isMarried() && weeklyGiftLimitBlocks(state.giftsThisWeek(), birthday)) {
                return GiftProcessResult.rejected(
                        "stardewcraft.npc.generic.gift.already_week_limit",
                        giftSnapshot,
                        com.stardew.craft.api.v1.npc.StardewNpcGifts.Status
                                .REJECTED_WEEKLY_LIMIT,
                        state.points());
            }
        }

        float birthdayMul = birthday ? 8f : 1f;

        GiftTasteResult tasteResult = getGiftTasteForThisItem(held, npcId);
        GiftTaste taste = tasteResult.taste();
        int finalDelta = giftFriendshipDelta(held, taste, birthdayMul);

        // SDV parity: gifting Dwarf without translation guide → friendship delta is 0
        boolean dwarfNoUnderstand = npcId.equals("dwarf")
            && (Object) player instanceof ServerPlayer sp
            && !com.stardew.craft.shop.DwarfService.canUnderstandDwarves(sp);
        if (dwarfNoUnderstand && finalDelta > 0) {
            finalDelta = 0;
        }

        finalDelta = BookPowerEffects.applyFriendshipGain(PlayerDataManager.getPlayerData(player), finalDelta);
        state.addPoints(finalDelta, getMaxFriendshipPointsFor(npcId, state));
        com.stardew.craft.player.PlayerStardewData playerData = PlayerDataManager.getPlayerData(player);
        playerData.revealGiftTaste(
                npcId, VanillaGiftTasteResolver.objectToken(held));
        // StardropTea does NOT count toward daily/weekly gift limits (vanilla parity)
        if (!stardropTea) {
            state.applyGiftCounters(dayContext.dayKey(), dayContext.weekKey());
        }
        PlayerStardewDataAPI.recordGiftGiven(player);
        respondToDatingGift(player, npcId, state, birthday, dayContext);

        if (!player.getAbilities().instabuild) {
            held.shrink(1);
        }
        if (taste == GiftTaste.LOVED && !isStardropTea(giftSnapshot)) com.stardew.craft.specialorder.QiChallengeOrders.recordLovedGift(player);

        player.playNotifySound(com.stardew.craft.sound.ModSounds.GIVE_GIFT.get(),
                net.minecraft.sounds.SoundSource.PLAYERS, 1.0F, 1.0F);
        broadcastGiftEmote(npcEntity, taste, giftSnapshot);

        String responseText = npcId.equals("krobus") && dayContext.weekdayShort().equals("Fri")
                ? "stardewcraft.npc.krobus.fri"
                : buildGiftResponseText(player, npcId, giftSnapshot, taste, birthday, finalDelta);
        // SDV parity: Dwarf gift response garble flag — applied client-side after translation
        return new GiftProcessResult(
                responseText,
                giftSnapshot,
                com.stardew.craft.api.v1.npc.StardewNpcGifts.Status.ACCEPTED,
                taste,
                tasteResult.source(),
                birthday,
                finalDelta,
                Math.max(0, state.points()));
    }

    private static void respondToDatingGift(ServerPlayer player, String recipient,
                                            NpcFriendshipDataManager.FriendshipState relationship,
                                            boolean birthday, DayContext day) {
        if (birthday || !relationship.isDating() || !isDatableNpc(recipient)) return;
        var friends = NpcFriendshipDataManager.get(player.serverLevel());
        var spouse = friends.committedPartner(player.getUUID());
        if (spouse == null || spouse.equals(recipient)) return;
        var spouseState = friends.get(player.getUUID(), spouse);
        if (spouseState.isRoommate()) return;
        var spouseProfile = NpcDataRegistry.capabilities().get(spouse);
        var recipientProfile = NpcDataRegistry.capabilities().get(recipient);
        if (spouseProfile == null || recipientProfile == null || spouseProfile.gender() != recipientProfile.gender()) return;
        double chance = .30 - PlayerStardewDataAPI.getLuckLevel(player) / 100.0 - PlayerStardewDataAPI.getDailyLuck(player);
        if (player.getRandom().nextDouble() >= chance) return;
        spouseState.addPoints(-30, getMaxFriendshipPointsFor(spouse,spouseState));
        var line = Component.translatable("stardewcraft.family.jealous", Component.translatable("entity.stardewcraft.npc." + recipient));
        String source = Component.Serializer.toJson(line);
        NpcDialogueEventData.get(player.server).replaceCurrentDialogue(player.getUUID(),spouse,
                new NpcDialoguePart(source,0,3).reference());
        syncFriendshipStatus(player,spouse,spouseState,day);
    }

    static boolean weeklyGiftLimitBlocks(int giftsThisWeek, boolean birthday) {
        // NPC.tryToReceiveActiveObject: birthdays bypass GiftsThisWeek < 2,
        // while the separate GiftsToday check still applies.
        return giftsThisWeek >= 2 && !birthday;
    }

    private static com.stardew.craft.api.v1.npc.StardewNpcFriendshipSnapshot
            friendshipSnapshot(
                    NpcFriendshipDataManager.FriendshipState state
            ) {
        return new com.stardew.craft.api.v1.npc.StardewNpcFriendshipSnapshot(
                Math.max(0, state.points()),
                Math.max(0, state.giftsThisWeek()),
                state.lastGiftDayKey(),
                state.lastGiftWeekKey(),
                state.lastTalkDayKey(),
                state.firstMetDayKey(),
                state.dialogueDayKey(),
                Math.max(0, state.dialogueInteractionsToday()));
    }

    /** Read-only gift taste for display layers: 0 loved, 1 liked, 2 neutral, 3 disliked, 4 hated. */
    public static int giftTasteOrdinalForDisplay(ItemStack held, String npcId) {
        return getGiftTasteForThisItem(held, npcId).taste().ordinal();
    }

    private static GiftTasteResult getGiftTasteForThisItem(ItemStack held, String npcId) {
        String key = normalizeItemId(held);
        if (STARDROP_TEA_ID.equals(key)) {
            return new GiftTasteResult(GiftTaste.LOVED, "stardrop_tea_special");
        }


        // 1. NPC-specific item match (highest priority)
        JsonObject npcTastes = NpcDataRegistry.tastes().get(npcId);
        GiftTaste npcResult = findTasteInTable(npcTastes, key);
        if (npcResult != null) {
            return new GiftTasteResult(npcResult, "npc");
        }

        // 2. NPC-specific category match
        String itemCategory = resolveItemCategory(held);
        if (itemCategory != null) {
            GiftTaste npcCatResult = findTasteByCategory(npcTastes, itemCategory);
            if (npcCatResult != null) {
                return new GiftTasteResult(npcCatResult, "npc-category");
            }
        }

        if (npcTastes != null && npcTastes.has("use_vanilla_tastes") && npcTastes.get("use_vanilla_tastes").getAsBoolean()) {
            var original = VanillaGiftTasteResolver.resolve(held, npcId);
            if (original != null) return new GiftTasteResult(fromVanillaTaste(original.taste()), original.source());
        }

        // 3. Universal item match
        JsonObject universalTastes = NpcDataRegistry.tastes().get("universal");
        GiftTaste universalResult = findTasteInTable(universalTastes, key);
        if (universalResult != null) {
            return new GiftTasteResult(universalResult, "universal");
        }

        // 4. Universal category match
        if (itemCategory != null) {
            GiftTaste univCatResult = findTasteByCategory(universalTastes, itemCategory);
            if (univCatResult != null) {
                return new GiftTasteResult(univCatResult, "universal-category");
            }
        }

        VanillaGiftTasteResolver.Result vanillaResult = VanillaGiftTasteResolver.resolve(held, npcId);
        if (vanillaResult != null) {
            return new GiftTasteResult(fromVanillaTaste(vanillaResult.taste()), vanillaResult.source());
        }

        return new GiftTasteResult(GiftTaste.NEUTRAL, "fallback-neutral");
    }

    private static GiftTaste fromVanillaTaste(VanillaGiftTasteResolver.Taste taste) {
        return switch (taste) {
            case LOVED -> GiftTaste.LOVED;
            case LIKED -> GiftTaste.LIKED;
            case NEUTRAL -> GiftTaste.NEUTRAL;
            case DISLIKED -> GiftTaste.DISLIKED;
            case HATED -> GiftTaste.HATED;
        };
    }

    private static GiftTaste findTasteInTable(JsonObject tastes, String key) {
        if (containsTaste(tastes, "loved", key)) {
            return GiftTaste.LOVED;
        }
        if (containsTaste(tastes, "liked", key)) {
            return GiftTaste.LIKED;
        }
        if (containsTaste(tastes, "neutral", key)) {
            return GiftTaste.NEUTRAL;
        }
        if (containsTaste(tastes, "disliked", key)) {
            return GiftTaste.DISLIKED;
        }
        if (containsTaste(tastes, "hated", key)) {
            return GiftTaste.HATED;
        }
        return null;
    }

    private static boolean containsTaste(JsonObject tastes, String category, String itemId) {
        if (tastes == null || !tastes.has(category) || !tastes.get(category).isJsonArray()) {
            return false;
        }
        JsonArray arr = tastes.getAsJsonArray(category);
        for (JsonElement el : arr) {
            if (el.isJsonPrimitive() && itemId.equals(el.getAsString().toLowerCase(Locale.ROOT))) {
                return true;
            }
        }
        return false;
    }

    /**
     * Check taste table for category-based entries.
     * Checks "loved_categories", "liked_categories", etc. arrays against the item's category tag.
     */
    private static GiftTaste findTasteByCategory(JsonObject tastes, String category) {
        if (tastes == null || category == null) {
            return null;
        }
        if (containsTaste(tastes, "loved_categories", category)) return GiftTaste.LOVED;
        if (containsTaste(tastes, "hated_categories", category)) return GiftTaste.HATED;
        if (containsTaste(tastes, "liked_categories", category)) return GiftTaste.LIKED;
        if (containsTaste(tastes, "disliked_categories", category)) return GiftTaste.DISLIKED;
        if (containsTaste(tastes, "neutral_categories", category)) return GiftTaste.NEUTRAL;
        return null;
    }

    /**
     * Resolve item category from NBT custom data tag "StardewCategory".
     * Returns a lowercase category string (e.g. "fish", "gem", "cooking", "archaeology")
     * or null if no category is set.
     */
    private static String resolveItemCategory(ItemStack held) {
        if (held.isEmpty()) return null;
        com.stardew.craft.port.net.minecraft.world.item.component.CustomData customData =
            PortItemData.getOrDefault(held, com.stardew.craft.port.net.minecraft.core.component.DataComponents.CUSTOM_DATA,
                              com.stardew.craft.port.net.minecraft.world.item.component.CustomData.EMPTY);
        net.minecraft.nbt.CompoundTag tag = customData.copyTag();
        if (tag.contains("StardewCategory")) {
            String cat = tag.getString("StardewCategory");
            return (cat != null && !cat.isBlank()) ? cat.toLowerCase(Locale.ROOT) : null;
        }
        return null;
    }

    private static void faceForConversation(StardewNpcEntity npc, ServerPlayer player, Runnable showDialogue) {
        // Character.faceTowardFarmerForPeriod leaves a stationary sprite animation playing.
        if (npc.continuesActivityDuringConversation()) {
            showDialogue.run();
        } else {
            npc.facePlayerTemporarily(player, 60, showDialogue);
        }
    }

    private static String resolveScheduleDialogue(ServerPlayer player, ServerLevel level, StardewNpcEntity npc, String npcId) {
        NpcRuntimeState runtimeState = NpcRuntimeDataManager.get(level).states().get(npcId);
        if (runtimeState == null || SpousePatio.POINT.equals(runtimeState.namedPointId())) {
            return "";
        }
        var resortGuest = ResortGuest.of(npcId);
        boolean onHoliday = resortGuest != null && "island".equals(runtimeState.activeScheduleKey())
                && com.stardew.craft.gingerisland.IslandClimate.contains(level.dimension(),npc.blockPosition());
        var dialogueSheet = onHoliday ? NpcDataRegistry.dialogues().get(npcId) : null;
        var resortEntries = dialogueSheet != null && dialogueSheet.has("entries")
                ? dialogueSheet.getAsJsonObject("entries") : new JsonObject();
        String beachGreeting = resortEntries.has("Resort") ? resortEntries.get("Resort").getAsString() : "";
        if (onHoliday) {
            int minutes = com.stardew.craft.time.StardewTimeManager.get().getCurrentTime();
            if (minutes >= 1080 && resortEntries.has("Resort_Leaving")) return resortEntries.get("Resort_Leaving").getAsString();
            if (minutes < 720 || resortGuest.hasIslandAttire(level, npcId) && !npc.wearsBeachAttire() && minutes < 1050)
                return resortEntries.has("Resort_Entering") ? resortEntries.get("Resort_Entering").getAsString() : beachGreeting;
        }
        String behavior = runtimeState.routeBehaviorToken();
        String prefix = "dialogue:";
        if (behavior == null) return beachGreeting;
        var event = npc.getScheduleActivityEvent();
        var activity = NpcActivityCatalog.find(npcId, behavior);
        boolean performing = activity != null && activityDialogueReady(event, activity.id(),
                runtimeState.namedPointId(), level.getGameTime());
        for (String token : behavior.split(" ")) {
            if (!token.startsWith(prefix)) continue;
            if (activity != null ? !performing : !NpcCentralMovementService.hasReachedScheduleTarget(level, npc, runtimeState))
                return beachGreeting;
            String line = resolveScheduleLine(player, token.substring(prefix.length()));
            return line.isBlank() ? beachGreeting : line;
        }
        if (com.stardew.craft.farm.FarmhouseUpgrades.ROBIN_WORK_POINT.equals(runtimeState.namedPointId())) {
            var work = com.stardew.craft.farm.FarmhouseUpgrades.activeRobinWork(level);
            if (work == null || npc.position().distanceToSqr(work.position()) > .01) return beachGreeting;
            return work.daysLeft() == 1 ? "stardewcraft.robin.construction.tomorrow"
                    : "stardewcraft.robin.construction.working";
        }
        if (performing && !activity.dialogue().isBlank()) return resolveScheduleLine(player, activity.dialogue());
        return beachGreeting;
    }

    static boolean activityDialogueReady(net.minecraft.nbt.CompoundTag event, String definition, String point, long now) {
        return definition.equals(event.getString("definition")) && point.equals(event.getString("point"))
                && !event.contains("exit") && now - event.getLong("start") >= event.getInt("enterTicks");
    }

    private static String nextScheduleDialogue(ServerPlayer player, String npcId, String line) {
        if (line.isEmpty()) return line;
        var first = NpcDialoguePart.parse(line);
        String checkpoint = "";
        // The resort saves the chosen translation key with the day's activity.
        String prefix = "stardewcraft.npc." + npcId + ".";
        if (line.startsWith(prefix + "resort")) {
            var sheet = NpcDataRegistry.dialogues().get(npcId);
            if (sheet == null || !(sheet.get("interactions") instanceof JsonObject sequences)) return line;
            String key = findKeyCaseInsensitive(sequences, line.substring(prefix.length()));
            if (key == null) return line;
            first = new NpcDialoguePart(line, 0, sequences.getAsJsonObject(key).get("count").getAsInt());
            var state = NpcRuntimeDataManager.get(player.serverLevel()).states().get(npcId);
            if (state != null) checkpoint = "/" + state.scheduleCheckpoint();
        }
        if (first == null) return line;
        var runtime = NpcRuntimeDataManager.get(player.serverLevel()).states().get(npcId);
        if (runtime != null && runtime.activeScheduleKey().startsWith("marriage")) {
            // The same line can start a fresh conversation at several stops on a single outing.
            checkpoint = "/" + runtime.scheduleNodeIndex();
        }
        String route = npcId + "/schedule/" + first.translationKey() + checkpoint;
        var events = NpcDialogueEventData.get(player.server);
        String continuation = events.takeQueuedDialogue(player.getUUID(), route);
        if (!continuation.isEmpty()) return continuation;
        var next = first.next();
        if (next != null) events.queueDialogue(player.getUUID(), route, next.reference());
        return first.reference();
    }

    private static String resolveScheduleLine(ServerPlayer player, String value) {
        if (!value.startsWith(NpcScheduleDialogueSource.PREFIX)) return value;
        String text = NpcScheduleDialogueSource.resolve(value, player.getLanguage());
        if (text.isBlank()) return "";
        String encoded = OpenNpcDialogueScreenPayload.directText(text);
        return encoded.length() <= 32767 ? encoded : "";
    }

    static String groupDatingKey(ServerPlayer player, String npcId, NpcDialogueEventData topics, boolean cold) {
        String prefix = cold ? "dumped_" : "secondChance_";
        for (String group : java.util.List.of("Girls", "Guys")) {
            String key = prefix + group;
            if (topics.activeKeys(player.getUUID(), npcId).contains(key)
                    && resolveDialogueTextByKey(dialogueSheet(player, npcId), key, currentDayKey()) != null) return key;
        }
        return null;
    }

    private static boolean tryGroupDatingReaction(ServerPlayer player, StardewNpcEntity npc,
                                                  NpcFriendshipDataManager.FriendshipState state, DayContext day,
                                                  NpcDialogueEventData topics) {
        var id = player.getUUID();
        String npcId = npc.getNpcId();
        String refusal = groupDatingKey(player, npcId, topics, true);
        boolean cold = refusal != null;
        String key = cold ? refusal : groupDatingKey(player, npcId, topics, false);
        if (key == null) return false;
        if (WeatherManager.isGreenRainAt(player.serverLevel(), npc.blockPosition())) return false;
        String text = resolveDialogueTextByKey(dialogueSheet(player, npcId), key, day.dayKey());
        if (text == null) return false;
        faceForConversation(npc, player, () -> {
            if (currentDayKey() != day.dayKey() || !topics.activeKeys(id, npcId).contains(key)) return;
            if (!cold) topics.markConsumed(id, npcId, key);
            grantConversationFriendship(npcId, state, day, text, player);
            NpcFriendshipDataManager.get(player.serverLevel()).setDirty();
            NpcFriendshipRewardService.applyEligibleRewards(player, npcId, state.points());
            syncFriendshipStatus(player, npcId, state, day);
            com.stardew.craft.quest.StardewQuestEvents.fireNpcSocialized(player, npcId);
            sendDialoguePacket(player, npcId, text, state.points());
        });
        return true;
    }

    private static String datingTopic(String npcId) {
        return "dating_" + Character.toUpperCase(npcId.charAt(0)) + npcId.substring(1);
    }

    static String engagementDialogue(JsonObject sheet, int variant) {
        if (sheet == null || !sheet.has("engagement") || !sheet.get("engagement").isJsonArray()) return null;
        var entries = sheet.getAsJsonArray("engagement");
        return variant < entries.size() && entries.get(variant).isJsonPrimitive() ? entries.get(variant).getAsString() : null;
    }

    // A personal dating topic may replace the bouquet continuation after today's greeting.
    private static boolean tryDatingReaction(ServerPlayer player, StardewNpcEntity npc,
                                                NpcFriendshipDataManager.FriendshipState state, DayContext day,
                                                NpcDialogueEventData topics) {
        var id = player.getUUID();
        String npcId = npc.getNpcId();
        String topic = datingTopic(npcId);
        if (WeatherManager.isGreenRainAt(player.serverLevel(), npc.blockPosition())) return false;
        String queued = topics.peekQueuedDialogue(id, npcId);
        var part = NpcDialoguePart.parse(queued);
        if (!queued.isEmpty() && (part == null || !part.translationKey().startsWith("stardewcraft.bouquet.line_"))) {
            return false;
        }

        for (String key : topics.activeKeys(id, npcId)) {
            if (!key.equals(topic) && !key.equals(topic + "_memory_oneday")) continue;
            String text = resolveDialogueTextByKey(dialogueSheet(player, npcId), key, day.dayKey());
            if (text == null) continue;
            faceForConversation(npc, player, () -> {
                // A turn can be interrupted or queue two clicks before it finishes.
                if (!state.isDating() || currentDayKey() != day.dayKey() || !topics.activeKeys(id, npcId).contains(key)) return;
                topics.markConsumed(id, npcId, key);
                if (!queued.isEmpty() && queued.equals(topics.peekQueuedDialogue(id, npcId))) topics.clearQueuedDialogue(id, npcId);
                grantConversationFriendship(npcId, state, day, text, player);
                NpcFriendshipDataManager.get(player.serverLevel()).setDirty();
                NpcFriendshipRewardService.applyEligibleRewards(player, npcId, state.points());
                syncFriendshipStatus(player, npcId, state, day);
                com.stardew.craft.quest.StardewQuestEvents.fireNpcSocialized(player, npcId);
                sendDialoguePacket(player, npcId, text, state.points());
            });
            return true;
        }
        return false;
    }

    private static JsonObject dialogueSheet(ServerPlayer player, String npcId) {
        var sheet = NpcDataRegistry.dialogues().get(npcId);
        if ("leo".equals(npcId) && sheet != null && sheet.has("mainland")
                && com.stardew.craft.gingerisland.LeoMainlandArrival.hasDeparted(player.serverLevel())) {
            return sheet.getAsJsonObject("mainland");
        }
        return sheet;
    }

    private static String loadCurrentDialogue(ServerPlayer player,
                                              String npcId,
                                              NpcFriendshipDataManager.FriendshipState state,
                                              DayContext dayContext) {
        JsonObject dialogueRoot = dialogueSheet(player, npcId);
        if (dialogueRoot == null) {
            return "...";
        }
        int hearts = Math.max(0, Math.min(14, state.points() / POINTS_PER_HEART));
        NpcRuntimeState runtimeState = NpcRuntimeDataManager.get(player.serverLevel())
                .states().get(npcId);
        String locationName = runtimeState == null ? "" : runtimeState.locationName();
        int tileX = runtimeState == null ? 0 : runtimeState.tileX();
        int tileY = runtimeState == null ? 0 : runtimeState.tileY();
        String weather = dayContext.weatherLower();
        boolean greenRain = WeatherManager.isGreenRainAt(player.serverLevel(), player.blockPosition());
        boolean raining = weather.equals("rain") || weather.equals("storm");
        com.stardew.craft.util.StardewDeterministicRandom dailyRandom = vanillaDialogueRandom(
                player.serverLevel(), dayContext.dayKey(), tileX, tileY);
        // NPC.loadCurrentDialogue consumes the gossip roll before choosing engagement or rain dialogue.
        dailyRandom.nextDouble();
        if (!greenRain && state.weddingDay() > 0 && !state.isMarried()) {
            String line = engagementDialogue(dialogueRoot, dailyRandom.nextInt(2));
            if (line != null) {
                var first = NpcDialoguePart.parse(line);
                if (first != null && first.next() != null)
                    NpcDialogueEventData.get(player.server).queueDialogue(player.getUUID(), npcId, first.next().reference());
                return line;
            }
        }
        if (state.isDivorced()) {
            String line = resolveDialogueTextByKey(dialogueRoot,"divorced",dayContext.dayKey());
            if (line != null) {
                var first = NpcDialoguePart.parse(line);
                if (first != null && first.next() != null)
                    NpcDialogueEventData.get(player.server).queueDialogue(player.getUUID(),npcId,first.next().reference());
                return line;
            }
        }
        var playerData = com.stardew.craft.player.PlayerDataManager.getPlayerData(player);
        boolean useRainDialogue = raining
                && dailyRandom.nextDouble() < 0.5D
                && !(npcId.equals("krobus") && dayContext.weekdayShort().equals("Fri"))
                && !(npcId.equals("penny") && playerData.hasMailFlag("pamHouseUpgrade"))
                && !(npcId.equals("emily")
                        && dayContext.seasonLower().equals("fall")
                        && dayContext.dayInSeason() == 15);
        boolean communityCenterAccessible = com.stardew.craft.cutscene.server.EventSeenData.get(player.serverLevel())
                .hasSeen(player.getUUID(), OpenNpcDialogueScreenPayload.CC_OPEN_EVENT_ID);
        boolean isFirstMeeting = state.lastTalkDayKey() == Integer.MIN_VALUE;
        NpcDialogueEventData dialogueEvents = NpcDialogueEventData.get(player.getServer());
        // Save migration: events watched before this vanilla dialogue-event
        // ledger existed must still produce their NPC reactions exactly once.
        for (String seenEvent : com.stardew.craft.cutscene.server.EventSeenData
                .get(player.serverLevel())
                .getSeenEvents(player.getUUID())) {
            dialogueEvents.activateEventSeen(player.getUUID(), seenEvent);
        }
        NpcDialogueResolver.Context context = new NpcDialogueResolver.Context(
                npcId,
                dayContext.dayInSeason(),
                dayContext.dayKey(),
                StardewTimeManager.get().getCurrentYear(),
                dayContext.seasonLower(),
                dayContext.weekdayShort(),
                hearts,
                isFirstMeeting,
                greenRain,
                raining,
                useRainDialogue,
                locationName,
                tileX,
                tileY,
                playerData.hasMailFlag("pamHouseUpgrade"),
                communityCenterAccessible,
                dialogueEvents.activeKeys(player.getUUID(), npcId));
        NpcDialogueResolver.Selection selection = NpcDialogueResolver.select(
                dialogueRoot,
                NpcDataRegistry.dialogues().get("rainy"),
                context);
        if (selection.source() == NpcDialogueResolver.Source.ACTIVE_EVENT && !"dumped_Guys".equals(selection.key()) && !"dumped_Girls".equals(selection.key())) {
            dialogueEvents.markConsumed(player.getUUID(), npcId, selection.key());
        }
        if (selection.present() && dialogueRoot.get("interactions") instanceof JsonObject interactions
                && interactions.get(selection.key()) instanceof JsonObject sequence) {
            String line = selection.text();
            if (sequence.has("weekly_alternatives")) {
                var alternatives = sequence.getAsJsonArray("weekly_alternatives");
                int week = Math.max(1, dayContext.dayKey()) / 7;
                sequence = alternatives.get(week % alternatives.size()).getAsJsonObject();
            } else if (sequence.has("player_relationship")) {
                var branches = sequence.getAsJsonObject("player_relationship");
                boolean married = NpcFriendshipDataManager.get(player.serverLevel()).hasMarriedPartner(player.getUUID());
                sequence = branches.getAsJsonObject(married ? "married" : "unmarried");
            } else if (sequence.has("farm_mail") || sequence.has("world_mail")) {
                boolean received = sequence.has("farm_mail")
                        ? com.stardew.craft.communitycenter.state.CCStoryFlags.farmHasFlag(player, sequence.get("farm_mail").getAsString())
                        : com.stardew.craft.communitycenter.state.CCStoryFlags.anyPlayerHasFlag(sequence.get("world_mail").getAsString());
                sequence = sequence.getAsJsonObject(received ? "received" : "missing");
            } else if (sequence.has("event_seen_any")) {
                boolean seen = com.stardew.craft.cutscene.server.EventSeenData.get(player.serverLevel())
                        .hasAnyPlayerSeen(sequence.get("event_seen_any").getAsString());
                sequence = sequence.getAsJsonObject(seen ? "seen" : "unseen");
            } else if (sequence.has("married_npc")) {
                // The original "any" query includes other farmers and excludes engagements.
                boolean married = NpcFriendshipDataManager.get(player.serverLevel())
                        .isMarriedToOther(null, sequence.get("married_npc").getAsString());
                sequence = sequence.getAsJsonObject(married ? "married" : "unmarried");
            }
            if (sequence.has("text")) line = sequence.get("text").getAsString();
            int count = sequence.get("count").getAsInt();
            int index = 0;
            if (sequence.has("first_time_flag")) {
                String flag = sequence.get("first_time_flag").getAsString();
                if (playerData.hasMailFlag(flag)) {
                    index = 1;
                } else {
                    playerData.addMailFlag(flag);
                    com.stardew.craft.player.PlayerDataEventHandler.syncPlayerData(player, playerData);
                    count = 1;
                }
            }
            var part = new NpcDialoguePart(line, index, count);
            var next = part.next();
            if (next != null) dialogueEvents.queueDialogue(player.getUUID(), npcId, next.reference());
            return part.reference();
        }
        // The original $e ends this interaction. Its next line belongs to a
        // second talk with the same player that day, with no extra friendship.
        if (selection.present() && dialogueRoot.get("next_interaction") instanceof JsonObject followUps
                && followUps.get(selection.key()) instanceof com.google.gson.JsonPrimitive next && next.isString()) {
            dialogueEvents.queueDialogue(player.getUUID(), npcId, next.getAsString());
        }
        return selection.present() ? selection.text() : "...";
    }

    private static com.stardew.craft.util.StardewDeterministicRandom vanillaDialogueRandom(
            ServerLevel level,
            int dayKey,
            int tileX,
            int tileY
    ) {
        long daysPlayed = Math.max(0L, dayKey - 1L);
        // Utility.CreateDaySaveRandom(DaysPlayed * 77,
        //     2 + defaultPosition.X * 77, defaultPosition.Y * 777)
        return com.stardew.craft.util.StardewDeterministicRandom.create(
                daysPlayed,
                level.getSeed() / 2L,
                daysPlayed * 77L,
                2L + (long) tileX * 77L,
                (long) tileY * 777L);
    }

    private static String buildGiftResponseText(ServerPlayer player, String npcId,
                                                ItemStack held,
                                                GiftTaste taste,
                                                boolean birthday,
                                                int finalDelta) {
        JsonObject dialogueRoot = dialogueSheet(player, npcId);
        NpcCapabilityProfile profile = NpcDataRegistry.capabilities().get(npcId);
        int manners = com.stardew.craft.api.v1.npc.StardewNpcProfiles.resolve(npcId)
                .map(definition -> definition.profile().manners())
                .orElse(profile != null
                        ? profile.manners()
                        : NpcCapabilityProfile.MANNERS_NEUTRAL);

        String dialoguePrefix = birthday ? "AcceptBirthdayGift" : "AcceptGift";
        String specificDialogue = resolveGiftDialogueText(
                dialogueRoot,
                dialoguePrefix,
                qualifiedGiftId(held),
                VanillaGiftTasteResolver.contextTags(held),
                taste,
                currentDayKey());
        if (specificDialogue != null && !specificDialogue.isBlank()) {
            if (taste == GiftTaste.HATED || taste == GiftTaste.DISLIKED) return "$s" + specificDialogue;
            if (isStardropTea(held) || (birthday && (taste == GiftTaste.LOVED || taste == GiftTaste.LIKED))) {
                return "$h" + specificDialogue;
            }
            return specificDialogue;
        }

        if (birthday) {
            // Personality-branched birthday responses (vanilla NPC.cs parity)
            boolean positive = (taste == GiftTaste.LOVED || taste == GiftTaste.LIKED);
            boolean negative = (taste == GiftTaste.DISLIKED || taste == GiftTaste.HATED);

            if (positive) {
                String variant = player.getRandom().nextBoolean() ? "_alt" : "";
                String base = manners == NpcCapabilityProfile.MANNERS_RUDE ? "positive_rude" : "positive";
                return "$h" + "stardewcraft.npc.generic.birthday." + base + variant;
            }
            if (negative) {
                return manners == NpcCapabilityProfile.MANNERS_RUDE
                        ? "$sstardewcraft.npc.generic.birthday.negative_rude"
                        : "$sstardewcraft.npc.generic.birthday.negative";
            }
            // Neutral birthday
            if (manners == NpcCapabilityProfile.MANNERS_RUDE) {
                return "stardewcraft.npc.generic.birthday.neutral_rude";
            }
            return "stardewcraft.npc.generic.birthday.neutral";
        }

        // NPC-specific taste response messages from taste data (vanilla parity)
        String tasteMsg = findNpcTasteMessage(player, npcId, taste);
        if (tasteMsg != null && !tasteMsg.isBlank()) {
            String emotionPrefix = switch (taste) {
                case LOVED, LIKED -> "$h";
                case HATED, DISLIKED -> "$s";
                case NEUTRAL -> "";
            };
            return emotionPrefix + tasteMsg;
        }

        // Generic fallback with portrait emotion tags
        return switch (taste) {
            case LOVED -> "$h" + "stardewcraft.npc.generic.gift.loved";
            case LIKED -> "$h" + "stardewcraft.npc.generic.gift.liked";
            case NEUTRAL -> "stardewcraft.npc.generic.gift.neutral";
            case DISLIKED -> "$s" + "stardewcraft.npc.generic.gift.disliked";
            case HATED -> "$s" + "stardewcraft.npc.generic.gift.hated";
        };
    }

    /** Mirrors NPC.GetGiftReaction's item, taste/context-tag, tag, and taste key priority. */
    static String resolveGiftDialogueText(
            JsonObject dialogueRoot,
            String prefix,
            String qualifiedItemId,
            Set<String> contextTags,
            GiftTaste taste,
            int dayKey
    ) {
        if (dialogueRoot == null || prefix == null || prefix.isBlank()) {
            return null;
        }
        if (qualifiedItemId != null && !qualifiedItemId.isBlank()) {
            String exact = resolveDialogueTextByKey(
                    dialogueRoot, prefix + "_" + qualifiedItemId, dayKey);
            if (exact != null && !exact.isBlank()) {
                return exact;
            }
        }

        Set<String> tags = contextTags == null ? Set.of() : contextTags;
        for (String tag : tags) {
            for (String tasteLabel : giftTasteDialogueLabels(taste)) {
                String taggedTaste = resolveDialogueTextByKey(
                        dialogueRoot, prefix + "_" + tasteLabel + "_" + tag, dayKey);
                if (taggedTaste != null && !taggedTaste.isBlank()) {
                    return taggedTaste;
                }
            }
        }
        for (String tag : tags) {
            String tagged = resolveDialogueTextByKey(dialogueRoot, prefix + "_" + tag, dayKey);
            if (tagged != null && !tagged.isBlank()) {
                return tagged;
            }
        }
        for (String tasteLabel : giftTasteDialogueLabels(taste)) {
            String tasteDialogue = resolveDialogueTextByKey(
                    dialogueRoot, prefix + "_" + tasteLabel, dayKey);
            if (tasteDialogue != null && !tasteDialogue.isBlank()) {
                return tasteDialogue;
            }
        }
        return resolveDialogueTextByKey(dialogueRoot, prefix, dayKey);
    }

    private static List<String> giftTasteDialogueLabels(GiftTaste taste) {
        if (taste == null) {
            return List.of("Neutral", "Positive");
        }
        return switch (taste) {
            case LOVED -> List.of("Loved", "Positive");
            case LIKED -> List.of("Liked", "Positive");
            case NEUTRAL -> List.of("Neutral", "Positive");
            case DISLIKED -> List.of("Disliked", "Negative");
            case HATED -> List.of("Hated", "Negative");
        };
    }

    /**
     * Look up NPC-specific taste response message from the taste data table.
     * Vanilla NPCGiftTastes stores per-NPC messages for each taste level.
     * Our taste JSON supports optional "loved_msg", "liked_msg", "neutral_msg", "disliked_msg", "hated_msg" fields.
     */
    private static String findNpcTasteMessage(ServerPlayer player, String npcId, GiftTaste taste) {
        JsonObject npcTastes = NpcDataRegistry.tastes().get(npcId);
        if (npcTastes == null) {
            return null;
        }
        String msgKey = switch (taste) {
            case LOVED -> "loved_msg";
            case LIKED -> "liked_msg";
            case NEUTRAL -> "neutral_msg";
            case DISLIKED -> "disliked_msg";
            case HATED -> "hated_msg";
        };
        if (npcTastes.has(msgKey) && npcTastes.get(msgKey).isJsonPrimitive()) {
            String msg = npcTastes.get(msgKey).getAsString();
            if (!msg.isBlank()) {
                // Wrap in translatable with NPC-specific key
                String langKey = "stardewcraft.npc." + npcId + ".gift_taste." + taste.name().toLowerCase(Locale.ROOT);
                int count = msg.split(java.util.regex.Pattern.quote("#$e#"), -1).length;
                if (count > 1) {
                    var first = new NpcDialoguePart(langKey, 0, count);
                    NpcDialogueEventData.get(player.server).queueGiftDialogue(player.getUUID(), npcId, first.next().reference());
                    return first.reference();
                }
                return langKey;
            }
        }
        return null;
    }

    /**
     * Broadcast an emote bubble above the NPC entity based on gift taste.
     * Stardrop tea → note(56), loved → heart(20), hated → angry(12);
     * liked / disliked / neutral → no emote.
     */
    private static void broadcastGiftEmote(
            net.minecraft.world.entity.Entity npcEntity,
            GiftTaste taste,
            ItemStack gift
    ) {
        EmoteType emote = isStardropTea(gift) ? EmoteCatalog.byId("note") : switch (taste) {
            case LOVED -> EmoteCatalog.byId("heart");
            case HATED -> EmoteCatalog.byId("angry");
            case LIKED, DISLIKED, NEUTRAL -> null;
        };
        if (emote != null) {
            int baseIndex = EmoteCatalog.getBubbleBaseIndex(emote);
            PacketDistributor.sendToAllPlayers(new EmoteBroadcastPayload(npcEntity.getId(), baseIndex));
        }
    }

    static int giftFriendshipDelta(ItemStack gift, GiftTaste taste, float occasionMultiplier) {
        if (isStardropTea(gift)) {
            return Math.min(750, (int) (250 * occasionMultiplier));
        }
        return switch (taste) {
            case LOVED -> (int) (80 * occasionMultiplier * qualityMultiplier(gift));
            case LIKED -> (int) (45 * occasionMultiplier * qualityMultiplier(gift));
            case NEUTRAL -> (int) (20 * occasionMultiplier);
            case DISLIKED -> (int) (-20 * occasionMultiplier);
            case HATED -> (int) (-40 * occasionMultiplier);
        };
    }

    private static float qualityMultiplier(ItemStack held) {
        if (held.isEmpty()) return 1f;
        com.stardew.craft.port.net.minecraft.world.item.component.CustomData customData =
            PortItemData.getOrDefault(held, com.stardew.craft.port.net.minecraft.core.component.DataComponents.CUSTOM_DATA,
                              com.stardew.craft.port.net.minecraft.world.item.component.CustomData.EMPTY);
        net.minecraft.nbt.CompoundTag tag = customData.copyTag();
        if (tag.contains(QualityHelper.QUALITY_NBT_KEY)) {
            return switch (tag.getInt(QualityHelper.QUALITY_NBT_KEY)) {
                case QualityHelper.SILVER -> 1.1F;
                case QualityHelper.GOLD -> 1.25F;
                case QualityHelper.IRIDIUM -> 1.5F;
                default -> 1F;
            };
        }
        // Older stacks may carry Stardew's raw quality number (iridium = 4).
        return switch (tag.getInt("StardewQuality")) {
            case 1 -> 1.1F;
            case 2 -> 1.25F;
            case 4 -> 1.5F;
            default -> 1F;
        };
    }

    private static String resolveDialogueTextByKey(JsonObject root, String key, int dayKey) {
        if (root == null || key == null || key.isBlank()) {
            return null;
        }
        JsonObject scope = dialogueScope(root);
        String actual = findKeyCaseInsensitive(scope, key);
        if (actual == null) {
            return null;
        }
        return pickTextFromEntry(scope.get(actual), dayKey);
    }

    private static JsonObject dialogueScope(JsonObject root) {
        if (root != null && root.has("entries") && root.get("entries").isJsonObject()) {
            return root.getAsJsonObject("entries");
        }
        return root;
    }

    private static String pickTextFromEntry(JsonElement entry, int dayKey) {
        if (entry == null) {
            return null;
        }
        if (entry.isJsonPrimitive()) {
            return entry.getAsString();
        }
        if (entry.isJsonObject()) {
            JsonObject obj = entry.getAsJsonObject();
            if (obj.has("translate") && obj.get("translate").isJsonPrimitive()) {
                return obj.get("translate").getAsString();
            }
            return null;
        }
        if (entry.isJsonArray()) {
            JsonArray arr = entry.getAsJsonArray();
            if (arr.isEmpty()) {
                return null;
            }
            JsonElement el = arr.get(Math.floorMod(dayKey, arr.size()));
            return pickTextFromEntry(el, dayKey);
        }
        return null;
    }

    /**
     * Send dialogue to client. Accepts either a plain translate key or the
     * internal {@code tr::key::base64} format (strips it down to just the key).
     */
    public static void sendDialoguePacket(ServerPlayer player, String npcId, String translateKey, int points) {
        boolean dwarvish = "dwarf".equals(npcId) && !com.stardew.craft.shop.DwarfService.canUnderstandDwarves(player);
        sendDialoguePacket(player, npcId, translateKey, points, dwarvish);
    }

    public static String dialogueEntry(ServerPlayer player, String npcId, String key) {
        return resolveDialogueTextByKey(dialogueSheet(player, npcId), key, StardewTimeManager.get().getAbsoluteDay());
    }

    public static void showInvitationReply(ServerPlayer player, StardewNpcEntity npc, String line) {
        String id = npc.getNpcId();
        int points = NpcFriendshipDataManager.get(player.serverLevel()).getPointsForNpc(player.getUUID(), id);
        faceForConversation(npc, player, () -> sendDialoguePacket(player, id, line, points));
    }

    private static void showDeliveryReply(ServerPlayer player, net.minecraft.world.entity.Entity actor,
            String npcId, com.stardew.craft.quest.StardewQuest quest) {
        int points = NpcFriendshipDataManager.get(player.serverLevel()).getPointsForNpc(player.getUUID(), npcId);
        boolean garbled = npcId.equals("dwarf") && !com.stardew.craft.shop.DwarfService.canUnderstandDwarves(player);
        Runnable reply = () -> sendDialoguePacket(player, npcId, questDeliveryDialogueText(quest), points, garbled);
        if (actor instanceof StardewNpcEntity npc) faceForConversation(npc, player, reply);
        else reply.run();
    }

    private static String questDeliveryDialogueText(com.stardew.craft.quest.StardewQuest quest) {
        String targetMessage = quest != null ? quest.getDeliveryTargetMessage() : "";
        return targetMessage == null || targetMessage.isBlank()
            ? "stardewcraft.npc.generic.quest_delivery_thanks"
            : targetMessage;
    }

    private static void sendDialoguePacket(ServerPlayer player, String npcId, String translateKey, int points, boolean garbleDwarvish) {
        if (translateKey == null || translateKey.isBlank()) {
            translateKey = "...";
        }
        beginDialogueSession(player, npcId);
        boolean servesMilk = "sandy".equals(npcId) && NpcDialoguePart.SANDY_SATURDAY_MILK.reference().equals(translateKey);
        if (servesMilk) NpcGiftReturns.deliver(player, new ResourceLocation("stardewcraft", "milk"));
        com.stardew.craft.npc.runtime.NpcInteractionService.sendDialogue(player,
                new OpenNpcDialogueScreenPayload(
                        npcId,
                        translateKey,
                        points,
                        servesMilk ? "stardewcraft:milk" : "",
                        garbleDwarvish,
                        List.copyOf(NpcDialogueEventData.get(player.getServer())
                                .answeredDialogueIds(player.getUUID()))));
    }

    /**
     * Dialogue.cs {@code $d cc/joja} read event 191393 (community center opening) from the
     * server-side seen-event store, which the client does not mirror. Attach it as markers.
     */
    private static OpenNpcDialogueScreenPayload withWorldStateMarkers(
            ServerPlayer player,
            OpenNpcDialogueScreenPayload payload
    ) {
        var seen = com.stardew.craft.cutscene.server.EventSeenData.get(player.serverLevel());
        List<String> ids = new ArrayList<>(payload.answeredDialogueIds());
        if (seen.hasSeen(player.getUUID(), OpenNpcDialogueScreenPayload.CC_OPEN_EVENT_ID)) {
            ids.add(OpenNpcDialogueScreenPayload.CC_OPEN_SELF_MARKER);
        }
        if (com.stardew.craft.communitycenter.state.CommunityCenterOwnership.hasReopened(player)) {
            ids.add(OpenNpcDialogueScreenPayload.CC_OPEN_ANY_MARKER);
        }
        if (ids.size() == payload.answeredDialogueIds().size()) {
            return payload;
        }
        return new OpenNpcDialogueScreenPayload(payload.npcId(), payload.translateKey(),
                payload.friendshipPoints(), payload.afterCloseItemId(), payload.garbleDwarvish(), ids);
    }

    /** Common server send path, also used by wizard/Joja/shop dialogue adapters. */
    public static void sendDialogue(ServerPlayer player,OpenNpcDialogueScreenPayload payload) {
        BirdieTrades.cancel(player.getUUID());
        beginDialogueSession(player,payload.npcId());
        NpcQuestionAuthority.open(player,payload.npcId(),payload.translateKey());
        PacketDistributor.sendToPlayer(player,withWorldStateMarkers(player,payload));
    }

    public static void handleClientQuestionAnswer(
            ServerPlayer player,
            String npcId,
            String nextDialogueNode,
            int friendshipDelta,
            String answerId
    ) {
        if (npcId == null || npcId.isBlank()) return;
        if (!npcId.equals(ACTIVE_DIALOGUE_NPC_BY_PLAYER.get(player.getUUID()))) return;
        var answer = NpcQuestionAuthority.consume(player,npcId,answerId,friendshipDelta,nextDialogueNode);
        if (answer == null) return;
        friendshipDelta = answer.points();
        nextDialogueNode = answer.next();
        answerId = answer.id();

        if (answerId != null && answerId.matches("[A-Za-z0-9_-]{1,64}")) {
            NpcDialogueEventData.get(player.getServer())
                    .markDialogueAnswer(player.getUUID(), answerId);
        }

        // Wizard tower hub: intercept wizard-specific answer nodes (teleport commands)
        if ("wizard".equals(npcId) && com.stardew.craft.interior.WizardQuestHandler.handleWizardQuestionAnswer(player, nextDialogueNode)) {
            endDialogueSession(player.getUUID(), npcId);
            return;
        }
        // Morris: Yes/No on membership / CD form
        if ("morris".equals(npcId) && com.stardew.craft.joja.MorrisService.handleAnswer(player, nextDialogueNode)) {
            // The first Yes opens a new confirmation. Retain that page's authority;
            // closing the old answer here would silently reject the second Yes.
            if (!NpcQuestionAuthority.hasPending(player, npcId)) {
                endDialogueSession(player.getUUID(), npcId);
            }
            return;
        }

        NpcFriendshipDataManager friendshipManager = NpcFriendshipDataManager.get((net.minecraft.server.level.ServerLevel) player.level());
        NpcFriendshipDataManager.FriendshipState state = friendshipManager.getOrCreate(player.getUUID(), npcId);
        
        if (friendshipDelta != 0) {
            int adjustedDelta = BookPowerEffects.applyFriendshipGain(PlayerDataManager.getPlayerData(player), friendshipDelta);
            state.addPoints(adjustedDelta, getMaxFriendshipPointsFor(npcId, state));
            NpcFriendshipRewardService.applyEligibleRewards(player, npcId, state.points());
            friendshipManager.setDirty();
            DayContext dayContext = currentDayContext((net.minecraft.server.level.ServerLevel) player.level());
            syncFriendshipStatus(player, npcId, state, dayContext);
        }

        if (nextDialogueNode != null
            && nextDialogueNode.startsWith(OpenNpcDialogueScreenPayload.DIRECT_DIALOGUE_PREFIX)) {
            String text = decodeDirectDialogue(nextDialogueNode.substring(OpenNpcDialogueScreenPayload.DIRECT_DIALOGUE_PREFIX.length()));
            if (!text.isBlank()) {
                sendDialoguePacket(player, npcId, text, state.points());
                return;
            }
        }

        if (nextDialogueNode != null && !nextDialogueNode.isBlank() && !nextDialogueNode.equals("null")) {
            JsonObject dialogueRoot = dialogueSheet(player, npcId);
            String text = resolveDialogueTextByKey(dialogueRoot, nextDialogueNode, currentDayKey());
            if (text != null && !text.isBlank()) {
                sendDialoguePacket(player, npcId, text, state.points());
                return;
            }
        }

        endDialogueSession(player.getUUID(), npcId);
    }

    private static String decodeDirectDialogue(String encoded) {
        if (encoded == null || encoded.isBlank()) {
            return "";
        }
        try {
            byte[] bytes = java.util.Base64.getUrlDecoder().decode(encoded);
            return new String(bytes, StandardCharsets.UTF_8);
        } catch (IllegalArgumentException ignored) {
            return "";
        }
    }

    private static String findKeyCaseInsensitive(JsonObject obj, String candidate) {
        for (String key : obj.keySet()) {
            if (key.equalsIgnoreCase(candidate)) {
                return key;
            }
        }
        return null;
    }

    private static boolean isNpcBirthday(String npcId, DayContext dayContext) {
        JsonObject root = NpcDataRegistry.events().get("npc_birthdays");
        if (root == null || !root.has("birthdays") || !root.get("birthdays").isJsonObject()) {
            return false;
        }
        JsonObject birthdays = root.getAsJsonObject("birthdays");
        String key = findKeyCaseInsensitive(birthdays, npcId);
        if (key == null) {
            return false;
        }
        JsonElement el = birthdays.get(key);
        if (el == null || !el.isJsonObject()) {
            return false;
        }

        JsonObject birthday = el.getAsJsonObject();
        String season = birthday.has("season") && birthday.get("season").isJsonPrimitive()
            ? birthday.get("season").getAsString().toLowerCase(Locale.ROOT)
            : "";
        int day = birthday.has("day") && birthday.get("day").isJsonPrimitive() ? birthday.get("day").getAsInt() : -1;
        return day == dayContext.dayInSeason() && season.equals(dayContext.seasonLower());
    }

    private static String normalizeItemId(ItemStack held) {
        ResourceLocation itemId = net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(held.getItem());
        return itemId == null ? "minecraft:air" : itemId.toString().toLowerCase(Locale.ROOT);
    }

    private static String qualifiedGiftId(ItemStack held) {
        var trinket = StardewTrinketItem.getType(held);
        if (trinket != null) return "(TR)" + trinket.sdvId();
        return "(O)" + VanillaGiftTasteResolver.objectToken(held);
    }

    private static DayContext currentDayContext(ServerLevel level) {
        StardewTimeManager tm = StardewTimeManager.get();
        if (tm == null) return new DayContext(1, 1, 0, "spring", "Mon", "sunny");
        int dayInSeason = tm.getCurrentDay();
        int dayKey = currentDayKey();
        int weekKey = dayKey / 7;
        String seasonLower = tm.getSeasonName().toLowerCase(Locale.ROOT);
        String weekdayShort = WEEKDAY_SHORT[(Math.max(1, dayInSeason) - 1) % WEEKDAY_SHORT.length];
        String weatherLower = WeatherManager.getCurrentWeather(level).toLowerCase(Locale.ROOT);
        return new DayContext(dayInSeason, dayKey, weekKey, seasonLower, weekdayShort, weatherLower);
    }

    private static int currentDayKey() {
        StardewTimeManager tm = StardewTimeManager.get();
        if (tm == null) return 1;
        return (tm.getCurrentYear() - 1) * DAYS_PER_YEAR + tm.getCurrentSeason() * DAYS_PER_SEASON + tm.getCurrentDay();
    }

    private record GiftProcessResult(
            String responseText,
            ItemStack gift,
            com.stardew.craft.api.v1.npc.StardewNpcGifts.Status status,
            GiftTaste taste,
            String tasteSource,
            boolean birthday,
            int friendshipDelta,
            int resultingPoints
    ) {
        private GiftProcessResult {
            gift = gift.copy();
        }

        @Override
        public ItemStack gift() {
            return gift.copy();
        }

        private static GiftProcessResult rejected(
                String responseText,
                ItemStack gift,
                com.stardew.craft.api.v1.npc.StardewNpcGifts.Status status,
                int resultingPoints
        ) {
            return new GiftProcessResult(
                    responseText,
                    gift,
                    status,
                    null,
                    "",
                    false,
                    0,
                    Math.max(0, resultingPoints));
        }
    }

    enum GiftTaste {
        LOVED,
        LIKED,
        NEUTRAL,
        DISLIKED,
        HATED
    }

    private record GiftTasteResult(
        GiftTaste taste,
        String source
    ) {
    }

    private record DayContext(
        int dayInSeason,
        int dayKey,
        int weekKey,
        String seasonLower,
        String weekdayShort,
        String weatherLower
    ) {
    }
}
