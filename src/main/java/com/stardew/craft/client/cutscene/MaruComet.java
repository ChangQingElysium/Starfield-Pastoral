package com.stardew.craft.client.cutscene;

import com.mojang.blaze3d.systems.RenderSystem;
import com.stardew.craft.client.font.StardewFonts;
import com.stardew.craft.client.gui.common.StardewGuiViewport;
import com.stardew.craft.cutscene.command.EventCommand;
import com.stardew.craft.cutscene.runtime.EventPlayer;
import java.util.ArrayList;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderGuiEvent;

/** The timed telescope view of Mountain/5183338, in the source atlas's native pixel coordinates. */
@EventBusSubscriber(modid = "stardewcraft", value = Dist.CLIENT)
public final class MaruComet implements EventCommand {
    private static final ResourceLocation ATLAS = ResourceLocation.parse("stardewcraft:textures/event/maru/comet.png");
    private static final int[] CAPTIONS = {10000, 16000, 20000, 25000, 28000};
    private static MaruComet active;
    private final RandomSource random = RandomSource.create();
    private final ArrayList<Flyby> particles = new ArrayList<>();
    private int ticks;

    private record Flyby(int born, int x, int y, float speed, int size) {}

    @Override public void start(EventPlayer player) {
        ticks = 0;
        particles.clear();
        active = this;
    }

    @Override public void tick(EventPlayer player) {
        if (ticks % 4 == 0) {
            boolean bottom = random.nextBoolean();
            addFlyby(bottom, .2F, 8);
            addFlyby(bottom, .3F, 10);
            addFlyby(bottom, .1F, 6);
        }
        ticks++;
        particles.removeIf(p -> p.y - (ticks - p.born) * 50 * p.speed < -143);
        if (isComplete()) clear();
    }

    private void addFlyby(boolean bottom, float speed, int size) {
        particles.add(new Flyby(ticks, bottom ? random.nextInt(143) : -8,
                bottom ? 8 : -random.nextInt(143), speed, size));
    }

    @Override public boolean isComplete() { return ticks >= 720; }
    @Override public void onSkip(EventPlayer player) { clear(); }
    public static void clear() { active = null; }

    @SubscribeEvent public static void render(RenderGuiEvent.Post event) {
        if (active == null) return;
        var g = event.getGuiGraphics();
        float scale = Math.min((float)StardewGuiViewport.REFERENCE_SCALE / StardewGuiViewport.renderScale(),
                Math.min(g.guiWidth() / 143f, g.guiHeight() / 165f));
        float partial = event.getPartialTick().getGameTimeDeltaPartialTick(false);
        g.pose().pushPose();
        g.pose().translate(g.guiWidth() * .5, g.guiHeight() * .5, 1050);
        g.pose().scale(scale, scale, 1);
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        try {
            active.draw(g, Mth.ceil(g.guiWidth() / (2 * scale)), Mth.ceil(g.guiHeight() / (2 * scale)), partial);
        } finally {
            g.setColor(1,1,1,1);
            g.pose().popPose();
            RenderSystem.disableBlend();
        }
    }

    void draw(GuiGraphics g, int halfWidth, int halfHeight, float partial) {
        float ms = Math.max(0, (ticks - 1 + partial) * 50);
        g.fill(-halfWidth,-halfHeight,halfWidth,halfHeight,0xFF000000);
        int shift = (int)(ms / 2 % 808) / 4;
        for (int offset : new int[]{shift, shift + 202})
            g.blit(ATLAS,-71 + offset - 265,71 - offset,247,0,265,240,512,383);
        g.blit(ATLAS,-71,-71,143 * ((int)ms / 100 % 3),240,143,143,512,383);
        g.setColor(1,1,1,.4f);
        for (var particle : particles) {
            float move = Math.max(0,ms - particle.born * 50) * particle.speed;
            int x = -71 + Math.round(particle.x + move), y = 71 + Math.round(particle.y - move);
            g.blit(ATLAS,x,y,particle.size,particle.size,0,0,8,8,512,383);
        }
        g.setColor(1,1,1,1);
        g.blit(ATLAS,-71,-71,0,97,143,143,512,383);
        g.fill(-halfWidth,-halfHeight,-71,halfHeight,0xFF000000);
        g.fill(71,-halfHeight,halfWidth,halfHeight,0xFF000000);
        g.fill(-71,-halfHeight,71,-71,0xFF000000);
        g.fill(-71,71,71,halfHeight,0xFF000000);
        int caption = CAPTIONS.length - 1;
        while (caption >= 0 && ms < CAPTIONS[caption]) caption--;
        if (caption >= 0) {
            var font = StardewFonts.spriteTextColored();
            String line = Component.translatable("event.maru.comet.scope" + (caption + 1)).getString();
            // Wrap the full sentence once so revealing its letters doesn't move its centre.
            var rows = font.split(Component.literal(line), 2 * halfWidth);
            int step = StardewFonts.lineHeight(font);
            int y = Math.min(79,halfHeight - rows.size() * step);
            int remaining = 1 + (int)((ms - CAPTIONS[caption]) / (1000f / 30));
            for (var row : rows) {
                var visible = new StringBuilder();
                int[] count = {0};
                int limit = remaining;
                row.accept((index,style,cp) -> {
                    if (count[0]++ < limit) visible.appendCodePoint(cp);
                    return true;
                });
                g.drawString(font,visible.toString(),-font.width(row)/2,y,0xFF6E2BFF,false);
                remaining -= count[0];
                y += step;
            }
        }
        float fade = Mth.clamp(Math.max(1 - ms / 1000, (ms - 35000) / 1000),0,1);
        if (fade > 0) g.fill(-halfWidth,-halfHeight,halfWidth,halfHeight,Math.round(fade * 255) << 24);
    }
}
