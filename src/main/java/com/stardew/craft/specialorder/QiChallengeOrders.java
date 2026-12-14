package com.stardew.craft.specialorder;

import com.stardew.craft.port.PortItemStacks;
import com.stardew.craft.api.v1.internal.progress.StardewProgressRegistry;
import com.stardew.craft.api.v1.progress.StardewProgressCauses;
import com.stardew.craft.api.v1.progress.StardewProgressEvent;
import com.stardew.craft.api.v1.progress.StardewProgressEventType;
import com.stardew.craft.api.v1.progress.StardewProgressPhase;
import com.stardew.craft.api.v1.world.StardewLocations;
import com.stardew.craft.block.decor.MapDecorStaticBlock;
import com.stardew.craft.farm.FarmInstance;
import com.stardew.craft.farm.FarmInstanceRegistry;
import com.stardew.craft.gingerisland.GingerIslandBlocks;
import com.stardew.craft.gingerisland.QiWalnutRoom;
import com.stardew.craft.lostandfound.LostAndFoundService;
import com.stardew.craft.item.ModItems;
import com.stardew.craft.mining.DangerousMines;
import com.stardew.craft.mining.MineFloorAddress;
import com.stardew.craft.network.GlobalHudMessagePayload;
import com.stardew.craft.network.payload.OpenSpecialOrdersBoardPayload;
import com.stardew.craft.sound.ModSounds;
import com.stardew.craft.time.StardewTimeManager;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.Random;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.MinecraftServer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Container;
import net.minecraft.world.item.ItemStack;
import com.stardew.craft.port.net.neoforged.neoforge.network.PacketDistributor;

/** Qi's weekly board is scoped to the farm that hosts the room. */
public final class QiChallengeOrders {
    private static final String DROP_BOX = "QiChallengeBox";
    private static final String ARCADE_ORDER = "QiChallenge3";

    private QiChallengeOrders() {}

    private static boolean member(FarmInstance farm, UUID player) {
        return farm.isFarmer(player);
    }

    private static Optional<FarmInstance> playerFarm(ServerPlayer player) {
        return Optional.ofNullable(FarmInstanceRegistry.get(player.server).getFarmForPlayer(player.getUUID()));
    }

    private static Optional<FarmInstance> boardFarm(ServerPlayer player) {
        // Island instances hold shifted copies of the room.
        var pos = QiWalnutRoom.CHALLENGE_BOARD.offset(com.stardew.craft.gingerisland.IslandInstanceSlots.translation(
                player.level(), player.blockPosition()));
        return roomFarm(player, pos).filter(farm -> player.serverLevel().getBlockState(pos)
                .is(GingerIslandBlocks.get("ginger_qi_challenge_board")));
    }

    private static Optional<FarmInstance> roomFarm(ServerPlayer player, BlockPos pos) {
        var level = player.serverLevel();
        if (player.isSpectator() || !player.isAlive()
                || pos.distToCenterSqr(player.getX(), player.getY(), player.getZ()) > 36
                || !QiWalnutRoom.inRoom(level, player.blockPosition())
                || QiWalnutRoom.closedReason(level, pos) != null) return Optional.empty();
        var chosen = playerFarm(player);
        return QiWalnutRoom.host(level, pos).filter(farm -> member(farm, player.getUUID())
                && chosen.filter(active -> active.getInstanceId().equals(farm.getInstanceId())).isPresent());
    }

    public static boolean isBoardReachable(ServerPlayer player) { return boardFarm(player).isPresent(); }

    public static Optional<SpecialOrderWorldData> stateFor(ServerPlayer player) {
        return playerFarm(player).map(farm -> QiChallengeData.get(player.serverLevel()).boards().get(farm.getInstanceId()));
    }

    public static void openBoard(ServerPlayer player) {
        var farm = boardFarm(player).orElse(null);
        if (farm == null) return;
        var data = QiChallengeData.get(player.serverLevel());
        refresh(player.serverLevel(), data, farm.getInstanceId(), player.blockPosition());
        var snapshot = SpecialOrderManager.snapshot(player, SpecialOrderWorldData.get(player.serverLevel()));
        snapshot.putBoolean("OpenQiBoard", true);
        PacketDistributor.sendToPlayer(player, new OpenSpecialOrdersBoardPayload(snapshot));
        player.playNotifySound(ModSounds.BIG_SELECT.get(), SoundSource.PLAYERS, 1F, 1F);
    }

