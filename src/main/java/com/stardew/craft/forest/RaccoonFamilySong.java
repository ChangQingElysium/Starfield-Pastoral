package com.stardew.craft.forest;

import com.stardew.craft.client.sound.StardewMusicManager;
import com.stardew.craft.cutscene.command.EventCommand;
import com.stardew.craft.cutscene.runtime.EventPlayer;
import com.stardew.craft.sound.ModSounds;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import com.stardew.craft.port.net.neoforged.fml.common.EventBusSubscriber;
import net.minecraftforge.client.event.RenderGuiEvent;

/** One local presentation clock for music, actors, the iris and the six butterfly passes. */
@EventBusSubscriber(modid = "stardewcraft", value = Dist.CLIENT)
public final class RaccoonFamilySong implements EventCommand {
    private static final ResourceLocation IRIS = new ResourceLocation("stardewcraft:textures/forest/raccoon_circle.png");
    private static final ResourceLocation WINGS = new ResourceLocation("stardewcraft:textures/forest/raccoon_butterflies.png");
    private static final float[][] FLIGHT = {{.13f,.38f}, {.23f,.19f}, {.80f,.28f}, {.22f,.77f}, {.74f,.67f}, {.87f,.82f}};
    private static RaccoonFamilySong active;
    private int start;
    private boolean singing, done;

    @Override public void start(EventPlayer story) {
        active = this;
        start = story.presentationTick();
        singing = done = false;
    }
    static double elapsed(float partial) {
        var story = EventPlayer.get();
        if (active == null || story.currentEvent() == null
                || !"raccoon_family_gathering".equals(story.currentEvent().id())) return -1;
        return story.presentationTick() - active.start + partial;
    }
    @Override public void tick(EventPlayer story) {
        int age = story.presentationTick() - start;
        if (!singing && age >= 60) {
            StardewMusicManager.playForCutscene(ModSounds.RACCOON_SONG.get(), false);
            singing = true;
        }
        done = age >= 938;
    }
    @Override public boolean isComplete() { return done; }
    @Override public void onSkip(EventPlayer story) { if (active == this) active = null; }

    @SubscribeEvent public static void frame(RenderGuiEvent.Pre event) {
        double age = elapsed(event.getPartialTick());
        if (age < 0 || age >= 978) return;
        var g = event.getGuiGraphics();
        int w = g.guiWidth(), h = g.guiHeight(), size = Math.min(w, h), x = (w-size)/2, y = (h-size)/2;
        int u = 263 * ((int) (age / 5.94) % 3);
        g.fill(0, 0, x, h, 0xff000000);
        g.fill(x+size, 0, w, h, 0xff000000);
        g.fill(x, 0, x+size, y, 0xff000000);
        g.fill(x, y+size, x+size, h, 0xff000000);
        if (age >= 438) {
            int phase = (int) (age / 2.96) % 6;
            int frame = phase < 4 ? phase : 6 - phase;
            for (int i = 0; i < FLIGHT.length; i++) {
                double t = (age - 438) / 20;
                int bx = x + (int)(size * (FLIGHT[i][0] + .035 * Math.sin(t * (2.6 - .12*i) + i)));
                int by = y + (int)(size * (FLIGHT[i][1] + .012 * Math.sin(t * (2.3 + .10*i) - i)));
                int s = Math.max(6, size/22);
                g.blit(WINGS, bx, by, s, s, frame*16, i*16, 16, 16, 64, 96);
            }
        }
        // Before the second circle the source uses the same three alpha masks tinted black.
        float reveal = (float)com.stardew.craft.port.PortJava.clamp((age - 250)/110, 0, 1);
        g.setColor(reveal, reveal, reveal, 1);
        g.blit(IRIS, x, y, size, size, u, 0, 263, 263, 789, 263);
        g.setColor(1, 1, 1, 1);
    }
}
