package com.stardew.craft.client.gui;

import com.stardew.craft.client.gui.common.sdv.SdvNamingScreen;
import com.stardew.craft.network.payload.AnimalBirthNamingSubmitPayload;
import com.stardew.craft.network.payload.OpenAnimalBirthNamingPayload;
import net.minecraft.network.chat.Component;
import com.stardew.craft.port.net.neoforged.neoforge.network.PacketDistributor;

/** QuestionEvent's barn birth: NamingMenu with a random default name. ESC still means "name later". */
public final class AnimalBirthNamingScreen extends SdvNamingScreen {
    private final OpenAnimalBirthNamingPayload source;

    public AnimalBirthNamingScreen(OpenAnimalBirthNamingPayload source) {
        super(null, Component.translatable("livestock.stardewcraft.name_required"), null, FarmAnimalNames::next,
                false, 32, null);
        this.source = source;
    }

    @Override
    protected boolean accepts(String text) { return FarmRenameScreen.valid(text); }

    @Override
    protected void done(String name) {
        PacketDistributor.sendToServer(new AnimalBirthNamingSubmitPayload(source.eventId(), name));
        onClose();
    }
}
