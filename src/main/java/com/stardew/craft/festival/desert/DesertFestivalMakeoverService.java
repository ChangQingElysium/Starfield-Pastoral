package com.stardew.craft.festival.desert;

import com.stardew.craft.server.ServerScopedState;
import com.stardew.craft.cutscene.server.ServerCutsceneTracker;
import com.stardew.craft.desert.DesertConstants;
import com.stardew.craft.core.ModDimensions;
import com.stardew.craft.network.ObjectDialogueService;
import com.stardew.craft.network.payload.OpenNpcDialogueScreenPayload;
import com.stardew.craft.npc.runtime.NpcDialogueEventData;
import com.stardew.craft.npc.runtime.NpcSpawnManager;
import com.stardew.craft.player.PlayerDataManager;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

public final class DesertFestivalMakeoverService {
    public static final String EMILY_EVENT = "desert_makeover_emily";
    private static final String SANDY_EVENT = "desert_makeover_sandy";
    private static final BlockPos AREA_MIN = DesertFestivalMap.tile(26, 50);
    private static final BlockPos AREA_MAX = DesertFestivalMap.tile(26, 51).above(2);
    private static final Set<UUID> PLAYERS_INSIDE = ServerScopedState.track("DesertFestivalMakeoverService.PLAYERS_INSIDE", new HashSet<>());

    private static final net.minecraft.world.phys.Vec3 DOORSTEP =
            net.minecraft.world.phys.Vec3.atBottomCenterOf(DesertFestivalMap.tile(26, 51).south());
    private static final java.util.Map<ServerPlayer, Retreat> RETREATS = new java.util.WeakHashMap<>();

    private record Retreat(String stylist, String message) {}

    private static void stepOutside(ServerPlayer player, Retreat retreat) {
        var delta = DOORSTEP.subtract(player.position());
        if (delta.lengthSqr() > 9 || !player.isAlive() || ServerCutsceneTracker.isActive(player.getUUID())) {
            RETREATS.remove(player);
            return;
        }
        double distance = delta.length();
        var next = distance <= .18 ? DOORSTEP : player.position().add(delta.scale(.18 / distance));
        if (!player.serverLevel().noCollision(player, player.getBoundingBox().move(next.subtract(player.position())))) {
            RETREATS.remove(player);
        } else {
            player.move(net.minecraft.world.entity.MoverType.SELF,next.subtract(player.position()));
            player.connection.teleport(player.getX(), player.getY(), player.getZ(),
                    distance <= .18 && retreat.stylist() != null ? 90 : 0, player.getXRot());
            if (distance > .18) return;
            RETREATS.remove(player);
        }
        if (retreat.stylist() == null) ObjectDialogueService.show(player, retreat.message());
        else {
            var stylist=NpcSpawnManager.getTrackedNpc(player.serverLevel(), retreat.stylist());
            if (stylist != null) stylist.facePlayerTemporarily(player, 20, null);
            sendDialogue(player, retreat.stylist(), retreat.message());
        }
    }

    private DesertFestivalMakeoverService() {
    }

    public static void tickPlayer(ServerPlayer player) {
        if (player == null || player.isSpectator() || player.level().dimension() != ModDimensions.STARDEW_VALLEY) {
            if (player != null) {
                PLAYERS_INSIDE.remove(player.getUUID());
                RETREATS.remove(player);
            }
            return;
        }
        if (!DesertFestivalService.isFestivalOpen()) {
            RETREATS.remove(player);
            PLAYERS_INSIDE.remove(player.getUUID());
            return;
        }

        UUID uuid = player.getUUID();
        var retreat = RETREATS.get(player);
        if (retreat != null) {
            stepOutside(player, retreat);
            return;
        }
        if (ServerCutsceneTracker.isActive(uuid)) return;
        boolean inside = isInside(player.blockPosition());
        if (!inside) {
            PLAYERS_INSIDE.remove(uuid);
            return;
        }
        if (!PLAYERS_INSIDE.add(uuid)) {
            return;
        }

        var level = player.serverLevel();
        var stylist = NpcSpawnManager.getTrackedNpcAtPoint(level, "emily", "desert_festival_visit_emily");
        if (stylist == null && DesertFestivalVendorService.isSelectedVendor("emily")) {
            var emily = NpcSpawnManager.getTrackedNpc(level, "emily");
            if (emily != null && DesertConstants.isInDesertRegion(emily.blockPosition())) {
                stylist = NpcSpawnManager.getTrackedNpcAtPoint(level, "sandy", "desert_festival_visit_sandy");
            }
        }
        if (stylist == null) {
            RETREATS.put(player,new Retreat(null,"stardewcraft.desert_festival.makeover.no_stylist"));
            return;
        }
        String npcId = stylist.getNpcId();
        stylist.facePlayerTemporarily(player, 20, null);
        var topics = NpcDialogueEventData.get(level.getServer());
        if (topics.isActive(uuid, "DesertMakeover")) {
            RETREATS.put(player,new Retreat(npcId, npcId.equals("emily") ? "stardewcraft.desert_festival.makeover.already_styled"
                    : "stardewcraft.desert_festival.makeover.sandy.already_styled"));
            return;
        }

        var outfit = PlayerDataManager.getPlayerData(player);
        long wornPieces = java.util.stream.Stream.of(outfit.getEquippedHat(), outfit.getEquippedShirt(),
                outfit.getEquippedPants()).filter(id -> !id.isBlank()).count();
        long freeSlots = player.getInventory().items.stream().filter(ItemStack::isEmpty).count();
        if (freeSlots < wornPieces) {
            RETREATS.put(player,new Retreat(npcId,"stardewcraft.desert_festival.makeover." + npcId + ".inventory_full"));
            return;
        }
        ServerCutsceneTracker.startEvent(player, "sandy".equals(npcId) ? SANDY_EVENT : EMILY_EVENT);
    }

    public static boolean finish(ServerPlayer player, String eventId) {
        if (player.level().dimension() != ModDimensions.STARDEW_VALLEY) return false;
        if (!SANDY_EVENT.equals(eventId) && !EMILY_EVENT.equals(eventId)) return false;
        String npcId = SANDY_EVENT.equals(eventId) ? "sandy" : "emily";
        var level = player.serverLevel();
        com.stardew.craft.warp.ModTeleport.to(player, level, DOORSTEP.x, DOORSTEP.y, DOORSTEP.z, 90, 0);
        if (NpcDialogueEventData.get(level.getServer()).startForToday(player.getUUID(), "DesertMakeover")) {
            DesertMakeoverOutfits.dress(player);
            var stylist = NpcSpawnManager.getTrackedNpcAtPoint(level, npcId, "desert_festival_visit_" + npcId);
            if (stylist != null) {
                stylist.facePlayerTemporarily(player, 20, null);
                sendDialogue(player, npcId, "stardewcraft.desert_festival.makeover." + npcId + ".done");
            }
        }
        return true;
    }

    private static boolean isInside(BlockPos pos) {
        return pos.getX() >= AREA_MIN.getX() && pos.getX() <= AREA_MAX.getX()
            && pos.getY() >= AREA_MIN.getY() && pos.getY() <= AREA_MAX.getY()
            && pos.getZ() >= AREA_MIN.getZ() && pos.getZ() <= AREA_MAX.getZ();
    }

    private static void sendDialogue(ServerPlayer player, String npcId, String key) {
        com.stardew.craft.npc.runtime.NpcInteractionService.sendDialogue(player, new OpenNpcDialogueScreenPayload(npcId, key, 0));
    }
}
