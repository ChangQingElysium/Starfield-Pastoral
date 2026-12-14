package com.stardew.craft.cutscene.server;

import com.stardew.craft.core.ModDimensions;
import com.stardew.craft.cutscene.data.EventRegistry;
import com.stardew.craft.cutscene.network.CutsceneAnchorPayload;
import com.stardew.craft.cutscene.network.FarmVisitPayload;
import com.stardew.craft.cutscene.network.WeddingPlaybackPayload;
import com.stardew.craft.farm.FarmInstanceRegistry;
import com.stardew.craft.festival.ActiveFestivalHandlers;
import com.stardew.craft.network.overnight.OvernightSettlementTracker;
import com.stardew.craft.npc.runtime.NpcFriendshipDataManager;
import com.stardew.craft.npc.runtime.NpcMarriage;
import com.stardew.craft.player.PlayerDataManager;
import com.stardew.craft.player.PlayerDisplayName;
import com.stardew.craft.time.StardewTimeManager;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import com.stardew.craft.port.net.neoforged.fml.common.EventBusSubscriber;
import net.minecraftforge.event.server.ServerStoppedEvent;
import com.stardew.craft.port.net.neoforged.neoforge.event.tick.ServerTickEvent;
import com.stardew.craft.port.net.neoforged.neoforge.network.PacketDistributor;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/** Marriage records and wake queues persist. Only the current audience is ephemeral. */
@EventBusSubscriber(modid = "stardewcraft")
public final class WeddingProcession {
    private WeddingProcession() {}
    private static final Set<UUID> waiting = new HashSet<>();
    private static final Set<UUID> resume = new HashSet<>();
    private static final Set<UUID> watching = new HashSet<>();
    private static WeddingPlaybackPayload.Cast cast;
    private static boolean leftAltar;

    public static boolean request(ServerPlayer player) {
        var id = player.getUUID();
        if (watching.contains(id) || resume.contains(id)) return true;
        if (player.level().dimension() != ModDimensions.STARDEW_VALLEY || !NpcMarriage.canPlayQueuedWedding(player)
                || !WakeUpEventQueueData.get(player.serverLevel()).getQueue(id).contains(NpcMarriage.CEREMONY)) return false;
        if (!partnerPresent(player)) {
            WakeUpEventQueueData.get(player.serverLevel()).remove(id, NpcMarriage.CEREMONY);
            return false;
        }
        waiting.add(id);
        return true;
    }

    static boolean send(ServerPlayer viewer, long session) {
        if (cast == null || !watching.contains(viewer.getUUID())) return false;
        PacketDistributor.sendToPlayer(viewer, new WeddingPlaybackPayload(session, cast));
        return true;
    }

    static Object group(ServerPlayer viewer) { return watching.contains(viewer.getUUID()) ? cast : null; }

    public static boolean guest(ServerPlayer viewer) {
        return watching.contains(viewer.getUUID()) && !cast.farmer().profile().getId().equals(viewer.getUUID())
                && cast.partner().stream().noneMatch(p -> p.profile().getId().equals(viewer.getUUID()));
    }

    static net.minecraft.core.BlockPos porch(ServerPlayer viewer) {
        if (!watching.contains(viewer.getUUID())) return null;
        if (!guest(viewer)) return NpcMarriage.weddingReturnPoint(viewer);
        var home = FarmInstanceRegistry.get(viewer.server).getFarmForPlayer(viewer.getUUID());
        return home == null ? null : home.weddingReturnPoint(viewer.serverLevel(), viewer.getUUID());
    }

    public static boolean atAltar(String npc) {
        return cast != null && !leftAltar && cast.partner().isEmpty() && cast.spouse().equals(npc);
    }

    public static void finish(ServerPlayer viewer) {
        if (!watching.contains(viewer.getUUID())) return;
        com.stardew.craft.npc.runtime.NpcDialogueEventData.get(viewer.server)
                .witnessedWedding(viewer.getUUID());
        leaveAltar(viewer);
    }