    static void accept(ServerPlayer player, String id) {
        var farm = boardFarm(player).orElse(null);
        if (farm == null) return;
        var level = player.serverLevel();
        var data = QiChallengeData.get(level);
        refresh(level, data, farm.getInstanceId(), player.blockPosition());
        var board = data.board(farm.getInstanceId());
        if (board.normalOrderAcceptedThisRefresh()) return;
        var order = board.available().stream().filter(offer -> offer.orderId().equals(id)).findFirst().orElse(null);
        if (order == null) return;
        var definition = SpecialOrderDefinitions.get(order.orderId());
        if (definition == null || !canOffer(definition, board, hasDropBox(level, player.blockPosition()))
                || !DangerousMines.mayStart(player.server, farm.getInstanceId(), definition.specialRules())) return;
        var before = StardewProgressRegistry.specialOrderSnapshot(player, order, StardewProgressPhase.AVAILABLE);
        order.setAccepted(true);
        order.setAcceptedDay(StardewTimeManager.get().getAbsoluteDay());
        order.addParticipant(player.getUUID());
        for (ServerPlayer online : player.server.getPlayerList().getPlayers()) {
            if (member(farm, online.getUUID())) order.addParticipant(online.getUUID());
        }
        board.active().add(order);
        board.setNormalOrderAcceptedThisRefresh(true);
        data.setDirty();
        DangerousMines.onAccepted(player.server, farm.getInstanceId(), definition.specialRules(), order.dueDay());
        SpecialOrderManager.dispatchProgress(StardewProgressEventType.ACCEPTED, player, before,
                StardewProgressRegistry.specialOrderSnapshot(player, order, null), StardewProgressCauses.ACCEPT);
        player.playNotifySound(ModSounds.NEW_ARTIFACT.get(), SoundSource.PLAYERS, 1F, 1F);
        SpecialOrderManager.syncAll(player.server);
    }

    private static void refresh(ServerLevel level, QiChallengeData data, UUID farm, BlockPos visitor) {
        var time = StardewTimeManager.get();
        int today = time.getAbsoluteDay();
        int monday = today - Math.floorMod(time.getCurrentDay() - 1, 7);
        var board = data.board(farm);
        if (board.lastRefreshDay() == monday) {
            if (!board.normalOrderAcceptedThisRefresh()) {
                for (var offer : board.available()) {
                    var definition = SpecialOrderDefinitions.get(offer.orderId());
                    if (definition != null && definition.duration() == SpecialOrderDefinition.Duration.THREE_DAYS
                            && offer.dueDay() != today + 3) {
                        offer.setDueDay(today + 3);
                        data.setDirty();
                    }
                }
            }
            return;
        }
        boolean hasDropBox = hasDropBox(level, visitor);
        List<SpecialOrderDefinition> pool = new ArrayList<>(SpecialOrderDefinitions.all().stream()
                .filter(SpecialOrderDefinition::qiChallenge)
                .filter(order -> canOffer(order, board, hasDropBox))
                .filter(order -> DangerousMines.mayStart(level.getServer(), farm, order.specialRules()))
                .sorted(Comparator.comparing(SpecialOrderDefinition::id)).toList());
        var random = new Random(level.getSeed() ^ (long) monday * 1300L ^ farm.getLeastSignificantBits());
        Collections.shuffle(pool, random);
        board.available().clear();
        board.setNormalOrderAcceptedThisRefresh(false);
        for (var offer : pool.stream().limit(2).toList()) {
            board.available().add(SpecialOrderInstance.create(offer, today,
                    SpecialOrderManager.dueDayFor(offer.duration(), time)));
        }
        board.setLastRefreshDay(monday);
        data.setDirty();
    }

