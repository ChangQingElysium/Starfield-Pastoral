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
        String scene = null;
        if (level.dimension() == ModDimensions.STARDEW_VALLEY && pos.getY() >= 58
                && !WestCrystalCave.inside(level, pos) && !GourmandIslandRoom.indoors(pos)) {
            if (WestTurtlePassage.lockedFootprint(player.position())) scene = SHORE;
            else if (NorthTurtlePassage.obstructed(player.position()) && !VolcanoPassages.room(level, pos)) scene = NORTH;
            else if (pos.getX() >= 155 && pos.getX() < 207 && pos.getZ() >= 1873 && pos.getZ() < 1932
                    && !SoutheastBeachPassage.lockedFootprint(player.position())) scene = DEPARTURE;
        }
        if (scene == null) {
            VISITING.remove(player);
            return;
        }
        if (scene.equals(VISITING.put(player, scene)) || player.isSpectator()
                || !ServerCutsceneTracker.canStartEvent(player, scene)) return;
        boolean west = SHORE.equals(scene);
        boolean departure = DEPARTURE.equals(scene);
        var farm = west ? IslandParrotWorks.WEST.farm(level) : IslandWeather.host(level,
                departure ? WillyDockLanding.FEET : NorthTurtlePassage.FEET)
                .map(id -> FarmInstanceRegistry.get(player.server).getFarmByInstanceId(id));
        if (farm.isEmpty() || !eligible(player, farm.get(), scene)) return;
        if (IslandContext.isBound(level, pos) && IslandContext.farmInstance(level, pos)
                .filter(farm.get().getInstanceId()::equals).isEmpty()) return;
        boolean open = departure || (west ? IslandParrotWorks.WEST.completed(farm.get())
                : NorthTurtlePassage.open(GoldenWalnutData.get(player.server,
                        farm.get().getInstanceId()), level.getGameTime()));
        // Keep the scene streamed even when entering from a distant trail.
        // The tracker remembers the entry point and restores it on completion or skip.
        if (open && ServerCutsceneTracker.startEvent(player, scene)) {
            if (departure) {
                com.stardew.craft.npc.runtime.NpcDialogueEventData.get(player.server)
                        .activate(player.getUUID(), "LeoDeparture", 0);
                ModTeleport.to(player, level, 175.5, 60, 1918.5, 0, 0);
            } else if (west) ModTeleport.to(player, level, 141.5, 60, 1925.5, 0, 0);
            else ModTeleport.to(player, level, 148.5, 62, 1799.5, 180, 0);
        }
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
        return new ResourceLocation("stardewcraft", "leo_shore/" + farm.getInstanceId());
    }

    public static void finish(ServerPlayer player, String event) {
        if (DEPARTURE.equals(event)) {
            LeoMainlandArrival.finish(player);
            return;
        }
        if (!SHORE.equals(event)) return;
        var level = player.serverLevel();
        IslandParrotWorks.WEST.farm(level).ifPresent(farm -> {
            var storage = player.server.getCommandStorage();
            var key = absenceKey(farm);
            var data = storage.get(key).copy();
            data.putInt("AwayOnDay", StardewTimeManager.get().getAbsoluteDay());
            storage.set(key, data);
        });
    }

    public static boolean awayToday(ServerLevel level) {
        var valley = level.getServer().getLevel(ModDimensions.STARDEW_VALLEY);
        return valley != null && IslandParrotWorks.WEST.farm(valley).map(farm -> {
            var data = level.getServer().getCommandStorage().get(absenceKey(farm));
            return data.contains("AwayOnDay") && data.getInt("AwayOnDay") == StardewTimeManager.get().getAbsoluteDay();
        }).orElse(false);
    }
}
