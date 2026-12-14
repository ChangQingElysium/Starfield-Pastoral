package com.stardew.craft.event;

import com.stardew.craft.StardewCraft;
import com.stardew.craft.block.ModBlocks;
import com.stardew.craft.block.utility.MiniJukeboxBlock;
import com.stardew.craft.api.v1.world.StardewLocations;
import com.stardew.craft.api.v1.world.StardewLocation;
import com.stardew.craft.core.FarmAreaResolver;
import com.stardew.craft.core.ModDimensions;
import com.stardew.craft.farm.FarmInstanceAllocator;
import com.stardew.craft.greenhouse.GreenhouseManager;
import com.stardew.craft.mining.IslandStoneRewards;
import com.stardew.craft.weather.WeatherManager;
import java.util.HashMap;
import java.util.Map;
import java.util.WeakHashMap;
import com.stardew.craft.port.net.neoforged.neoforge.event.tick.PlayerTickEvent;
import com.stardew.craft.network.payload.JukeboxPlayPayload;
import com.stardew.craft.network.payload.OpenJukeboxPayload;
import com.stardew.craft.sound.JukeboxData;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import com.stardew.craft.port.net.neoforged.fml.common.EventBusSubscriber;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import com.stardew.craft.port.net.neoforged.neoforge.network.PacketDistributor;

/**
 * 拦截唱片机方块的右键交互 → 打开选曲 GUI。
 * 按服务端天气和听众距离同步播放状态。
 */
@SuppressWarnings("removal")
@EventBusSubscriber(modid = StardewCraft.MODID, bus = EventBusSubscriber.Bus.FORGE)
public final class JukeboxInteractHandler {
    private JukeboxInteractHandler() {}

    @SuppressWarnings("null")
    @SubscribeEvent
    public static void onRightClickJukebox(PlayerInteractEvent.RightClickBlock event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        if (event.getHand() != InteractionHand.MAIN_HAND) return;

        var state = player.level().getBlockState(event.getPos());
        if (!state.is(ModBlocks.JUKEBOX.get())) return;

        ServerLevel level = player.serverLevel();
        var root = ((MiniJukeboxBlock) state.getBlock()).findMainPos(level, event.getPos(), state);
        if (root == null) return;
        String reason = selectionBlocked(level, root);
        if (reason != null) {
            player.displayClientMessage(net.minecraft.network.chat.Component.translatable(reason), true);
            event.setCanceled(true);
            event.setCancellationResult(InteractionResult.SUCCESS);
            return;
        }
        String currentTrack = JukeboxData.get(level).getTrack(root);

        PacketDistributor.sendToPlayer(player, new OpenJukeboxPayload(root, currentTrack,
                com.stardew.craft.sound.JukeboxTrackRegistry.availableIds(
                        com.stardew.craft.player.PlayerDataManager.getPlayerData(player).getSongsHeard())));
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.SUCCESS);
    }

    @javax.annotation.Nullable
    public static String selectionBlocked(ServerLevel level, BlockPos pos) {
        if (MiniJukeboxBlock.isSaloonSite(level, pos) || com.stardew.craft.farm.FarmhouseInterior.isCellar(level, pos)) return null;
        boolean farm = FarmInstanceAllocator.isInFarmInstanceRegion(pos) && FarmAreaResolver.isInAnyFarm(level, pos);
        boolean greenhouse = GreenhouseManager.isInGreenhouseInterior(level, pos);
        var locations = StardewLocations.hierarchy(level.dimension().location(), pos);
        if (!farm && !greenhouse && locations.stream().noneMatch(IslandStoneRewards::isWest))
            return "message.stardewcraft.jukebox.not_farm_play";
        // The upper cell of the machine contributes to the motion-blocking heightmap.
        boolean underFarmRoof = farm && pos.above(2).getY() < level.getHeight(
                net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, pos.getX(), pos.getZ());
        boolean indoors = underFarmRoof || greenhouse || locations.stream().anyMatch(StardewLocation::indoor);
        return !indoors && WeatherManager.isRaining(level, pos) ? "message.stardewcraft.jukebox.outdoor_rainy" : null;
    }

    /** Weather suppresses the bright face without forgetting a saved selection. Also migrate old upper-cell selections. */
    @SubscribeEvent public static void refreshMachines(com.stardew.craft.port.net.neoforged.neoforge.event.tick.LevelTickEvent.Post event) {
        if (!(event.getLevel() instanceof ServerLevel level) || level.getGameTime() % 20 != 0) return;
        var data = JukeboxData.get(level);
        if (data.selections().isEmpty()) return;
        var valley = level.getServer().getLevel(ModDimensions.STARDEW_VALLEY);
        boolean greenRain = valley != null && "GreenRain".equals(WeatherManager.getCurrentWeather(valley));
        for (var pos : java.util.List.copyOf(data.selections().keySet())) {
            if (!level.hasChunkAt(pos)) continue;
            var state = level.getBlockState(pos);
            if (!(state.getBlock() instanceof MiniJukeboxBlock machine)) continue;
            var root = machine.findMainPos(level, pos, state);
            if (root == null || MiniJukeboxBlock.isSaloonSite(level, root)) {
                data.setTrack(pos, "");
                continue;
            }
            if (!root.equals(pos)) {
                if (data.getTrack(root).isEmpty()) data.setTrack(root, data.getTrack(pos));
                data.setTrack(pos, "");
            }
            MiniJukeboxBlock.showPlaying(level, root, !greenRain && selectionBlocked(level, root) == null);
        }
    }

    private record Listener(ServerLevel level, Map<BlockPos, String> tracks) {}
    private static final Map<ServerPlayer, Listener> listeners = new WeakHashMap<>();

    @SubscribeEvent
    public static void tickListener(PlayerTickEvent.Post event) {
        if (event.getEntity() instanceof ServerPlayer player && player.tickCount % 10 == 0) sync(player);
    }

    public static void sync(ServerPlayer player) {
        var level = player.serverLevel();
        var previous = listeners.get(player);
        var saved = JukeboxData.get(level).selections();
        if (saved.isEmpty() && previous == null) return;
        var next = new HashMap<BlockPos, String>();
        // GameLocation.IsMiniJukeboxPlaying reads the default valley weather, including indoors.
        var valley = level.getServer().getLevel(ModDimensions.STARDEW_VALLEY);
        if (!saved.isEmpty() && valley != null && !"GreenRain".equals(WeatherManager.getCurrentWeather(valley))) {
            saved.forEach((pos, track) -> {
                if (pos.distToCenterSqr(player.position()) > 4096 || !level.isLoaded(pos)) return;
                var state = level.getBlockState(pos);
                if (!(state.getBlock() instanceof MiniJukeboxBlock machine)) return;
                var root = machine.findMainPos(level, pos, state);
                if (root != null && !MiniJukeboxBlock.isSaloonSite(level, root) && selectionBlocked(level, root) == null)
                    next.put(root, saved.getOrDefault(root, track));
            });
        }
        if (previous != null) previous.tracks().keySet().forEach(pos -> {
            if (!next.containsKey(pos)) PacketDistributor.sendToPlayer(player, new JukeboxPlayPayload(pos, ""));
        });
        next.forEach((pos, track) -> {
            if (previous == null || previous.level() != level || !track.equals(previous.tracks().get(pos)))
                PacketDistributor.sendToPlayer(player, new JukeboxPlayPayload(pos, track));
        });
        if (next.isEmpty()) listeners.remove(player);
        else listeners.put(player, new Listener(level, next));
    }
}