    private static boolean canOffer(SpecialOrderDefinition definition, SpecialOrderWorldData board, boolean boxInstalled) {
        if (!definition.repeatable() && board.completedOrderIds().contains(definition.id())) return false;
        if (definition.duration() == SpecialOrderDefinition.Duration.MONTH
                && StardewTimeManager.get().getCurrentDay() >= 16) return false;
        if (board.active().stream().anyMatch(order -> !order.failed() && order.orderId().equals(definition.id()))) return false;
        if (definition.objectives().stream().anyMatch(QiChallengeOrders::isBoxObjective)) {
            if (!boxInstalled || board.active().stream().filter(QiChallengeOrders::isActive)
                    .map(order -> SpecialOrderDefinitions.get(order.orderId()))
                    .filter(java.util.Objects::nonNull)
                    .anyMatch(active -> active.objectives().stream().anyMatch(QiChallengeOrders::isBoxObjective))) return false;
        }
        return definition.requiredTags().stream().filter(tag -> tag.startsWith("!rule_"))
                .map(tag -> tag.substring("!rule_".length()))
                .noneMatch(rule -> board.active().stream().filter(QiChallengeOrders::isActive)
                        .anyMatch(order -> hasRule(order, rule)));
    }

    public static void recordLovedGift(ServerPlayer player) {
        recordProgress(player, SpecialOrderDefinition.ObjectiveType.GIFT, ItemStack.EMPTY, 1);
    }

    public record ArcadeEntry(UUID farmId, int acceptedDay) {}

    /** Capture eligibility when the player starts an endless cabinet run. */
    public static Optional<ArcadeEntry> arcadeEntry(ServerPlayer player) {
        var farm = playerFarm(player).filter(f -> member(f, player.getUUID())).orElse(null);
        if (farm == null) return Optional.empty();
        var board = QiChallengeData.get(player.serverLevel()).boards().get(farm.getInstanceId());
        if (board == null) return Optional.empty();
        return board.active().stream().filter(QiChallengeOrders::isActive)
                .filter(order -> ARCADE_ORDER.equals(order.orderId())).findFirst()
                .map(order -> new ArcadeEntry(farm.getInstanceId(), order.acceptedDay()));
    }

    public static void recordArcadeScore(ServerPlayer player, ArcadeEntry entry, int score) {
        if (score <= 0 || arcadeEntry(player).filter(entry::equals).isEmpty()) return;
        var definition = SpecialOrderDefinitions.get(ARCADE_ORDER);
        if (definition == null) return;
        var data = QiChallengeData.get(player.serverLevel());
        var board = data.boards().get(entry.farmId());
        var order = board.active().stream().filter(QiChallengeOrders::isActive)
                .filter(active -> ARCADE_ORDER.equals(active.orderId()) && active.acceptedDay() == entry.acceptedDay())
                .findFirst().orElseThrow();
        boolean changed = false;
        for (int i = 0; i < definition.objectives().size() && i < order.objectives().size(); i++) {
            if (definition.objectives().get(i).type() != SpecialOrderDefinition.ObjectiveType.ARCADE_SCORE) continue;
            var objective = order.objectives().get(i);
            int earned = Math.min(score, objective.requiredCount()) - objective.progress();
            if (earned <= 0) continue;
            order.addParticipant(player.getUUID());
            changed |= SpecialOrderManager.addObjectiveProgress(player, order, objective, earned, false);
        }
        if (!changed) return;
        completeIfReady(player, board, order);
        data.setDirty();
        SpecialOrderManager.syncAll(player.server);
    }

    static void recordCollected(ServerPlayer player, ItemStack stack, int count) {
        if (!stack.isEmpty() && count > 0) {
            recordProgress(player, SpecialOrderDefinition.ObjectiveType.COLLECT, stack, count);
        }
    }

    static void recordFishCaught(ServerPlayer player, ItemStack stack, int count) {
        if (!stack.isEmpty() && count > 0) {
            recordProgress(player, SpecialOrderDefinition.ObjectiveType.FISH, stack, count);
        }
    }

    public static boolean isRuleActive(ServerPlayer player, String rule) {
        return ruleOrder(player, rule).isPresent();
    }

    static Optional<SpecialOrderInstance> ruleOrder(ServerPlayer player, String rule) {
        return stateFor(player).stream().flatMap(board -> board.active().stream())
                .filter(QiChallengeOrders::isActive).filter(order -> hasRule(order, rule)).findFirst();
    }

    static boolean hasRuleForOrder(ServerLevel level, UUID team, int acceptedDay, String rule) {
        var board = QiChallengeData.get(level).boards().get(team);
        return board != null && board.active().stream().anyMatch(order ->
                order.acceptedDay() == acceptedDay && isActive(order) && hasRule(order, rule));
    }

