package com.stardew.craft.gingerisland;

import com.stardew.craft.core.ModDimensions;
import com.stardew.craft.cutscene.server.EventSeenData;
import com.stardew.craft.cutscene.server.ServerCutsceneTracker;
import com.stardew.craft.farm.FarmInstance;
import com.stardew.craft.farm.FarmInstanceRegistry;
import com.stardew.craft.mining.GoldenWalnutData;
import com.stardew.craft.npc.runtime.NpcFriendshipDataManager;
import com.stardew.craft.player.PlayerDataManager;
import com.stardew.craft.time.StardewTimeManager;
import com.stardew.craft.warp.ModTeleport;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import com.stardew.craft.port.net.neoforged.fml.common.EventBusSubscriber;
import com.stardew.craft.port.net.neoforged.neoforge.event.tick.PlayerTickEvent;
import com.stardew.craft.port.net.neoforged.neoforge.network.PacketDistributor;

@EventBusSubscriber(modid = "stardewcraft")
public final class LeoIslandHeartEvents {
    public static final String SHORE = "ginger_leo_two_hearts";
    public static final String NORTH = "ginger_leo_four_hearts";
    public static final String DEPARTURE = "ginger_leo_departure";
    private static final Map<ServerPlayer, String> VISITING = new WeakHashMap<>();

    private LeoIslandHeartEvents() {}

    @SubscribeEvent
    public static void onEnterIslandArea(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        var level = player.serverLevel();
        var pos = player.blockPosition();
        // Instance copies compare in authored coordinates; the translation is zero in the valley.
        boolean instanced = level.dimension() == IslandInstanceSlots.DIMENSION;
        var offset = IslandInstanceSlots.translation(level, pos);
        var local = pos.subtract(offset);
        var feet = player.position().subtract(net.minecraft.world.phys.Vec3.atLowerCornerOf(offset));
        String scene = null;
        if ((level.dimension() == ModDimensions.STARDEW_VALLEY || instanced) && pos.getY() >= 58
                && !WestCrystalCave.inside(level, pos) && !GourmandIslandRoom.indoors(local)) {
            if (WestTurtlePassage.lockedFootprint(feet)) scene = SHORE;
            else if (NorthTurtlePassage.obstructed(feet) && !VolcanoPassages.room(level, pos)) scene = NORTH;
            else if (local.getX() >= 155 && local.getX() < 207 && local.getZ() >= 1873 && local.getZ() < 1932
                    && !SoutheastBeachPassage.lockedFootprint(feet)) scene = DEPARTURE;
        }
        if (scene == null) {
            VISITING.remove(player);
            return;
        }
        if (scene.equals(VISITING.put(player, scene)) || player.isSpectator()
                || !ServerCutsceneTracker.canStartEvent(player, scene)) return;
        boolean west = SHORE.equals(scene);
        boolean departure = DEPARTURE.equals(scene);
        var farm = west ? (instanced ? IslandParrotWorks.WEST.farmAt(level, pos) : IslandParrotWorks.WEST.farm(level))
                : IslandWeather.host(level, (departure ? WillyDockLanding.FEET : NorthTurtlePassage.FEET).offset(offset))
                .map(id -> FarmInstanceRegistry.get(player.server).getFarmByInstanceId(id));
        if (farm.isEmpty() || !eligible(player, farm.get(), scene)) return;
        if (IslandContext.isBound(level, pos) && IslandContext.farmInstance(level, pos)
                .filter(farm.get().getInstanceId()::equals).isEmpty()) return;
        boolean open = departure || (west ? IslandParrotWorks.WEST.completed(farm.get())
                : NorthTurtlePassage.open(GoldenWalnutData.get(player.server,
                        farm.get().getInstanceId()), level.getGameTime()));
        // Keep the scene streamed even when entering from a distant trail.
        // The tracker remembers the entry point and restores it on completion or skip.
        if (open && startScene(player, scene, offset)) {
            double ox = offset.getX(), oy = offset.getY(), oz = offset.getZ();
            if (departure) {
                com.stardew.craft.npc.runtime.NpcDialogueEventData.get(player.server)
                        .activate(player.getUUID(), "LeoDeparture", 0);
                ModTeleport.to(player, level, 175.5 + ox, 60 + oy, 1918.5 + oz, 0, 0);
            } else if (west) ModTeleport.to(player, level, 141.5 + ox, 60 + oy, 1925.5 + oz, 0, 0);
            else ModTeleport.to(player, level, 148.5 + ox, 62 + oy, 1799.5 + oz, 180, 0);
        }
    }

