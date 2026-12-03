package com.stardew.craft.client.cutscene;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.math.Axis;
import com.stardew.craft.client.gui.common.SdvItemGrabArt;
import com.stardew.craft.cutscene.command.EventCommand;
import com.stardew.craft.cutscene.runtime.EventPlayer;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.util.Mth;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderGuiEvent;

/** The seven trees and drifting spores of WizardHouse/112, drawn from LooseSprites/Cursors. */
@EventBusSubscriber(modid = "stardewcraft", value = Dist.CLIENT)
public final class WizardForestVision implements EventCommand {
    private record Tree(float x, float y, int offsetX, int offsetY, int delay) {}
    private static final Tree[] TREES = {
            new Tree(.5F, .5F, -100, -240, 120), new Tree(.25F, .25F, -100, -120, 180),
            new Tree(.75F, 1F / 3, 0, -120, 240), new Tree(1F / 3, .75F, -60, -120, 300),
            new Tree(2F / 3, 2F / 3, 0, -120, 360), new Tree(.125F, .2F, 0, -120, 390),
            new Tree(2F / 3, .2F, 0, -120, 420)
    };
    private static WizardForestVision active;
    private int ticks;

    @Override public void start(EventPlayer player) {
        ticks = 0;
        active = this;
    }

    @Override public void tick(EventPlayer player) {
        if (++ticks >= 572) {
            com.stardew.craft.cutscene.runtime.EventScreenFade.holdBlack();
            active = null;
        }
    }

    @Override public boolean isComplete() { return ticks >= 572; }

    @Override public void onSkip(EventPlayer player) { active = null; }

    @SubscribeEvent public static void draw(RenderGuiEvent.Post event) {
        if (active == null) return;
        var scene = EventPlayer.get();
        if (!scene.isRunning() || !"wizard_e112".equals(scene.currentEvent().id())) {
            active = null;
            return;
        }
        var g = event.getGuiGraphics();
        float age = active.ticks + event.getPartialTick().getGameTimeDeltaPartialTick(false);
        float scale = g.guiHeight() / 720F;
        int width = (int)Math.ceil(g.guiWidth() / scale);
        g.fill(0, 0, g.guiWidth(), g.guiHeight(), ((int)(217 * Math.min(1, age * .006F)) << 24) | 0x32CD32);
        g.pose().pushPose();
        g.pose().scale(scale, scale, 1);
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        int index = 0;
        for (int row = 0, y = -64; y < 848; row++, y += 128) {
            for (int x = row % 2 == 0 ? -64 : 64; x <= width + 64; x += 128, index++) {
                float elapsed = age - .4F * index;
                if (elapsed <= 0) continue;
                float dx = drift(elapsed, 80, 64), dy = drift(elapsed, 100, 96);
                RenderSystem.setShaderColor(1, 1, 1, Math.min(1, elapsed * .0045F));
                g.pose().pushPose();
                g.pose().translate(x + dx + 16, y + dy + 16, 0);
                int spin = Math.floorMod(Integer.rotateLeft(index * 0x9E3779B9, 13), 3) - 1;
                g.pose().mulPose(Axis.ZP.rotationDegrees(spin * elapsed * (540F / 256F)));
                g.pose().scale(4, 4, 1);
                g.blit(SdvItemGrabArt.CURSORS, -4, -4, index % 2 == 0 ? 375 : 367, 1969, 8, 8, 704, 2256);
                g.pose().popPose();
            }
        }
        for (int i = TREES.length - 1; i >= 0; i--) {
            Tree tree = TREES[i];
            float elapsed = age - tree.delay;
            if (elapsed <= 0) continue;
            RenderSystem.setShaderColor(1, 1, 1, Math.min(1, elapsed * .003F));
            float size = 3 + .012F * elapsed;
            g.pose().pushPose();
            g.pose().translate(tree.x * width + tree.offsetX + drift(elapsed, 80, 64),
                    tree.y * 720 + tree.offsetY + drift(elapsed, 100, 32), 0);
            g.pose().scale(size, size, 1);
            g.blit(SdvItemGrabArt.CURSORS, 0, 0, 648, 895, 51, 101, 704, 2256);
            g.pose().popPose();
        }
        g.flush();
        RenderSystem.setShaderColor(1, 1, 1, 1);
        RenderSystem.disableBlend();
        g.pose().popPose();
        if (age > 530) {
            g.fill(0, 0, g.guiWidth(), g.guiHeight(), (int)(255 * Math.min(1, (age - 530) / 42)) << 24);
        }
    }

    private static float drift(float ticks, int period, int range) {
        return range * Mth.sin(ticks * Mth.TWO_PI / period);
    }
}
