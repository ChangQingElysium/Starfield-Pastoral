package com.stardew.craft.client.cutscene;

import com.mojang.blaze3d.systems.RenderSystem;
import com.stardew.craft.StardewCraft;
import com.stardew.craft.cutscene.command.EventCommand;
import com.stardew.craft.cutscene.runtime.EventPlayer;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderGuiEvent;

import java.util.ArrayList;
import java.util.Random;

/** The distant sky sequence that follows MarILDA's in-world launch in event 10. */
@EventBusSubscriber(modid = StardewCraft.MODID, value = Dist.CLIENT)
public final class MarildaSkyFlight implements EventCommand {
    private static final ResourceLocation ART = ResourceLocation.fromNamespaceAndPath(
            StardewCraft.MODID, "textures/event/maru/robot_sky.png");
    private static final int HEIGHT = 180;
    private static MarildaSkyFlight active;
    private final ArrayList<ShootingStar> stars = new ArrayList<>();
    private final Random random = new Random();
    private int tick;
    private float background;
    private float previousBackground;
    private boolean done;

    private record ShootingStar(int born, float across, float height) {}

    @Override public void start(EventPlayer player) {
        tick = 0;
        fadeTicks = 0;
        background = previousBackground = HEIGHT - 640;
        stars.clear();
        active = this;
        done = false;
    }

    private static float robotY(float ticks) { return HEIGHT - ticks * .9375F; }

    @Override public void tick(EventPlayer player) {
        previousBackground = background;
        float y = robotY(tick++);
        background += 1.5625F * (1.35F - 4.25F / Math.max(5, y / 5));
        if (y < 0 && random.nextFloat() < .015F)
            stars.add(new ShootingStar(tick, random.nextFloat(), random.nextFloat() * HEIGHT / 2));
        stars.removeIf(star -> tick - star.born() >= 8);
        if (robotY(tick) < -128 && ++fadeTicks >= 55) {
            clear();
            done = true;
        }
    }

    private int fadeTicks;
    @Override public boolean isComplete() { return done; }
    @Override public void onSkip(EventPlayer player) { clear(); done = true; }
    public static void clear() { active = null; }

    @SubscribeEvent public static void render(RenderGuiEvent.Post event) {
        if (active == null) return;
        var g = event.getGuiGraphics();
        float scale = g.guiHeight() / (float) HEIGHT;
        int width = Mth.ceil(g.guiWidth() / scale);
        float partial = event.getPartialTick().getGameTimeDeltaPartialTick(false);
        g.pose().pushPose();
        g.pose().translate(0, 0, 1000);
        g.pose().scale(scale, scale, 1);
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        active.draw(g, width, partial);
        g.pose().popPose();
        RenderSystem.setShaderColor(1, 1, 1, 1);
        RenderSystem.disableBlend();
    }

    private void draw(GuiGraphics g, int width, float partial) {
        float clock = Math.max(0, tick - 1 + partial);
        int sky = Math.round(Mth.lerp(partial, previousBackground, background));
        g.fill(0, 0, width, HEIGHT, 0xff070719);
        g.blit(ART, 0, sky, width, 640, 140, 188, 1, 84, 639, 272);
        for (int layer = 0; layer < 4; layer++) {
            g.setColor(1, 1, 1, Math.min(1, .5F + layer * .25F));
            for (int x = 0; x < width; x += 639)
                g.blit(ART, x, sky - 188 * layer, 0, 0, 639, 188, 639, 272);
        }
        g.setColor(1, 1, 1, 1);
        int x = width / 2;
        for (int born = 10; born <= clock; born += 7) {
            float frames = (clock - born) * 3;
            if (frames >= 350) continue;
            g.setColor(1, 1, 1, Math.max(0, 1 - frames * .0025F));
            int px = x - (int)(.000125F * frames * frames);
            int py = (int)(robotY(born) + 18 - .225F * frames + .00075F * frames * frames);
            int frame = Math.min(3, (int)(clock - born) / 30);
            g.blit(ART, px, py, frame * 15, 215, 15, 20, 639, 272);
        }
        g.setColor(1, 1, 1, 1);
        g.blit(ART, x, Math.round(robotY(clock)), ((int) clock % 4) * 15, 188, 15, 27, 639, 272);
        for (var star : stars) {
            float age = Math.max(0, clock - star.born());
            g.blit(ART, (int)(star.across() * width + 3 * age), (int)(star.height() + 3 * age),
                    Math.min(4, (int)(age / 1.6F)) * 16, 235, 16, 16, 639, 272);
        }
        if (fadeTicks > 0) g.fill(0, 0, width, HEIGHT, (Math.min(255, fadeTicks * 255 / 55) << 24));
    }
}