    public static void recordMineFloor(ServerPlayer player, int levelNumber) {
        if (levelNumber <= 0 || player.isSpectator() || !player.isAlive()
                || player.serverLevel().dimension() != com.stardew.craft.core.ModMiningDimensions.STARDEW_MINING) return;
        var room = MineFloorAddress.at(player.blockPosition());
        if (room.number() != levelNumber || !DangerousMines.recordArrival(player, room)) return;
        var farm = playerFarm(player).orElse(null);
        if (farm == null) return;
        var data = QiChallengeData.get(player.serverLevel());
        var board = data.boards().get(farm.getInstanceId());
        if (board == null) return;
        boolean changed = false;
        for (var order : List.copyOf(board.active())) {
            if (!isActive(order)) continue;
            var definition = SpecialOrderDefinitions.get(order.orderId());
            if (definition == null || !DangerousMines.countsForOrder(player, room, definition.specialRules())) continue;
            for (int i = 0; i < definition.objectives().size() && i < order.objectives().size(); i++) {
                var objective = definition.objectives().get(i);
                if (objective.type() != SpecialOrderDefinition.ObjectiveType.REACH_MINE_FLOOR) continue;
                boolean skull = objective.targetName().equals("skull_cavern");
                if (skull != (levelNumber > 120)) continue;
                var state = order.objectives().get(i);
                int depth = skull ? levelNumber - 120 : levelNumber;
                int increment = Math.min(state.requiredCount(), depth) - state.progress();
                if (increment <= 0) continue;
                order.addParticipant(player.getUUID());
                changed |= SpecialOrderManager.addObjectiveProgress(player, order, state, increment, false);
            }
            if (completeIfReady(player, board, order)) {
                DangerousMines.onCompleted(player.server, farm.getInstanceId(), definition.specialRules());
                changed = true;
            }
        }
        if (changed) {
            data.setDirty();
            SpecialOrderManager.syncAll(player.server);
        }
    }

    static boolean hasRule(SpecialOrderInstance order, String rule) {
        var definition = SpecialOrderDefinitions.get(order.orderId());
        return definition != null && definition.specialRules().contains(rule);
    }

    private static void recordProgress(ServerPlayer player, SpecialOrderDefinition.ObjectiveType type, ItemStack stack, int count) {
        var farm = playerFarm(player).orElse(null);
        if (farm == null) return;
        var data = QiChallengeData.get(player.serverLevel());
        var board = data.boards().get(farm.getInstanceId());
        if (board == null) return;
        boolean changed = false;
        for (var order : List.copyOf(board.active())) {
            if (!isActive(order)) continue;
            var definition = SpecialOrderDefinitions.get(order.orderId());
            if (definition == null) continue;
            for (int i = 0; i < definition.objectives().size() && i < order.objectives().size(); i++) {
                var objective = definition.objectives().get(i);
                if (objective.type() != type || order.objectives().get(i).isComplete()) continue;
                if (type != SpecialOrderDefinition.ObjectiveType.GIFT
                        && !SpecialOrderContextTagService.matches(stack, objective.acceptedTags(), order)) continue;
                order.addParticipant(player.getUUID());
                changed |= SpecialOrderManager.addObjectiveProgress(player, order, order.objectives().get(i), count, false);
            }
            changed |= completeIfReady(player, board, order);
        }
        if (changed) {
            data.setDirty();
            SpecialOrderManager.syncAll(player.server);
        }
    }

