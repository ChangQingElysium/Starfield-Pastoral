package com.stardew.craft.client.animal;

import com.stardew.craft.animal.runtime.LivestockPurchasePayload;
import com.stardew.craft.client.gui.*;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import com.stardew.craft.port.net.neoforged.neoforge.network.PacketDistributor;

/** The server selects the animal before housing. The catalog entry still determines the price. */
public final class LivestockPurchaseScreen extends SdvAnimalNamingScreen {
    private final CompoundTag offer, type;
    private CompoundTag home;
    private java.util.UUID submittedNonce;
    private boolean pending;

    public LivestockPurchaseScreen(LivestockShopScreen parent, CompoundTag offer, CompoundTag type, CompoundTag home) {
        super(ui("purchase_name"), parent);
        this.offer = offer;
        this.type = type;
        this.home = home;
    }

    @Override
    protected CompoundTag animalRow() {
        return type;
    }

    @Override
    protected Component animalName() {
        return LivestockPortrait.name(type);
    }

    @Override
    protected int price() {
        return type.getInt("Price");
    }

    @Override
    protected int money() {
        return offer.getInt("Money");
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
    protected void chooseHome() {
        minecraft.setScreen(BuildingChoiceScreen.purchase(this, ((LivestockShopScreen) parent).homes(type), animalName(), null, r -> {
            home = r;
            if (!nameFailure()) failure = "";
            relayout();
        }).withSelection(home.getUUID("Id").toString()));
    }

    @Override
    public void onClose() {
        if (pending) return;
        ((LivestockShopScreen) parent).cancelSelection();
        super.onClose();
    }

    @Override
    protected boolean ready() {
        return FarmRenameScreen.valid(name) && BuildingChoiceScreen.selectable(home)
                && offer.getInt("Money") >= type.getInt("Price");
    }

    @Override
    protected void submit() {
        if (pending) return;
        pending = true;
        submittedNonce = offer.getUUID("Nonce");
        offer.putBoolean("ClientPending", true);
        update();
        PacketDistributor.sendToServer(new LivestockPurchasePayload(offer.getUUID("Nonce"), home.getUUID("Id"),
                home.getLong("Revision"), name, type.getString("Entry")));
    }

    public void result(CompoundTag snapshot) {
        if (!pending || !snapshot.hasUUID("RequestNonce") || !snapshot.getUUID("RequestNonce").equals(submittedNonce))
            return;
        offer.putBoolean("ClientPending", false);
        String code = snapshot.getString("Result");
        if (snapshot.contains("Homes")) {
            ((LivestockShopScreen) parent).refresh(snapshot);
            var previous = home;
            home = offer.getList("Homes", 10).stream().map(t -> (CompoundTag) t)
                    .filter(r -> r.getUUID("Id").equals(previous.getUUID("Id"))).findFirst()
                    .orElseGet(() -> {
                        var unavailable = previous.copy();
                        unavailable.putInt("Capacity", 0);
                        return unavailable;
                    });
        }
        pending = false;
        if (code.isEmpty()) {
            minecraft.setScreen(new com.stardew.craft.client.gui.common.StardewNpcDialogueScreen("marnie",
                    Component.translatable("stardewcraft.animal.purchase.marnie_success",
                            snapshot.getString("PurchasedName")).getString(), 0));
            return;
        }
        failure = "livestock.stardewcraft." + code;
        if (!snapshot.hasUUID("Nonce")) {
            if (minecraft.player != null) minecraft.player.displayClientMessage(Component.translatable(failure), false);
            minecraft.setScreen(null);
            return;
        }
        relayout();
    }
}
