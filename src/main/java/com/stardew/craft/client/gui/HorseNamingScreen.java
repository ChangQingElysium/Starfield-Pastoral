package com.stardew.craft.client.gui;

import com.stardew.craft.animal.model.AnimalNameRules;
import com.stardew.craft.client.gui.common.sdv.SdvNamingScreen;
import com.stardew.craft.horse.HorseNaming;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import com.stardew.craft.port.net.neoforged.neoforge.network.PacketDistributor;

public final class HorseNamingScreen extends SdvNamingScreen {
    private final int horse;

    public static void open(int horse) {
        Minecraft.getInstance().setScreen(new HorseNamingScreen(horse));
    }

    private static String initialName(int horse) {
        var level = Minecraft.getInstance().level;
        var mount = level == null ? null : level.getEntity(horse);
        return mount != null && mount.hasCustomName() ? mount.getName().getString()
                : Component.translatable("stardewcraft.horse.default_name").getString();
    }

    private HorseNamingScreen(int horse) {
        super(null, Component.translatable("stardewcraft.horse.name_prompt"),
                initialName(horse), FarmAnimalNames::next,
                false, AnimalNameRules.MAX_LENGTH, null);
        this.horse = horse;
    }

    @Override protected boolean accepts(String name) { return AnimalNameRules.isValidExplicitName(name); }
    @Override protected void done(String name) {
        PacketDistributor.sendToServer(new HorseNaming.Submit(horse, name));
        onClose();
    }
}
