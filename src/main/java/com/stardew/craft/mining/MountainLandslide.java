package com.stardew.craft.mining;

import com.stardew.craft.core.ModDimensions;
import com.stardew.craft.mail.MailRegistry;
import com.stardew.craft.mail.MailService;
import com.stardew.craft.player.PlayerDataManager;
import com.stardew.craft.time.StardewTimeManager;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.Level;

/** Mountain.DayUpdate opens the public Mines on world day five. */
public final class MountainLandslide {
    public static final String LETTER = "landslideDone";

    private MountainLandslide() {}

    /** The pile across the two door columns extends one cell towards the approach. */
    public static boolean occupies(Level level, BlockPos pos) {
        if (pos.getX() < 83 || pos.getX() > 84 || pos.getZ() < -146 || pos.getZ() > -145
                || pos.getY() < 81 || pos.getY() > (pos.getZ() == -146 ? 83 : 81)
                || level.dimension() != ModDimensions.STARDEW_VALLEY) return false;
        return level.isClientSide
                ? !isCleared(com.stardew.craft.client.hud.StardewTimeHud.getClientTimeCache().getAbsoluteDay())
                : !isCleared();
    }

    public static void deliverToOfflineFarmers(MinecraftServer server) {
        if (!isCleared() || !MailRegistry.contains(LETTER)) return;
        PlayerDataManager.get().getAllPlayerData().forEach((id, data) -> {
            if (server.getPlayerList().getPlayer(id) == null && !MailService.hasOrWillReceiveMail(data, LETTER)) {
                data.addToMailbox(LETTER);
            }
        });
    }

    public static boolean isCleared() {
        return isCleared(StardewTimeManager.get().getAbsoluteDay());
    }

    public static boolean isCleared(int absoluteDay) {
        return absoluteDay >= 5;
    }
}