    /** The scenes' commands are relative to this copy's island origin (zero on the authored copy). */
    private static boolean startScene(ServerPlayer player, String scene, net.minecraft.core.BlockPos offset) {
        PacketDistributor.sendToPlayer(player, new com.stardew.craft.cutscene.network.CutsceneAnchorPayload(
                "ginger_island_origin", offset.getX(), offset.getY(), offset.getZ()));
        return ServerCutsceneTracker.startEvent(player, scene);
    }

    static boolean eligible(ServerPlayer player, FarmInstance farm, String scene) {
        var level = player.serverLevel();
        boolean west = SHORE.equals(scene);
        var seen = EventSeenData.get(level);
        int time = StardewTimeManager.get().getCurrentTime();
        return time >= 360 && time <= 1080 && seen.hasSeen(player.getUUID(), west ? HutFirstParrot.MEETING : SHORE)
                && !seen.hasSeen(player.getUUID(), scene)
                && NpcFriendshipDataManager.get(level).getPointsForNpc(player.getUUID(), "leo") >= (west ? 500 : NORTH.equals(scene) ? 1000 : 1500)
                && !PlayerDataManager.getPlayerData(farm.getOwnerUUID()).hasMailFlag("leoMoved")
                && !IslandWeather.forecast(level, farm.getInstanceId()).rain();
    }

    private static ResourceLocation absenceKey(FarmInstance farm) {
        return absenceKey(farm.getInstanceId());
    }

    private static ResourceLocation absenceKey(java.util.UUID farm) {
        return new ResourceLocation("stardewcraft", "leo_shore/" + farm);
    }

    public static void finish(ServerPlayer player, String event) {
        if (DEPARTURE.equals(event)) {
            LeoMainlandArrival.finish(player);
            return;
        }
        if (!SHORE.equals(event)) return;
        var level = player.serverLevel();
        var host = level.dimension() == IslandInstanceSlots.DIMENSION
                ? IslandParrotWorks.WEST.farmAt(level, player.blockPosition()) : IslandParrotWorks.WEST.farm(level);
        host.ifPresent(farm -> {
            var storage = player.server.getCommandStorage();
            var key = absenceKey(farm);
            var data = storage.get(key).copy();
            data.putInt("AwayOnDay", StardewTimeManager.get().getAbsoluteDay());
            storage.set(key, data);
        });
    }

    /** The authored copy's Leo: absent today when its island's farm saw the shore scene today. */
    public static boolean awayToday(ServerLevel level) {
        var valley = level.getServer().getLevel(ModDimensions.STARDEW_VALLEY);
        return valley != null && IslandParrotWorks.WEST.farm(valley)
                .map(farm -> awayToday(level, farm.getInstanceId())).orElse(false);
    }

    /** Per island: absent today when this farm's shore scene finished today. */
    public static boolean awayToday(ServerLevel level, java.util.UUID farm) {
        var data = level.getServer().getCommandStorage().get(absenceKey(farm));
        return data.contains("AwayOnDay") && data.getInt("AwayOnDay") == StardewTimeManager.get().getAbsoluteDay();
    }

    /** {@link #awayToday(ServerLevel, java.util.UUID)} for the island copy containing {@code pos}, in either dimension. */
    public static boolean awayAt(ServerLevel level, net.minecraft.core.BlockPos pos) {
        var farm = level.dimension() == IslandInstanceSlots.DIMENSION
                ? IslandParrotWorks.WEST.farmAt(level, pos) : IslandParrotWorks.WEST.farm(level);
        return farm.map(host -> awayToday(level, host.getInstanceId())).orElse(false);
    }
}
