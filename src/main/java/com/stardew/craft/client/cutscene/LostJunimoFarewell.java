package com.stardew.craft.client.cutscene;

import com.mojang.math.Axis;
import com.stardew.craft.communitycenter.AbandonedJojaMart;
import com.stardew.craft.cutscene.command.EventCommand;
import com.stardew.craft.cutscene.runtime.EventPlayer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.resources.ResourceLocation;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.Random;

/** Event 192393's screen-local pool of light and 48 stars, with the scene's actual Junimo. */
public final class LostJunimoFarewell implements EventCommand {
    private static final ResourceLocation ATLAS = new ResourceLocation("stardewcraft",
            "textures/gui/night_market/mermaid/temporary_sprites_1.png");
    private static final int[] RAINBOW = {0xf45555, 0xffa547, 0xffde55, 0x64eb88, 0x64bafa, 0xc893ff};
    private record Star(int x, int y, int size, int color, float vx, float vy, float spin) {}
    private static final Star[] stars = new Star[48];
    private static String stage = "room";
    private static int start;
    private final String next;

    public LostJunimoFarewell(String next) { this.next = next; }

    @Override public void start(EventPlayer player) {
        stage = next;
        start = player.presentationTick();
        if (!"stars".equals(stage)) return;
        Random random = new Random(192393);
        for (int i = 0; i < stars.length; i++)
            stars[i] = new Star(random.nextInt(-32,32), random.nextInt(-32,32), random.nextInt(1,5),
                    random.nextBoolean() ? 0xffffff : RAINBOW[random.nextInt(RAINBOW.length)],
                    random.nextInt(-30,40) / 10f, -random.nextInt(20,90) / 10f,
                    180f / random.nextInt(16,128));
    }
    @Override public void tick(EventPlayer player) {}
    @Override public boolean isComplete() { return true; }

    public static void render(GuiGraphics gui) {
        var scene = EventPlayer.get();
        if ("room".equals(stage) || scene.currentEvent() == null
                || !AbandonedJojaMart.FAREWELL.equals(scene.currentEvent().id())) return;
        int w = gui.guiWidth(), h = gui.guiHeight();
        float unit = Math.min(w / 1280f, h / 720f);
        gui.fill(0, 0, w, h, 0xff000000);
        var pose = gui.pose();
        pose.pushPose();
        pose.translate(w * .5f, h * .46f, 0);
        pose.scale(unit, unit, 1);
        if ("spotlight".equals(stage)) {
            gui.blit(ATLAS, -134, -86, 268, 172, 316, 123, 67, 43, 512, 640);
            var junimo = scene.getActor("lost_junimo");
            if (junimo != null) {
                com.stardew.craft.port.PortInventoryScreen.renderEntityInInventory(gui, 0, 22, 140, new Vector3f(),
                        new Quaternionf().rotationZ((float)Math.PI).rotateY((float)Math.toRadians(154)),
                        new Quaternionf(), junimo);
            }
        } else {
            float frames = (scene.presentationTick() - start
                    + com.stardew.craft.port.net.minecraft.client.DeltaTracker.client().getGameTimeDeltaPartialTick(false)) * 3;
            for (Star star : stars) {
                pose.pushPose();
                pose.translate(star.x + frames * star.vx, star.y + frames * star.vy + .025f * frames * frames, 0);
                pose.mulPose(Axis.ZP.rotationDegrees(frames * star.spin));
                int radius = 14 * star.size;
                gui.setColor((star.color >> 16) / 255f, (star.color >> 8 & 255) / 255f, (star.color & 255) / 255f, 1);
                gui.blit(ATLAS, -radius, -radius, 2 * radius, 2 * radius, 477,306,28,28,512,640);
                pose.popPose();
            }
            gui.setColor(1,1,1,1);
        }
        pose.popPose();
    }
}
