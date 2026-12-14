package com.stardew.craft.farm;

import com.stardew.craft.mail.MailService;
import net.minecraft.server.level.ServerPlayer;

/** The society checks the current collection each morning. Opening its letter teaches the blueprint. */
public final class RarecrowSocietyMail {
    private static final String LETTER = "RarecrowSociety";

    private RarecrowSocietyMail() {}

    public static void onNewDay(ServerPlayer player) {
        if (MailService.hasOrWillReceiveMail(player, LETTER) || player.getRandom().nextDouble() >= 0.905) return;
        var server = player.server;
        var farms = FarmInstanceRegistry.get(server);
        var farm = farms.getFarmForPlayer(player.getUUID());
        if (farm == null || !farm.isFarmer(player.getUUID())) return;

        WorldRewardSearch.prepare(server).thenRunAsync(() -> {
            if (server.getPlayerList().getPlayer(player.getUUID()) == player
                    && farms.getFarmForPlayer(player.getUUID()) == farm
                    && !MailService.hasOrWillReceiveMail(player, LETTER)
                    && WorldRewardSearch.hasRarecrowCollection(player, farm))
                MailService.addMail(player, LETTER);
        }, server);
    }
}
