package com.stardew.craft.client.cutscene;

import com.mojang.blaze3d.systems.RenderSystem;
import com.stardew.craft.StardewCraft;
import com.stardew.craft.cutscene.command.EventCommand;
import com.stardew.craft.cutscene.runtime.EventPlayer;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderGuiEvent;

/** Screen-local sprites from Event.AddSpecificTemporarySprite: grandpaSpirit and grandpaNight. */
@EventBusSubscriber(modid = StardewCraft.MODID, value = Dist.CLIENT)
public record GrandpaDream(Phase phase) implements EventCommand {
    public enum Phase { SPIRIT, NIGHT, FADE }
    private static final ResourceLocation CURSORS = ResourceLocation.fromNamespaceAndPath(StardewCraft.MODID, "textures/gui/cursors.png");
    private static final ResourceLocation SPARKLES = ResourceLocation.fromNamespaceAndPath(StardewCraft.MODID, "textures/gui/overnight/animations.png");
    private static int spiritTick, nightTick, fadeTick;
    private static long session;

    @Override public void start(EventPlayer player) {
        int tick = player.presentationTick();
        switch (phase) {
            case SPIRIT -> { session = player.sessionId(); spiritTick = tick; nightTick = fadeTick = -1; }
            case NIGHT -> nightTick = tick;
            case FADE -> fadeTick = tick;
        }
    }

    @Override public void tick(EventPlayer player) {}
    @Override public boolean isComplete() { return true; }

    @SubscribeEvent public static void draw(RenderGuiEvent.Post event) {
        var story = EventPlayer.get();
        if (!story.isRunning() || session == 0 || session != story.sessionId()) return;
        var g = event.getGuiGraphics();
        float tick = story.presentationTick() + event.getPartialTick().getGameTimeDeltaPartialTick(false);
        float elapsed = tick - spiritTick;
        float scale = g.guiHeight() / 720f;
        int width = (int)Math.ceil(g.guiWidth() / scale);
        g.pose().pushPose();
        try {
            g.pose().scale(scale, scale, 1);
            g.fill(0, 0, width, 720, 0xff000000);
            RenderSystem.enableBlend();
            RenderSystem.defaultBlendFunc();
            if (nightTick >= 0) {
                float opacity = Math.min(1, .01f + .006f * (tick - nightTick));
                g.setColor(0, 1, 1, opacity);
                g.blit(CURSORS, 0, 64, 2556, 704, 0, 1453, 639, 176, 704, 2256);
                g.setColor(0, 0, 1, opacity);
                g.blit(CURSORS, 0, 768, 2556, 704, 639, 1453, -639, 176, 704, 2256);
            }
            int x = Math.round(width / 2f + (float)Math.sin(elapsed * Math.PI / 30) * 16);
            int y = Math.round(360 - 640 + Math.min(512, elapsed * 3));
            g.setColor(1, 1, 1, 1);
            g.blit(CURSORS, x, y, 72, 140, 555, 1956, 18, 35, 704, 2256);
            for (int i = 1; i <= 19; i++) {
                float age = elapsed - 10 * i;
                if (age < 0 || age >= 16) continue;
                int birthX = Math.round(width / 2f + (float)Math.sin(i * Math.PI / 3) * 16);
                int birthY = 360 - 640 + Math.min(512, 30 * i);
                g.blit(SPARKLES, birthX + 32, birthY + 32, 64, 64, (int)(age / 2) * 64, 640, 64, 64, 640, 3328);
            }
            if (fadeTick >= 0) {
                int alpha = Math.clamp(Math.round((tick - fadeTick) * 255 / 20), 0, 255);
                g.fill(0, 0, width, 720, alpha << 24);
            }
        } finally {
            g.flush();
            g.setColor(1, 1, 1, 1);
            RenderSystem.disableBlend();
            g.pose().popPose();
        }
    }
}
