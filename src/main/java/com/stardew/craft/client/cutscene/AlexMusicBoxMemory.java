package com.stardew.craft.client.cutscene;

import com.mojang.blaze3d.systems.RenderSystem;
import com.stardew.craft.StardewCraft;
import com.stardew.craft.cutscene.command.EventCommand;
import com.stardew.craft.cutscene.runtime.EventPlayer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Mob;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderGuiEvent;

/** JoshMom is a screen-local memory: the notes detach at their individual spawn times. */
@EventBusSubscriber(modid = StardewCraft.MODID, value = Dist.CLIENT)
public final class AlexMusicBoxMemory implements EventCommand {
    private static final ResourceLocation ATLAS = ResourceLocation.fromNamespaceAndPath(
            StardewCraft.MODID, "textures/gui/events/alex_music_box_memory.png");
    private static final int DURATION = 400;
    private static java.util.UUID actorId;
    private static int started;
    private int elapsed;

    @Override
    public void start(EventPlayer story) {
        Mob alex = story.getActor("alex");
        actorId = alex == null ? null : alex.getUUID();
        started = story.presentationTick();
        elapsed = 0;
    }

    @Override
    public void tick(EventPlayer story) {
        elapsed = story.presentationTick() - started;
        if (elapsed >= DURATION) actorId = null;
    }

    @Override
    public boolean isComplete() { return elapsed >= DURATION; }

    @SubscribeEvent
    public static void draw(RenderGuiEvent.Post event) {
        var story = EventPlayer.get();
        if (actorId == null || !story.isRunning()) return;
        Mob alex = story.getActor("alex");
        if (alex == null || !actorId.equals(alex.getUUID())) return;
        var g = event.getGuiGraphics();
        double ticks = story.presentationTick() - started + event.getPartialTick().getGameTimeDeltaPartialTick(false);
        if (ticks < 0 || ticks >= DURATION) return;
        float scale = g.guiHeight() / 1080f;
        float center = g.guiWidth() / (2 * scale);
        int x = Math.round(center + (float) (32 * Math.sin(Math.PI * ticks / 20)));
        int y = (int) Math.round(1080 - 3.75 * ticks);
        g.pose().pushPose();
        try {
            g.pose().scale(scale, scale, 1);
            RenderSystem.enableBlend();
            RenderSystem.defaultBlendFunc();
            g.setColor(1, 1, 1, .6f);
            g.blit(ATLAS, x, y, 232, 260, ((int) ticks / 15 % 2) * 58, 0, 58, 65, 116, 75);
            for (int note = 1; note <= 19; note++) {
                double frames = (ticks - note * 20) * 3;
                if (frames < 0 || frames >= 100) continue;
                // At each whole second, the parent's two-second sine crosses its centre.
                int nx = (int) Math.round(center + 64 - frames);
                int ny = (int) Math.round(1080 - note * 75 + 32 - frames);
                g.setColor(1, 1, 1, (float) (1 - frames * .01));
                g.blit(ATLAS, nx, ny, 28, 40, 0, 65, 7, 10, 116, 75);
            }
        } finally {
            g.flush();
            g.setColor(1, 1, 1, 1);
            RenderSystem.disableBlend();
            g.pose().popPose();
        }
    }
}