    /** Runs on the shipment date even when the depositor is offline at dawn. */
    public static void recordShipment(MinecraftServer server, UUID depositor, ItemStack stack,
                                      int pricePerItem, int shippingDay) {
        boolean fruit = stack.is(ModItems.VANILLA_CATEGORY_ITEMS.get("qi_fruit").get());
        var freshness = QiChallengeCooking.markOf(stack);
        if (!fruit && freshness.isEmpty()) return;
        var beanMark = fruit ? QiChallengeBeans.stampOf(stack) : null;
        var farm = FarmInstanceRegistry.get(server).getFarmForPlayer(depositor);
        if (farm == null) return;
        UUID team = farm.getInstanceId();
        var level = server.overworld();
        var data = QiChallengeData.get(level);
        var board = data.boards().get(team);
        if (board == null) return;
        for (var order : List.copyOf(board.active())) {
            if (!order.accepted() || order.complete() || order.failed()
                    || shippingDay < order.acceptedDay() || shippingDay >= order.dueDay()) continue;
            if (beanMark != null && (!team.equals(beanMark.getUUID("Farm"))
                    || beanMark.getInt("Day") != order.acceptedDay())) continue;
            var definition = SpecialOrderDefinitions.get(order.orderId());
            if (definition == null) continue;
            for (int i = 0; i < definition.objectives().size() && i < order.objectives().size(); i++) {
                var objective = definition.objectives().get(i);
                var state = order.objectives().get(i);
                if (objective.type() != SpecialOrderDefinition.ObjectiveType.SHIP || state.isComplete()) continue;
                if (objective.useShipmentValue() && freshness.filter(mark -> mark.matches(team, order)).isEmpty()) continue;
                if (!SpecialOrderContextTagService.matches(stack, objective.acceptedTags(), order)) continue;
                int amount = objective.useShipmentValue()
                        ? (int) Math.min(Integer.MAX_VALUE, (long) pricePerItem * stack.getCount())
                        : stack.getCount();
                var before = StardewProgressRegistry.specialOrderSnapshot(depositor, order, null);
                if (amount <= 0) continue;
                order.addParticipant(depositor);
                state.add(Math.min(amount, state.requiredCount() - state.progress()));
                data.setDirty();
                dispatch(level, depositor, order, before, StardewProgressEventType.PROGRESSED);
                completeIfReady(level, depositor, board, order);
            }
        }
    }

    static boolean isActive(SpecialOrderInstance order) {
        return order.accepted() && !order.failed() && !order.complete()
                && order.dueDay() > StardewTimeManager.get().getAbsoluteDay();
    }

    private static boolean isBoxObjective(SpecialOrderDefinition.ObjectiveDefinition objective) {
        return objective.type() == SpecialOrderDefinition.ObjectiveType.DONATE && DROP_BOX.equals(objective.dropBoxId());
    }

    /** {@code visitor} locates the copy of the room: the valley, or a shifted island instance site. */
    private static boolean hasDropBox(ServerLevel level, BlockPos visitor) {
        var offset = com.stardew.craft.gingerisland.IslandInstanceSlots.translation(level, visitor);
        var dimension = level.dimension() == com.stardew.craft.gingerisland.IslandInstanceSlots.DIMENSION
                ? com.stardew.craft.core.ModDimensions.STARDEW_VALLEY.location() : level.dimension().location();
        var room = StardewLocations.find(dimension, QiWalnutRoom.CHALLENGE_BOARD).orElse(null);
        if (room == null || !room.ledgerId().equals("QiNutRoom")) return false;
        for (BlockPos pos : BlockPos.betweenClosed(room.min().offset(offset), room.max().offset(offset))) {
            var state = level.getBlockState(pos);
            if (state.is(GingerIslandBlocks.get("ginger_qi_dropbox"))
                    && state.getValue(MapDecorStaticBlock.PART) == MapDecorStaticBlock.Part.MAIN) return true;
        }
        return false;
    }

    private static boolean hasUnfilledDonation(SpecialOrderInstance order) {
        var definition = SpecialOrderDefinitions.get(order.orderId());
        if (definition == null) return false;
        for (int i = 0; i < definition.objectives().size() && i < order.objectives().size(); i++) {
            if (isBoxObjective(definition.objectives().get(i)) && !order.objectives().get(i).isComplete()) return true;
        }
        return false;
    }

    static Optional<DonationSession> donationSession(ServerPlayer player, @Nullable BlockPos pos) {
        var level = player.serverLevel();
        if (pos == null || !QiWalnutRoom.inRoom(level, pos)) {
            return Optional.empty();
        }
        var farm = roomFarm(player, pos).orElse(null);
        if (farm == null) return Optional.empty();
        var board = QiChallengeData.get(level).boards().get(farm.getInstanceId());
        if (board == null) return Optional.empty();
        return board.active().stream().filter(order -> isActive(order) && hasUnfilledDonation(order)).findFirst()
                .map(order -> new DonationSession(level, pos.immutable(), farm.getInstanceId(), order));
    }

