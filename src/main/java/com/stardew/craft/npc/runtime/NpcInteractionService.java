package com.stardew.craft.npc.runtime;

import com.stardew.craft.server.ServerScopedState;
import static com.stardew.craft.npc.runtime.NpcDialogueText.*;

import static com.stardew.craft.npc.runtime.NpcQuestDelivery.*;

import static com.stardew.craft.npc.runtime.NpcCourtshipService.*;

import static com.stardew.craft.npc.runtime.NpcGiftRules.*;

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
import com.stardew.craft.gingerisland.BirdieTrades;
import com.stardew.craft.emote.EmoteCatalog;
import com.stardew.craft.emote.EmoteType;
import com.stardew.craft.entity.npc.StardewNpcEntity;
import com.stardew.craft.book.BookPowerEffects;
import com.stardew.craft.npc.data.NpcDialoguePart;
import com.stardew.craft.npc.data.NpcDataRegistry;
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
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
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
    private static final Map<UUID, String> ACTIVE_DIALOGUE_NPC_BY_PLAYER = ServerScopedState.track("NpcInteractionService.ACTIVE_DIALOGUE_NPC_BY_PLAYER", new HashMap<>());
    private static final Map<String, Integer> ACTIVE_DIALOGUE_LOCK_COUNTS = ServerScopedState.track("NpcInteractionService.ACTIVE_DIALOGUE_LOCK_COUNTS", new HashMap<>());
    private record DialogueBinding(net.minecraft.resources.ResourceKey<Level> dimension,UUID actor) {}
    private static final Map<UUID,DialogueBinding> DIALOGUE_BINDINGS=ServerScopedState.track("NpcInteractionService.DIALOGUE_BINDINGS", new HashMap<>());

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
        }
        tryHandleFestivalDialogue(serverPlayer, npc, npcId, activeFestival, state, dayContext, friendshipManager);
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
                            matchingQuest.getTitleComponent(), serverLevel.registryAccess());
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
            String npcDisplayName = net.minecraft.network.chat.Component.Serializer.toJson(npc.getName(), serverLevel.registryAccess());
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

    /**
     * Opens the active festival's dialogue for this NPC. The key comes from the festival handler; the Feast of
     * the Winter Star additionally offers the secret gift first and only grants friendship on its formal day.
     */
    private static boolean tryHandleFestivalDialogue(ServerPlayer player,
                                                     StardewNpcEntity npc,
                                                     String npcId,
                                                     com.stardew.craft.festival.ActiveFestivalHandler activeFestival,
                                                     NpcFriendshipDataManager.FriendshipState state,
                                                     DayContext dayContext,
                                                     NpcFriendshipDataManager friendshipManager) {
        String dialogueText = activeFestival.npcDialogueKey(player, npcId);
        boolean canGainFriendship = true;
        if ("winter25".equalsIgnoreCase(activeFestival.festivalId())) {
            boolean formalFestivalDay = com.stardew.craft.festival.WinterStarFestivalService.isFormalFestivalDay();
            canGainFriendship = formalFestivalDay;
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
        }
        if (dialogueText == null || dialogueText.isBlank()) {
            return false;
        }

        openFestivalDialogueAfterFacing(player, npc, npcId, state, dayContext, friendshipManager,
            dialogueText, canGainFriendship);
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

    static boolean isLewis(String npcId) {
        return "lewis".equals(npcId == null ? "" : npcId.trim().toLowerCase(Locale.ROOT));
    }

    private static void markActiveFestivalDialogueSeen(ServerPlayer player, String npcId) {
        com.stardew.craft.festival.ActiveFestivalHandlers.getParticipating(player)
            .ifPresent(handler -> handler.onNpcDialogueSeen(player, npcId));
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

    static void syncFriendshipStatus(ServerPlayer player,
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

    static void grantConversationFriendship(String npcId,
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
        int amount = (player != null && player.hasEffect(com.stardew.craft.effect.ModMobEffects.STATUE_OF_BLESSINGS_4)) ? 60 : 20;
        amount = BookPowerEffects.applyFriendshipGain(PlayerDataManager.getPlayerData(player), amount);
        state.addPoints(amount, getMaxFriendshipPointsFor(npcId, state));
    }




    private static String serializeGiftItemDisplayName(ItemStack held, ServerLevel level) {
        try {
            return net.minecraft.network.chat.Component.Serializer.toJson(
                held.getHoverName(), level.registryAccess());
        } catch (Exception e) {
            return held.getHoverName().getString();
        }
    }




    public static boolean canBeGivenAsGift(ItemStack held) {
        return NpcGiftRules.canBeGivenAsGift(held);
    }

    /** Read-only gift taste for display layers: 0 loved, 1 liked, 2 neutral, 3 disliked, 4 hated. */
    public static int giftTasteOrdinalForDisplay(ItemStack held, String npcId) {
        return NpcGiftRules.giftTasteOrdinalForDisplay(held, npcId);
    }

    static boolean canOfferGift(ServerPlayer player, String npcId, ItemStack held) {
        if (!"krobus".equals(npcId) || !held.is(ModItems.VOID_GHOST_PENDANT.get())) return canBeGivenAsGift(held);
        String reason = roommateRefusal(player);
        return reason == null || relationshipLine(dialogueSheet(player, npcId), reason, "RejectRoommateProposal", null) != null;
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
            && player instanceof ServerPlayer sp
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
        String source = Component.Serializer.toJson(line, player.registryAccess());
        NpcDialogueEventData.get(player.server).replaceCurrentDialogue(player.getUUID(),spouse,
                new NpcDialoguePart(source,0,3).reference());
        syncFriendshipStatus(player,spouse,spouseState,day);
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








    static void faceForConversation(StardewNpcEntity npc, ServerPlayer player, Runnable showDialogue) {
        // Character.faceTowardFarmerForPeriod leaves a stationary sprite animation playing.
        if (npc.continuesActivityDuringConversation()) {
            showDialogue.run();
        } else {
            npc.facePlayerTemporarily(player, 60, showDialogue);
        }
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



    /**
     * Send dialogue to client. Accepts either a plain translate key or the
     * internal {@code tr::key::base64} format (strips it down to just the key).
     */
    public static void sendDialoguePacket(ServerPlayer player, String npcId, String translateKey, int points) {
        boolean dwarvish = "dwarf".equals(npcId) && !com.stardew.craft.shop.DwarfService.canUnderstandDwarves(player);
        sendDialoguePacket(player, npcId, translateKey, points, dwarvish);
    }

    public static void showInvitationReply(ServerPlayer player, StardewNpcEntity npc, String line) {
        String id = npc.getNpcId();
        int points = NpcFriendshipDataManager.get(player.serverLevel()).getPointsForNpc(player.getUUID(), id);
        faceForConversation(npc, player, () -> sendDialoguePacket(player, id, line, points));
    }

    static void sendDialoguePacket(ServerPlayer player, String npcId, String translateKey, int points, boolean garbleDwarvish) {
        if (translateKey == null || translateKey.isBlank()) {
            translateKey = "...";
        }
        beginDialogueSession(player, npcId);
        boolean servesMilk = "sandy".equals(npcId) && NpcDialoguePart.SANDY_SATURDAY_MILK.reference().equals(translateKey);
        if (servesMilk) NpcGiftReturns.deliver(player, ResourceLocation.fromNamespaceAndPath("stardewcraft", "milk"));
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

    static int currentDayKey() {
        StardewTimeManager tm = StardewTimeManager.get();
        if (tm == null) return 1;
        return (tm.getCurrentYear() - 1) * DAYS_PER_YEAR + tm.getCurrentSeason() * DAYS_PER_SEASON + tm.getCurrentDay();
    }

    record GiftProcessResult(
            String responseText,
            ItemStack gift,
            com.stardew.craft.api.v1.npc.StardewNpcGifts.Status status,
            GiftTaste taste,
            String tasteSource,
            boolean birthday,
            int friendshipDelta,
            int resultingPoints
    ) {
        GiftProcessResult {
            gift = gift.copy();
        }

        @Override
        public ItemStack gift() {
            return gift.copy();
        }

        static GiftProcessResult rejected(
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



    record DayContext(
        int dayInSeason,
        int dayKey,
        int weekKey,
        String seasonLower,
        String weekdayShort,
        String weatherLower
    ) {
    }

    public static boolean canBuyBouquet(ServerPlayer player) {
        return NpcCourtshipService.canBuyBouquet(player);
    }

    static boolean isDatableNpc(String npcId) {
        return NpcCourtshipService.isDatableNpc(npcId);
    }

    public static void handleConfirmedQuestDelivery(ServerPlayer player, String npcId, String questId) {
        NpcQuestDelivery.handleConfirmedQuestDelivery(player, npcId, questId);
    }

    static String groupDatingKey(ServerPlayer player, String npcId, NpcDialogueEventData topics, boolean cold) {
        return NpcDialogueText.groupDatingKey(player, npcId, topics, cold);
    }

    public static String dialogueEntry(ServerPlayer player, String npcId, String key) {
        return NpcDialogueText.dialogueEntry(player, npcId, key);
    }
}
