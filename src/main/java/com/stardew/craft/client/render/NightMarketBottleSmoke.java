package com.stardew.craft.client.render;

import com.stardew.craft.core.ModDimensions;
import com.stardew.craft.festival.NightMarketSmokeJarBlock;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.util.Mth;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;

/** BeachNightMarket.UpdateWhenCurrentLocation. The jar smokes whenever the boat is moored. */
@EventBusSubscriber(modid = "stardewcraft", value = Dist.CLIENT)
public final class NightMarketBottleSmoke {
    private static final int PERIOD = 25;
    private static final int LIFETIME = 50;

    private NightMarketBottleSmoke() {}

    @SubscribeEvent
    public static void draw(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_PARTICLES) return;
        var mc = Minecraft.getInstance();
        var level = mc.level;
        var eye = event.getCamera().getPosition();
        var base = NightMarketSmokeJarBlock.BERTH;
        if (level == null || level.dimension() != ModDimensions.STARDEW_VALLEY
                || !base.closerToCenterThan(eye, 64) || !level.hasChunkAt(base)
                || !NightMarketSmokeJarBlock.installed(level)) return;

        long tick = level.getGameTime();
        long latest = tick - Math.floorMod(tick, PERIOD);
        var buffers = mc.renderBuffers().bufferSource();
        for (long birth = latest - PERIOD; birth <= latest; birth += PERIOD) {
            double age = tick - birth + event.getPartialTick().getGameTimeDeltaPartialTick(false);
            if (age >= LIFETIME) continue;
            // Vanilla advances motion and fade at 60 Hz, and selects the three sprites by elapsed milliseconds.
            double frames = age * 3;
            double acceleration = (((Mth.getSeed((int) birth, 38, 35) & 65535) / 65535.0) - .5) / 100;
            double drift = acceleration * frames * (frames - 1) / (2 * 64);
            float width = (float) (9 * (4 + .005 * frames) / 64);
            int alpha = (int) Math.round(255 * (.75 - .005 * frames));
            int frame = Math.min(2, (int) (age / 5));
            // Three transparent rows lie below the first sprite's visible green pixels.
            double y = base.getY() + 21 / 16.0 + frames * .5 / 64 - 3 / 16.0;
            NightMarketSprite.draw(event.getPoseStack(), buffers, eye, base.getX() + .5 + drift, y,
                    base.getZ() + .5, frame * 9, 180, 9, 11, width, (alpha << 24) | 0xffffff);
        }
        buffers.endBatch(RenderType.entityTranslucentEmissive(MermaidSongEffects.SPRITES));
    }
}
