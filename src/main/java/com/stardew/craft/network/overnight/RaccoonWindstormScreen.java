package com.stardew.craft.network.overnight;

import com.stardew.craft.client.gui.common.StardewObjectDialogueScreen;
import com.stardew.craft.sound.ModSounds;
import java.util.List;
import net.minecraft.client.gui.GuiGraphics;
import com.stardew.craft.client.sound.StardewMusicManager;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

/** SoundInTheNightEvent(5), preceding the other menus in this player's saved settlement. */
final class RaccoonWindstormScreen extends StardewObjectDialogueScreen {
    private static final ResourceLocation CURSORS = ResourceLocation.parse("stardewcraft:textures/gui/cursors_1_6.png");
    private int elapsed;

    RaccoonWindstormScreen() {
        super(List.of(Component.translatable("stardewcraft.raccoon.windstorm")));
        withAfterClose(() -> ClientOvernightHandler.openNextScreen("raccoon_windstorm"));
    }

    @Override public void added() { StardewMusicManager.stopForCutsceneSilence(); }
    @Override public void removed() { StardewMusicManager.releaseCutsceneOverride(); }
    @Override public boolean shouldCloseOnEsc() { return false; }

    @Override public void tick() {
        elapsed++;
        if (elapsed == 31)
            minecraft.getSoundManager().play(SimpleSoundInstance.forUI(ModSounds.RACCOON_WINDSTORM.get(), 1F));
        if (elapsed == 281) super.init();
    }

    @Override public boolean mouseClicked(double x, double y, int button) {
        return elapsed <= 280 || super.mouseClicked(x, y, button);
    }

    @Override public boolean keyPressed(int key, int scanCode, int modifiers) {
        return elapsed <= 280 || super.keyPressed(key, scanCode, modifiers);
    }

    @Override public void render(GuiGraphics g, int x, int y, float partial) {
        g.fill(0, 0, width, height, 0xff000000);
        if (elapsed > 280) {
            super.render(g, x, y, partial);
            return;
        }
        g.blit(CURSORS, 3, height - 22, 256 + 19 * (elapsed / 2 % 6), 413, 19, 19, 512, 512);
    }
}
