package com.stardew.craft.client.festival;

import com.stardew.craft.client.font.StardewFonts;
import com.stardew.craft.network.payload.FairGameHudPayload;
import com.stardew.craft.network.payload.FairSlingshotGameActionPayload;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import com.stardew.craft.port.net.neoforged.fml.common.EventBusSubscriber;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.client.event.RenderGuiEvent;
import net.minecraftforge.client.event.ScreenEvent;
import com.stardew.craft.port.net.neoforged.neoforge.network.PacketDistributor;
import net.minecraft.client.gui.screens.PauseScreen;

@EventBusSubscriber(modid = "stardewcraft", value = Dist.CLIENT)
public final class FairGameHud {
    private static FairGameHudPayload state = FairGameHudPayload.HIDDEN;

    private FairGameHud() {}

    public static void update(FairGameHudPayload value) { state = value; }

    @SubscribeEvent public static void disconnect(ClientPlayerNetworkEvent.LoggingOut event) {
        state = FairGameHudPayload.HIDDEN;
    }

    @SubscribeEvent public static void pause(ScreenEvent.Opening event) {
        if (state.game() != FairGameHudPayload.FISHING || !(event.getNewScreen() instanceof PauseScreen)) return;
        event.setCanceled(true);
        PacketDistributor.sendToServer(new FairSlingshotGameActionPayload(FairSlingshotGameActionPayload.EXIT_FISHING));
    }

    @SubscribeEvent public static void render(RenderGuiEvent.Post event) {
        var mc = Minecraft.getInstance();
        if (mc.player == null || state.game() == 0 || mc.options.hideGui) return;
        var graphics = event.getGuiGraphics();
        var font = StardewFonts.dialogue();
        int line = StardewFonts.lineHeight(font) + 3;
        boolean fishing = state.game() == FairGameHudPayload.FISHING;
        String prefix = fishing ? "stardewcraft.fair.fishing." : "stardewcraft.fair.slingshot.";
        int seconds = Math.max(0, (state.ticks() + 19) / 20);
        String time = fishing ? String.format(java.util.Locale.ROOT, "%d:%02d", seconds / 60, seconds % 60) : Integer.toString(seconds);
        int x = fishing ? 4 : 8;
        graphics.drawString(font, Component.translatable(prefix + "score", state.score()), x, 8, 0xffffffff);
        graphics.drawString(font, Component.translatable(prefix + "time", time), x, 8 + line, 0xffffffff);
        if (state.accuracy() >= 0) graphics.drawString(font, Component.translatable(prefix + "acc_short", state.accuracy()), x, 8 + 2 * line, 0xffffffff);
    }
}
