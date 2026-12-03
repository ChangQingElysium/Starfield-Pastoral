package com.stardew.craft.weather;

import com.stardew.craft.core.ModDimensions;
import com.stardew.craft.mail.MailService;
import com.stardew.craft.network.GlobalHudMessagePayload;
import com.stardew.craft.player.PlayerDataManager;
import com.stardew.craft.time.StardewTimeManager;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

/** Personal morning notice and first-year shelter letter from Game1's new-day queue. */
public final class GreenRainMorning {
    private static final String LETTER = "GreenRainGus";
    private static final String NOTICE_DAY = "stardewcraft.green_rain_notice_day";

    private GreenRainMorning() {}

    public static void onDawn(ServerLevel valley) {
        if (!"GreenRain".equals(WeatherManager.getCurrentWeather(valley))) return;
        var players = valley.getServer().getPlayerList();
        if (StardewTimeManager.get().getCurrentYear() == 1) {
            // Farmhands who slept offline have individual saved mailboxes as well.
            PlayerDataManager.get().getAllPlayerData().forEach((id, data) -> {
                if (players.getPlayer(id) == null && !MailService.hasOrWillReceiveMail(data, LETTER)) {
                    data.addToMailbox(LETTER);
                }
            });
        }
        for (ServerPlayer player : players.getPlayers()) receive(player, valley);
    }

    public static void onLogin(ServerPlayer player) {
        ServerLevel valley = player.serverLevel().getServer().getLevel(ModDimensions.STARDEW_VALLEY);
        if (valley != null && "GreenRain".equals(WeatherManager.getCurrentWeather(valley))) receive(player, valley);
    }

    private static void receive(ServerPlayer player, ServerLevel valley) {
        var clock = StardewTimeManager.get();
        if (clock.getCurrentYear() == 1 && !MailService.hasOrWillReceiveMail(player, LETTER)) {
            MailService.addMail(player, LETTER);
        }
        if (player.serverLevel() != valley || !WeatherManager.isGreenRainAt(valley, player.blockPosition())) return;
        int day = clock.getAbsoluteDay();
        if (player.getPersistentData().getInt(NOTICE_DAY) == day) return;
        player.getPersistentData().putInt(NOTICE_DAY, day);
        GlobalHudMessagePayload.sendTo(player, Component.translatable("stardewcraft.weather.green_rain_morning"));
    }
}
