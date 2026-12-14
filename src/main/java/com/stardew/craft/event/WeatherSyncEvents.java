package com.stardew.craft.event;

import com.stardew.craft.StardewCraft;
import com.stardew.craft.core.ModDimensions;
import com.stardew.craft.weather.ClientWeatherCache;
import com.stardew.craft.weather.WeatherManager;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.api.distmarker.Dist;
import com.stardew.craft.port.net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import com.stardew.craft.port.net.neoforged.fml.common.EventBusSubscriber;
import net.minecraftforge.event.entity.player.PlayerEvent;

/**
 * 天气数据同步事件处理器
 */
@EventBusSubscriber(modid = StardewCraft.MODID)
public class WeatherSyncEvents {
    
    /**
     * 玩家登录时同步天气数据
     */
    @SubscribeEvent
    public static void onPlayerLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            ServerLevel level = player.serverLevel();
            syncWeatherToPlayer(player, level);
            StardewCraft.LOGGER.info("Player {} logged in, syncing weather", player.getName().getString());
        }
    }
    
    /**
     * 玩家切换维度时同步新维度的天气数据
     */
    @SubscribeEvent
    public static void onPlayerChangeDimension(PlayerEvent.PlayerChangedDimensionEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            ServerLevel level = player.serverLevel();
            syncWeatherToPlayer(player, level);
            StardewCraft.LOGGER.info("Player {} changed dimension, syncing weather", player.getName().getString());
        }
    }
    
    @SuppressWarnings("null")
    private static void syncWeatherToPlayer(ServerPlayer player, ServerLevel level) {
        if (!syncsWeather(level.dimension())) {
            return;
        }

        WeatherManager.syncPlayer(player, true);
    }

    @SubscribeEvent
    public static void onWeatherContextTick(PlayerTickEvent.Post event) {
        if (event.getEntity() instanceof ServerPlayer player && player.tickCount % 10 == 0
                && syncsWeather(player.level().dimension())) {
            WeatherManager.syncPlayer(player, false);
        }
    }

    /** The valley and the per-farm island instances both have visible weather. */
    static boolean syncsWeather(net.minecraft.resources.ResourceKey<net.minecraft.world.level.Level> dimension) {
        return ModDimensions.STARDEW_VALLEY.equals(dimension) || ModDimensions.GINGER_ISLAND.equals(dimension);
    }

    /**
     * 客户端事件处理器
     */
    @EventBusSubscriber(modid = StardewCraft.MODID, value = Dist.CLIENT)
    public static class ClientEvents {
        
        /**
         * 客户端断开连接时清空天气缓存
         */
        @SubscribeEvent
        public static void onClientDisconnect(net.minecraftforge.client.event.ClientPlayerNetworkEvent.LoggingOut event) {
            ClientWeatherCache.clear();
            StardewCraft.LOGGER.info("Client disconnected, clearing weather cache");
        }
    }
}