    private static void leaveAltar(ServerPlayer viewer) {
        if (leftAltar || cast.partner().isPresent()) return;
        leftAltar = true;
        var level = viewer.server.getLevel(ModDimensions.STARDEW_VALLEY);
        NpcMarriage.leaveCeremony(level, cast.farmer().profile().getId(), cast.spouse());
    }

    static void released(ServerPlayer viewer) {
        if (watching.remove(viewer.getUUID()) && watching.isEmpty()) {
            leaveAltar(viewer);
            cast = null;
        }
    }

    static void disconnected(ServerPlayer viewer) {
        waiting.remove(viewer.getUUID());
        resume.remove(viewer.getUUID());
    }

    @SubscribeEvent public static void tick(ServerTickEvent.Post event) {
        if (cast != null || waiting.isEmpty() && resume.isEmpty()) return;
        var server = event.getServer();
        // A cohort is formed after wake acknowledgements for this server tick have arrived.
        waiting.removeIf(id -> {
            var player = server.getPlayerList().getPlayer(id);
            if (player == null || !NpcMarriage.canPlayQueuedWedding(player)) return true;
            if (partnerPresent(player)) return false;
            WakeUpEventQueueData.get(player.serverLevel()).remove(id, NpcMarriage.CEREMONY);
            resume.add(id);
            return true;
        });
        var next = waiting.stream().map(server.getPlayerList()::getPlayer).filter(WeddingProcession::available).filter(WeddingProcession::partnerReady)
                .min(Comparator.comparing(ServerPlayer::getUUID)).orElse(null);
        if (next != null) {
            // All farm clients complete the shipping menu before the shared morning scene.
            var audience = server.getPlayerList().getPlayers().stream().filter(WeddingProcession::available)
                    .sorted(Comparator.comparing(ServerPlayer::getUUID)).toList();
            if (audience.stream().anyMatch(p -> OvernightSettlementTracker.peekPendingSettlement(p) != null)) return;
            var queue = WakeUpEventQueueData.get(next.serverLevel());
            for (var player : audience) {
                if (queue.getQueue(player.getUUID()).contains(NpcMarriage.CEREMONY) && NpcMarriage.canPlayQueuedWedding(player))
                    waiting.add(player.getUUID());
            }
            var first = audience.stream().filter(p -> waiting.contains(p.getUUID())).filter(WeddingProcession::partnerReady)
                    .min(Comparator.comparing(WeddingProcession::firstFarmerId));
            first.ifPresent(host -> start(host, audience));
        }
        if (cast == null && !resume.isEmpty()) {
            var finished = Set.copyOf(resume);
            resume.clear();
            for (var id : finished) {
                var player = server.getPlayerList().getPlayer(id);
                if (player != null && !ServerCutsceneTracker.isActive(id))
                    WakeUpEventScheduler.dispatchNext(player);
            }
        }
    }

    private static UUID firstFarmerId(ServerPlayer player) {
        var id = player.getUUID();
        var pair = NpcFriendshipDataManager.get(player.serverLevel()).farmers().commitment(id);
        return pair != null && pair.other(id).compareTo(id) < 0 ? pair.other(id) : id;
    }

    private static boolean partnerPresent(ServerPlayer player) {
        var pair = NpcFriendshipDataManager.get(player.serverLevel()).farmers().commitment(player.getUUID());
        if (pair == null) return true;
        var partner = player.server.getPlayerList().getPlayer(pair.other(player.getUUID()));
        return partner != null && !partner.hasDisconnected() && partner.level().dimension() == ModDimensions.STARDEW_VALLEY;
    }

    private static boolean partnerReady(ServerPlayer proposer) {
        var pair = NpcFriendshipDataManager.get(proposer.serverLevel()).farmers().commitment(proposer.getUUID());
        return pair == null || available(proposer.server.getPlayerList().getPlayer(pair.other(proposer.getUUID())));
    }

    private static boolean available(ServerPlayer player) {
        return player != null && !player.hasDisconnected() && !player.isSleeping()
                && player.level().dimension() == ModDimensions.STARDEW_VALLEY
                && FarmInstanceRegistry.get(player.server).getFarmForPlayer(player.getUUID()) != null
                && !ActiveFestivalHandlers.isParticipant(player) && !ServerCutsceneTracker.isActive(player.getUUID());
    }

