package com.stardew.craft.cutscene.command;

import com.stardew.craft.StardewCraft;
import com.stardew.craft.cutscene.runtime.EventPlayer;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderGuiEvent;

/** Original held screen glow, expressed at 20 game ticks per second. */
@EventBusSubscriber(modid = StardewCraft.MODID, value = Dist.CLIENT)
public record ScreenGlowCommand(int rgb, boolean release) implements EventCommand {
    private static int color;
    private static int startTick = -1;
    private static int releaseTick = -1;

    @Override public void start(EventPlayer player) {
        if (release) {
            releaseTick = player.presentationTick();
        } else {
            color = rgb & 0xFFFFFF;
            startTick = player.presentationTick();
            releaseTick = -1;
        }
    }

    @Override public void tick(EventPlayer player) {}
    @Override public boolean isComplete() { return true; }

    public static void clear() {
        startTick = -1;
        releaseTick = -1;
    }

    @SubscribeEvent public static void render(RenderGuiEvent.Pre event) {
        if (startTick < 0) return;
        float now = EventPlayer.get().presentationTick()
                + event.getPartialTick().getGameTimeDeltaPartialTick(false);
        float riseEnd = releaseTick < 0 ? now : releaseTick;
        float alpha = Math.min(.3f, .015f * (riseEnd - startTick));
        if (releaseTick >= 0) alpha -= .03f * (now - releaseTick);
        if (alpha <= 0) return;
        var gui = event.getGuiGraphics();
        gui.fill(0, 0, gui.guiWidth(), gui.guiHeight(), Math.round(alpha * 255) << 24 | color);
    }
}
