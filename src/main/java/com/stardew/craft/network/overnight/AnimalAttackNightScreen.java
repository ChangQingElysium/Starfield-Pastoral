package com.stardew.craft.network.overnight;

import com.stardew.craft.sound.ModSounds;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;

/** SoundInTheNightEvent(2). The server has already settled the farm before any viewer arrives. */
final class AnimalAttackNightScreen extends Screen {
    private int elapsed;

    AnimalAttackNightScreen(String name) {
        super(Component.translatable("stardewcraft.animal.night_attack", name));
    }

    @Override public boolean isPauseScreen() { return false; }
    @Override public boolean shouldCloseOnEsc() { return false; }

    @Override public void tick() {
        elapsed++;
        if (elapsed == 31) {
            minecraft.getSoundManager().play(SimpleSoundInstance.forUI(ModSounds.DOG_BARK.get(), .85F, 1F));
        }
        if (elapsed == 141) {
            ClientOvernightHandler.openNextScreen("animal_attack");
        }
    }

    @Override public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        graphics.fill(0, 0, width, height, 0xff000000);
    }
}
