package com.stardew.craft.cutscene.server;

import com.stardew.craft.core.ModDimensions;
import com.stardew.craft.cutscene.data.EventRegistry;
import com.stardew.craft.cutscene.network.FarmVisitPayload;
import com.stardew.craft.farm.FarmInstance;
import com.stardew.craft.farm.GrandpaEvaluation;
import com.stardew.craft.cutscene.network.CutsceneAnchorPayload;
import com.stardew.craft.port.net.neoforged.neoforge.network.PacketDistributor;
import com.stardew.craft.farm.FarmInstanceRegistry;
import com.stardew.craft.festival.ActiveFestivalHandlers;
import com.stardew.craft.warp.ModTeleport;
import net.minecraft.server.level.ServerPlayer;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;

/** Original broadcastEvent farm visits. Each MC farm is a household with its own host and online farmhands. */
public final class HouseholdFarmVisit {
    public static final String KENT = "kent_homecoming";
    public static final String GUNTHER = "gunther_rusty_key_wake_up";
    record Visit(String eventId, UUID farmId, FarmVisitPayload.Farmer host, int candles) {}
    private static final Map<ServerPlayer, Deque<Visit>> pending = new WeakHashMap<>();

    private HouseholdFarmVisit() {}

    private static FarmInstance farm(ServerPlayer player) {
        return FarmInstanceRegistry.get(player.server).getFarmForPlayer(player.getUUID());
    }

    static Visit invitation(ServerPlayer player, String eventId) {
        var farm = farm(player);
        return farm != null && farm.getOwnerUUID().equals(player.getUUID())
                ? new Visit(eventId, farm.getInstanceId(), FarmVisitPayload.Farmer.copyOf(player),
                        GrandpaEvaluation.isFamilyEvent(eventId) ? GrandpaEvaluation.candles(player, farm) : 0) : null;
    }

    static void inviteFarmhands(ServerPlayer host, Visit visit) {
        var farm = farm(host);
        for (var member : farm.getMembers()) {
            var guest = host.server.getPlayerList().getPlayer(member);
            if (guest == null || guest == host) continue;
            var queue = pending.computeIfAbsent(guest, ignored -> new ArrayDeque<>());
            if (queue.stream().noneMatch(existing -> existing.farmId().equals(visit.farmId())
                    && existing.eventId().equals(visit.eventId()))) queue.addLast(visit);
        }
    }

    public static boolean dispatchPending(ServerPlayer player) {
        var queue = pending.get(player);
        if (queue == null || queue.isEmpty()) return false;
        var visit = queue.getFirst();
        var farm = farm(player);
        if (farm == null || !farm.getInstanceId().equals(visit.farmId())) {
            queue.removeFirst();
            return false;
        }
        if (player.isSleeping() || !player.isAlive() || player.isSpectator()
                || player.containerMenu != player.inventoryMenu || ActiveFestivalHandlers.isParticipant(player)
                || ServerCutsceneTracker.isActive(player.getUUID())) return false;
        var event = EventRegistry.getById(visit.eventId());
        if (event == null || !ServerCutsceneTracker.beginAuthorized(player, event, visit)) return false;
        queue.removeFirst();
        return true;
    }

    static boolean prepare(ServerPlayer viewer, Visit visit) {
        var farm = farm(viewer);
        var level = viewer.server.getLevel(ModDimensions.STARDEW_VALLEY);
        if (farm == null || !farm.getInstanceId().equals(visit.farmId()) || level == null) return false;
        if (com.stardew.craft.npc.runtime.TownCeremonyAwards.isCeremony(visit.eventId())) {
            ModTeleport.to(viewer, level, 55.5, 66, -38.5, 180, 0);
            return true;
        }
        if (GrandpaEvaluation.LIGHT_CANDLES.equals(visit.eventId())) {
            var shrine = com.stardew.craft.farm.GrandpaShrine.site(farm);
            if (shrine == null) return false;
            var state = level.getBlockState(shrine);
            if (!state.is(com.stardew.craft.block.ModBlocks.SHRINE.get())) return false;
            var facing = state.getValue(com.stardew.craft.block.decor.MapDecorStaticBlock.FACING);
            var lens = shrine.getCenter().relative(facing, 3.65).add(0, 1.8, 0);
            ModTeleport.to(viewer, level, lens.x, lens.y - 1.62, lens.z, facing.getOpposite().toYRot(), 18);
            PacketDistributor.sendToPlayer(viewer, new CutsceneAnchorPayload("grandpa_shrine", shrine.getX()+.5, shrine.getY()+1.1, shrine.getZ()+.5));
            PacketDistributor.sendToPlayer(viewer, new CutsceneAnchorPayload("grandpa_lens", lens.x, lens.y, lens.z));
            PacketDistributor.sendToPlayer(viewer, new CutsceneAnchorPayload("grandpa_tier", visit.candles(), 0, 0));
            return true;
        }
        if (GrandpaEvaluation.isDream(visit.eventId())) {
            // Farmhands see the host's evaluation and stay where the dream found them.
            for (int tier = 1; tier <= 4; tier++)
                PacketDistributor.sendToPlayer(viewer, new CutsceneAnchorPayload(
                        "grandpa_candles_" + tier, visit.candles() == tier ? 1 : 0, 0, 0));
            return true;
        }
        var porch = farm.getSpawnPoint();
        if (KENT.equals(visit.eventId()) || !viewer.getUUID().equals(visit.host().profile().getId()))
            ModTeleport.to(viewer, level, porch, viewer.getYRot(), viewer.getXRot());
        if (KENT.equals(visit.eventId())) FarmArrivalScene.sendPorchAnchors(viewer, farm, "kent_visit_");
        return true;
    }

}
