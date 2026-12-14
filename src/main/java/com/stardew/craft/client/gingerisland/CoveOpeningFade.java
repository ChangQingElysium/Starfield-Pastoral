package com.stardew.craft.client.gingerisland;

import com.stardew.craft.StardewCraft;
import com.stardew.craft.client.fishing.FishingMinigameHud;
import com.stardew.craft.client.fishing.FishingPresentationClient;
import com.stardew.craft.core.ModDimensions;
import com.stardew.craft.cutscene.runtime.EventPlayer;
import com.stardew.craft.cutscene.runtime.EventScreenFade;
import com.stardew.craft.gingerisland.IslandInstanceSlots;
import com.stardew.craft.gingerisland.SoutheastBeachPassage;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import com.stardew.craft.port.net.neoforged.fml.common.EventBusSubscriber;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import com.stardew.craft.port.net.neoforged.neoforge.client.event.ClientTickEvent;

/** A visitor finishes the current interaction before the cave opening fades to the beach. */
@EventBusSubscriber(modid = StardewCraft.MODID, value = Dist.CLIENT)
public final class CoveOpeningFade {
    private static final int FADE_TICKS = 8;
    private static ClientLevel cave;
    private static Runnable whenDark;
    private static int ticks;
    private static long fadeSequence;

    private CoveOpeningFade() {}

    public static void check(Runnable ready) {
        var mc = Minecraft.getInstance();
        if (cave != null || !inCave(mc) || EventScreenFade.isActive() || busy(mc)) return;
        cave = mc.level;
        ticks = 0;
        whenDark = ready;
        EventScreenFade.startFadeToBlack(FADE_TICKS);
        fadeSequence = EventScreenFade.sequence();
    }

    private static boolean inCave(Minecraft mc) {
        if (mc.level == null || mc.player == null) return false;
        var at = mc.player.blockPosition();
        return (mc.level.dimension() == ModDimensions.STARDEW_VALLEY || mc.level.dimension() == IslandInstanceSlots.DIMENSION)
                && mc.player.isAlive() && !mc.player.isSpectator()
                && SoutheastBeachPassage.insideCove(at.subtract(IslandInstanceSlots.translation(mc.level, at)));
    }

    private static boolean busy(Minecraft mc) {
        if (mc.screen != null || EventPlayer.get().isRunning() || FishingMinigameHud.active()) return true;
        var rod = FishingPresentationClient.state(mc.player);
        return rod != null && rod.finishing() && rod.busy();
    }

    @SubscribeEvent public static void tick(ClientTickEvent.Post event) {
        if (cave == null) return;
        var mc = Minecraft.getInstance();
        ++ticks;
        if (fadeSequence != EventScreenFade.sequence() || mc.level != cave || !inCave(mc) || busy(mc) || ticks > FADE_TICKS + 40) {
            cave = null;
            whenDark = null;
            EventScreenFade.release(fadeSequence, FADE_TICKS);
        } else if (ticks > FADE_TICKS && whenDark != null) {
            whenDark.run();
            whenDark = null;
        }
    }

    @SubscribeEvent public static void logout(ClientPlayerNetworkEvent.LoggingOut event) {
        cave = null;
        whenDark = null;
    }
}