    private static boolean completeIfReady(ServerPlayer player, SpecialOrderWorldData board, SpecialOrderInstance order) {
        return completeIfReady(player.serverLevel(), player.getUUID(), board, order);
    }

    private static boolean completeIfReady(ServerLevel level, UUID actor, SpecialOrderWorldData board, SpecialOrderInstance order) {
        if (order.complete() || !order.isObjectivesComplete()) return false;
        var before = StardewProgressRegistry.specialOrderSnapshot(actor, order, null);
        order.setComplete(true);
        order.qiDonations().clear();
        board.completedOrderIds().add(order.orderId());
        board.available().replaceAll(offer -> offer.orderId().equals(order.orderId()) ? order : offer);
        dispatch(level, actor, order, before, StardewProgressEventType.REWARD_BECAME_AVAILABLE);
        return true;
    }

    private static void dispatch(ServerLevel level, UUID actor, SpecialOrderInstance order,
                                 com.stardew.craft.api.v1.progress.StardewProgressSnapshot before,
                                 StardewProgressEventType type) {
        StardewProgressRegistry.dispatch(new StardewProgressEvent(type, level, Optional.of(actor),
                Optional.of(before), StardewProgressRegistry.specialOrderSnapshot(actor, order, null),
                StardewProgressCauses.OBJECTIVE_EVENT));
    }

    public record DonationSession(ServerLevel level, BlockPos pos, UUID farmId, SpecialOrderInstance order) {
        public boolean stillValid(ServerPlayer player) {
            if (player.serverLevel() != level || !isActive(order)
                    || !level.getBlockState(pos).is(GingerIslandBlocks.get("ginger_qi_dropbox"))) return false;
            var board = QiChallengeData.get(level).boards().get(farmId);
            return board != null && board.active().contains(order)
                    && roomFarm(player, pos).filter(farm -> farmId.equals(farm.getInstanceId())).isPresent();
        }

        public boolean mayPlace(ServerPlayer player, ItemStack stack) {
            if (!stillValid(player)) return false;
            return matchingObjectives(stack).stream().anyMatch(state -> !state.isComplete());
        }

        public void commit(ServerPlayer player, Container container) {
            if (!stillValid(player)) return;
            boolean changed = false;
            for (int slot = 0; slot < container.getContainerSize(); slot++) {
                ItemStack stack = container.getItem(slot);
                if (stack.isEmpty()) continue;
                var objectives = matchingObjectives(stack);
                int remaining = objectives.stream().mapToInt(state -> state.requiredCount() - state.progress()).sum();
                int count = Math.min(stack.getCount(), remaining);
                if (count <= 0) continue;
                order.qiDonations().add((CompoundTag) com.stardew.craft.port.PortItemStacks.save(stack.copyWithCount(count), level.registryAccess()));
                stack.shrink(count);
                if (stack.isEmpty()) container.setItem(slot, ItemStack.EMPTY);
                order.addParticipant(player.getUUID());
                for (var state : objectives) {
                    SpecialOrderManager.addObjectiveProgress(player, order, state, count, false);
                }
                changed = true;
            }
            if (changed) {
                var data = QiChallengeData.get(level);
                completeIfReady(player, data.boards().get(farmId), order);
                data.setDirty();
                SpecialOrderManager.syncAll(player.server);
            }
        }

        private List<SpecialOrderInstance.ObjectiveState> matchingObjectives(ItemStack stack) {
            var definition = SpecialOrderDefinitions.get(order.orderId());
            List<SpecialOrderInstance.ObjectiveState> matches = new ArrayList<>();
            if (definition == null) return matches;
            for (int i = 0; i < definition.objectives().size() && i < order.objectives().size(); i++) {
                var objective = definition.objectives().get(i);
                if (isBoxObjective(objective) && SpecialOrderContextTagService.matches(stack, objective.acceptedTags(), order)) {
                    matches.add(order.objectives().get(i));
                }
            }
            return matches;
        }
    }

