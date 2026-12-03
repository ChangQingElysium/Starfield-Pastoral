package com.stardew.craft.cutscene.command;

import com.mojang.blaze3d.systems.RenderSystem;
import com.stardew.craft.cutscene.runtime.EventPlayer;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;

/** Screen-local close-up from Forest event 3910979, using the original two-frame sprite rows. */
public record SpringOnionDemoCommand(Stage stage) implements EventCommand {
    public enum Stage { WHOLE, PEELED, HIDDEN }

    private static final ResourceLocation SHEET = ResourceLocation.fromNamespaceAndPath(
            "stardewcraft", "textures/gui/night_market/mermaid/temporary_sprites_1.png");
    private static Stage visible = Stage.HIDDEN;
    private static int started;

    @Override public void start(EventPlayer player) {
        if (stage == Stage.WHOLE) started = player.presentationTick();
        visible = stage;
    }

    @Override public void tick(EventPlayer player) {}
    @Override public boolean isComplete() { return true; }

    public static void clear() {
        visible = Stage.HIDDEN;
    }

    public static void render(GuiGraphics graphics) {
        if (visible == Stage.HIDDEN) return;
        int frame = (EventPlayer.get().presentationTick() - started) / 4 % 2;
        int width = graphics.guiWidth();
        int height = graphics.guiHeight();
        float scale = Math.min(width / 480f, height / 270f);
        graphics.fill(0, 0, width, height, 0xFF000000);
        graphics.flush();
        graphics.pose().pushPose();
        graphics.pose().translate(width * .5f - 66 * scale, height / 3f - 66 * scale, 100);
        graphics.pose().scale(scale, scale, 1);
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        graphics.blit(SHEET, 0, 0, 144 + 112 * frame, visible == Stage.WHOLE ? 215 : 327,
                112, 112, 512, 640);
        RenderSystem.disableBlend();
        graphics.pose().popPose();
    }
}
