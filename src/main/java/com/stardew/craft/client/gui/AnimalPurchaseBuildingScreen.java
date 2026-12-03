package com.stardew.craft.client.gui;

import com.stardew.craft.network.payload.*;

import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import com.stardew.craft.port.net.neoforged.neoforge.network.PacketDistributor;

/** Public-API purchase / incubator naming step on the PurchaseAnimalsMenu naming dialog. */
public final class AnimalPurchaseBuildingScreen extends SdvAnimalNamingScreen {
    private final OpenAnimalPurchaseScreenPayload source;
    private final OpenAnimalPurchaseScreenPayload.AnimalOption animal;
    private CompoundTag home;
    private boolean pending;

    public AnimalPurchaseBuildingScreen(OpenAnimalPurchaseScreenPayload source,
                                        OpenAnimalPurchaseScreenPayload.AnimalOption animal) {
        this(null, source, animal, AnimalPurchaseScreen.homes(source, animal).stream().findFirst().orElse(new CompoundTag()));
    }

    public AnimalPurchaseBuildingScreen(Screen parent, OpenAnimalPurchaseScreenPayload source,
                                        OpenAnimalPurchaseScreenPayload.AnimalOption animal, CompoundTag home) {
        super(ui(source.incubatorMode() ? "newborn" : "purchase_name"), parent);
        this.source = source;
        this.animal = animal;
        this.home = home;
    }

    @Override
    protected CompoundTag animalRow() {
        return AnimalPurchaseScreen.describe(animal);
    }

    @Override
    protected Component animalName() {
        return Component.literal(animal.displayName());
    }

    @Override
    protected int price() {
        return source.incubatorMode() ? -1 : animal.price();
    }

    @Override
    protected int money() {
        return source.incubatorMode() ? -1 : source.playerMoney();
    }

    @Override
    protected CompoundTag home() {
        return home;
    }

    @Override
    protected boolean pending() {
        return pending;
    }

    @Override
    protected Component confirmLabel() {
        return source.incubatorMode() ? Component.translatable("gui.done") : ui("purchase");
    }

    @Override
    protected void chooseHome() {
        minecraft.setScreen(new BuildingChoiceScreen(this, AnimalPurchaseScreen.homes(source, animal),
                AnimalPurchaseScreen.describe(animal), r -> {
                    home = r;
                    relayout();
                }));
    }

    @Override
    protected boolean ready() {
        return FarmRenameScreen.valid(name) && home.getInt("Used") < home.getInt("Capacity");
    }

    @Override
    protected void submit() {
        pending = true;
        update();
        if (source.incubatorMode()) {
            PacketDistributor.sendToServer(new IncubatorClaimSubmitPayload(BlockPos.of(source.contextBlockPos()), name));
            onClose();
        } else
            PacketDistributor.sendToServer(new AnimalPurchaseSubmitPayload(animal.animalTypeId(), home.getString("StableId"), name));
    }

    public void handlePurchaseFailure(String key) {
        pending = false;
        failure = key;
        relayout();
    }

    public void handlePurchaseSuccess(String name) {
        minecraft.setScreen(new com.stardew.craft.client.gui.common.StardewNpcDialogueScreen("marnie",
                Component.translatable("stardewcraft.animal.purchase.marnie_success", name).getString(), 0));
    }
}