    private static void start(ServerPlayer host, List<ServerPlayer> audience) {
        var event = EventRegistry.getById(NpcMarriage.CEREMONY);
        if (event == null) return;
        var friends = NpcFriendshipDataManager.get(host.serverLevel());
        var clock = StardewTimeManager.get();
        var pair = friends.farmers().commitment(host.getUUID());
        var recipient = pair == null ? null : host.server.getPlayerList().getPlayer(pair.other(host.getUUID()));
        if (pair != null) {
            if (!audience.contains(recipient) || !ServerCutsceneTracker.canStartEvent(host, event.id())
                    || !ServerCutsceneTracker.canStartEvent(recipient, event.id())
                    || !NpcMarriage.beginPlayerCeremony(host, recipient)) return;
        } else {
            // A legacy invitation can enter the cohort before this host acknowledges their wake.
            NpcMarriage.prepareNpcWeddingMorning(host);
            if (!NpcMarriage.beginNpcCeremony(host)) return;
        }
        var valley = host.server.getLevel(com.stardew.craft.core.ModDimensions.STARDEW_VALLEY);
        if (valley != null && !"Wedding".equals(com.stardew.craft.weather.WeatherManager.getCurrentWeather(valley))) {
            com.stardew.craft.weather.WeatherManager.setWeather(valley, "Wedding");
        }
        WakeUpEventQueueData.get(host.serverLevel()).remove(host.getUUID(), event.id());
        var owner = host.getUUID();
        var lead = recipient != null && recipient.getUUID().compareTo(owner) < 0 ? recipient : host;
        var other = lead == host ? recipient : host;
        String spouse = other == null ? friends.committedPartner(owner) : other.getUUID().toString();
        var absent = new ArrayList<String>();
        for (var command : event.rawCommands()) {
            if (!"wedding_guest".equals(command.get("cmd").getAsString())) continue;
            String npc = command.get("npc_id").getAsString();
            var state = friends.get(lead.getUUID(), npc);
            if (npc.equals(spouse) || (state != null && state.isDivorced()) || ("kent".equals(npc) && clock.getCurrentYear() < 2)
                    || (state == null && ("dwarf".equals(npc) || "sandy".equals(npc)))) absent.add(npc);
        }
        boolean spouseMale = com.stardew.craft.api.v1.npc.StardewNpcProfiles.resolve(spouse)
                .map(def -> def.profile().gender() == com.stardew.craft.npc.data.NpcCapabilityProfile.GENDER_MALE)
                .orElse(true);
        leftAltar = false;
        cast = new WeddingPlaybackPayload.Cast(FarmVisitPayload.Farmer.copyOf(lead), PlayerDisplayName.get(lead),
                PlayerDataManager.getPlayerData(lead).isMale(), spouse, other == null ? spouseMale : PlayerDataManager.getPlayerData(other).isMale(), clock.getCurrentDay(),
                clock.getCurrentSeason(), List.copyOf(absent), audience.stream().filter(p -> p != lead && p != other)
                        .map(FarmVisitPayload.Farmer::copyOf).toList(), java.util.Optional.ofNullable(other).map(FarmVisitPayload.Farmer::copyOf));
        waiting.remove(owner);
        for (var viewer : audience) {
            var id = viewer.getUUID();
            watching.add(id);
            var porch = porch(viewer);
            var pos = porch == null ? viewer.position() : net.minecraft.world.phys.Vec3.atBottomCenterOf(porch);
            PacketDistributor.sendToPlayer(viewer, new CutsceneAnchorPayload("farm_spawn", pos.x, pos.y, pos.z));
            if (ServerCutsceneTracker.startEvent(viewer, NpcMarriage.CEREMONY)) resume.add(id);
            else watching.remove(id);
        }
        if (watching.isEmpty()) cast = null;
    }

    @SubscribeEvent public static void stopped(ServerStoppedEvent event) {
        waiting.clear();
        resume.clear();
        watching.clear();
        cast = null;
    }
}