    static void onNewDay(ServerLevel level) {
        var data = QiChallengeData.get(level);
        int day = StardewTimeManager.get().getAbsoluteDay();
        DangerousMines.onNewDay(level.getServer(), day);
        boolean beanChallengeEnded = false;
        for (var entry : data.boards().entrySet()) {
            var board = entry.getValue();
            for (var order : List.copyOf(board.active())) {
                if ((order.complete() || order.dueDay() <= day) && hasRule(order, "QI_BEANS")) beanChallengeEnded = true;
                if (order.complete() || order.dueDay() > day) continue;
                var before = StardewProgressRegistry.specialOrderSnapshot((UUID) null, order, StardewProgressPhase.ACTIVE);
                if (!order.qiDonations().isEmpty()) {
                    List<ItemStack> returns = order.qiDonations().stream()
                            .flatMap(stack -> PortItemStacks.parse(level.registryAccess(), stack).stream()).toList();
                    var farm = FarmInstanceRegistry.get(level.getServer()).getFarmByInstanceId(entry.getKey());
                    if (farm != null) LostAndFoundService.queueForFarm(level, farm, returns, day);
                    order.qiDonations().clear();
                }
                order.setFailed(true);
                board.active().remove(order);
                board.available().removeIf(offer -> offer.orderId().equals(order.orderId()));
                data.setDirty();
                StardewProgressRegistry.dispatch(new StardewProgressEvent(StardewProgressEventType.FAILED, level,
                        Optional.empty(), Optional.of(before),
                        StardewProgressRegistry.specialOrderSnapshot((UUID) null, order, StardewProgressPhase.FAILED),
                        StardewProgressCauses.DAY_TICK));
            }
        }
        if (beanChallengeEnded) QiChallengeBeans.removeExpiredPlants(level);
        level.getServer().getPlayerList().getPlayers().forEach(QiChallengeCooking::refreshPlayer);
    }

    static void settle(ServerPlayer player) {
        var farm = playerFarm(player).orElse(null);
        if (farm == null) return;
        var data = QiChallengeData.get(player.serverLevel());
        var board = data.boards().get(farm.getInstanceId());
        if (board == null) return;
        UUID playerId = player.getUUID();
        for (var order : List.copyOf(board.active())) {
            if (!order.complete()) {
                if (order.dueDay() > StardewTimeManager.get().getAbsoluteDay() && order.addParticipant(playerId)) data.setDirty();
                continue;
            }
            if (!order.hasUnclaimedReward(playerId)) continue;
            var definition = SpecialOrderDefinitions.get(order.orderId());
            if (definition == null) continue;
            int amount = rewardGems(definition);
            var before = StardewProgressRegistry.specialOrderSnapshot(player, order, null);
            order.markRewardClaimed(playerId);
            data.credit(player, amount);
            if (order.allParticipantRewardsClaimed()) board.active().remove(order);
            data.setDirty();
            if (amount > 0) {
                GlobalHudMessagePayload.sendTo(player, Component.translatable("ginger.qi.gems_earned", amount));
                player.playNotifySound(ModSounds.QUEST_COMPLETE.get(), SoundSource.PLAYERS, 1F, 1F);
            }
            SpecialOrderManager.dispatchProgress(StardewProgressEventType.REWARD_CLAIMED, player, before,
                    StardewProgressRegistry.specialOrderSnapshot(player, order, StardewProgressPhase.COMPLETED),
                    StardewProgressCauses.REWARD_CLAIM);
        }
    }

    static int rewardGems(SpecialOrderDefinition definition) {
        return definition.rewards().stream().filter(reward -> reward.type() == SpecialOrderDefinition.RewardType.GEMS)
                .mapToInt(reward -> Math.max(0, reward.amount())).sum();
    }

    static CompoundTag snapshot(ServerPlayer player) {
        var data = QiChallengeData.get(player.serverLevel());
        CompoundTag tag = new CompoundTag();
        tag.putInt("Balance", data.balance(player.getUUID()));
        var farm = playerFarm(player).orElse(null);
        if (farm == null) return tag;
        var board = data.boards().get(farm.getInstanceId());
        if (board == null) return tag;
        tag.putBoolean("SkullNoFood", ruleOrder(player, QiSkullEndurance.RULE).isPresent());
        tag.putBoolean("AcceptedThisRefresh", board.normalOrderAcceptedThisRefresh());
        tag.put("Available", SpecialOrderManager.writeOrderList(player, board.available()));
        tag.put("Active", SpecialOrderManager.writeOrderList(player, board.active()));
        return tag;
    }
}
