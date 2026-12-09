package com.stardew.craft.client.weapon;

import com.stardew.craft.Config;
import com.stardew.craft.client.weapon.glow.YetiMarkBoard;
import net.minecraft.client.Minecraft;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;

/** The yeti tooth's frost mark on its target, drawn by {@link YetiMarkBoard}. */
public final class YetiMarkRenderer {
    private YetiMarkRenderer() {}

    public static void onRenderLevel(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_PARTICLES) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) {
            YetiMarkBoard.clear();
            return;
        }
        if (!Config.ENABLE_WEAPON_SPECIAL_EFFECTS.getAsBoolean()) return;
        float partial = event.getPartialTick().getGameTimeDeltaPartialTick(false);
        double now = (mc.level.getGameTime() + partial) * 50.0;
        YetiMarkBoard.renderWorld(event.getPoseStack(), mc.renderBuffers().bufferSource(), event.getCamera(),
                mc.level, now, partial);
    }
}
