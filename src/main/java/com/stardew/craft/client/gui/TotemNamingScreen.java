package com.stardew.craft.client.gui;

import com.stardew.craft.client.gui.common.sdv.SdvNamingScreen;
import com.stardew.craft.client.gui.common.sdv.SdvUi;
import com.stardew.craft.network.payload.OpenTotemNamingScreenPayload;
import com.stardew.craft.network.payload.TotemNamingSubmitPayload;
import com.stardew.craft.sound.ModSounds;
import net.minecraft.network.chat.Component;

import java.util.Random;

/** Totem pole naming: NamingMenu with our localized totem name pool behind the dice. */
public class TotemNamingScreen extends SdvNamingScreen {
    private static final int RANDOM_NAMES = 24;
    private static final Random RANDOM = new Random();
    private final long blockPos;

    public TotemNamingScreen(OpenTotemNamingScreenPayload payload) {
        super(null, Component.translatable("gui.stardewcraft.totem_naming.title"),
                payload.currentName().isEmpty() ? null : payload.currentName(), TotemNamingScreen::randomName,
                false, 48, null);
        this.blockPos = payload.blockPos();
    }

    private static String randomName() {
        return Component.translatable("stardewcraft.totem.random_name." + RANDOM.nextInt(RANDOM_NAMES)).getString();
    }

    @Override
    protected boolean accepts(String text) {
        return !text.isBlank() && text.codePoints().noneMatch(c -> Character.isISOControl(c) || c == 0xA7);
    }

    @Override
    protected void done(String name) {
        com.stardew.craft.port.net.neoforged.neoforge.network.PacketDistributor.sendToServer(new TotemNamingSubmitPayload(blockPos, name));
        SdvUi.play(ModSounds.NEW_RECIPE.get());
        onClose();
    }
}
