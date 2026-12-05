package com.stardew.craft.client.gui;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;

/**
 * PurchaseAnimalsMenu naming state (NamingMenu look): dialogue box with the prompt, text box,
 * OK (tile 46) and the dice (381,361,10,10). Our additions stay inside the same box: portrait,
 * price, the chosen home (opens the home picker) and the server's failure message.
 */
public abstract class SdvAnimalNamingScreen extends SdvFarmMenuScreen {
    private static final int WIDTH = 212;
    protected String name = "", failure = "";
    protected EditBox input;
    protected Button confirm, homeButton, randomButton;

    protected SdvAnimalNamingScreen(Component title, Screen parent) {
        super(title, parent);
    }

    protected abstract CompoundTag animalRow();

    protected abstract Component animalName();

    /** Price shown under the text box; negative hides it (incubator). */
    protected abstract int price();

    protected abstract int money();

    protected abstract CompoundTag home();

    protected abstract void chooseHome();

    protected abstract void submit();

    protected abstract boolean ready();

    protected Component confirmLabel() {
        return ui("purchase");
    }

    protected boolean pending() {
        return false;
    }

    protected final boolean nameFailure() {
        return "livestock.stardewcraft.name_taken".equals(failure)
                || "livestock.stardewcraft.name_required".equals(failure);
    }

    private int failureHeight() {
        return failure.isEmpty() ? 0 : wrappedHeight(Component.translatable(failure), WIDTH - 24) + 4;
    }

    @Override
    protected int preferredWidth() {
        return WIDTH;
    }

    @Override
    protected int preferredHeight() {
        return 112 + failureHeight();
    }

    @Override
    protected int marginX() {
        return 40;
    }

    @Override
    protected void layout() {
        input = field(Component.translatable("livestock.stardewcraft.name_required"), name, x + 56, y + 44, 112, 32);
        input.setResponder(s -> {
            // Keep the active field and its caret in place while the player edits.
            if (nameFailure() && !name.strip().equals(s.strip())) failure = "";
            name = s;
            update();
        });
        confirm = iconButton(confirmLabel(), x + 172, y + 42, SdvFarmArt.OK, () -> {
            if (ready() && !pending()) submit();
        });
        randomButton = iconButton(ui("random_name"), x + 192, y + 45, SdvFarmArt.RANDOM,
                () -> input.setValue(FarmAnimalNames.next()));
        homeButton = textButton(homeLabel(), x + 12, y + 84, w - 24, 16, this::chooseHome);
        iconButton(Component.translatable("gui.back"), x + w + 1, y + h - 26, SdvFarmArt.CANCEL, this::onClose);
        update();
        setInitialFocus(input);
    }

    private Component homeLabel() {
        var home = home();
        if (home.contains("X")) return BuildingChoiceScreen.homeTitle(home)
                .append(" · " + BuildingChoiceScreen.position(home))
                .append("  " + home.getInt("Used") + "/" + home.getInt("Capacity"));
        return BuildingChoiceScreen.homeName(home).append(" (")
                .append(Component.translatable("livestock.stardewcraft.occupancy", home.getInt("Used"), home.getInt("Capacity")))
                .append(")");
    }

    protected void update() {
        boolean busy = pending();
        if (input != null) {
            input.setEditable(!busy);
            input.active = !busy;
        }
        if (homeButton != null) homeButton.active = !busy;
        if (randomButton != null) randomButton.active = !busy;
        if (confirm != null) confirm.active = !busy && ready();
    }

    @Override
    public boolean keyPressed(int key, int scan, int modifiers) {
        if ((key == 257 || key == 335) && confirm != null && confirm.active) {
            confirm.onPress();
            return true;
        }
        return super.keyPressed(key, scan, modifiers);
    }

    @Override
    protected void paint(GuiGraphics g) {
        SdvFarmArt.dialogueBox(g, x, y + 16, w, h - 16);
        SdvFarmArt.scrollTitle(g, animalName(), x + 16, y, w);
        if (money() >= 0) SdvFarmArt.moneyBox(g, width - 73, 8, money());
        SdvFarmArt.itemBox(g, x + 12, y + 30, 38, 36, false);
        SdvFarmArt.portrait(g, animalRow(), x + 15, y + 34, 32, 28, 1);
        label(g, title, x + 56, y + 31, w - 68, TEXT);
        if (price() >= 0) SdvFarmArt.money(g, price(), x + 56, y + 62, money() >= price() ? TEXT : RED);
        if (!failure.isEmpty()) paragraph(g, Component.translatable(failure), x + 12, y + 106, w - 24, y + h, RED);
    }
}
