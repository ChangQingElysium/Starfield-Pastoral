package com.stardew.craft.client.gui;

import com.stardew.craft.menu.AnimalQueryMenu;
import com.stardew.craft.network.payload.*;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.inventory.MenuAccess;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import com.stardew.craft.port.net.neoforged.neoforge.network.PacketDistributor;

/**
 * AnimalQueryMenu: editable name box, age, hearts, mood, and the move-home / sell /
 * reproduction / OK column. The addon menu protocol and rename payload are unchanged.
 */
public final class AnimalQueryScreen extends SdvFarmMenuScreen implements MenuAccess<AnimalQueryMenu> {
    private final AnimalQueryMenu menu;
    private String name, savedName;
    private CompoundTag portrait = new CompoundTag();
    private boolean confirmingSell, reproduction;

    public AnimalQueryScreen(AnimalQueryMenu menu, Inventory inventory, Component title) {
        super(title, null);
        this.menu = menu;
        name = savedName = title.getString();
    }

    @Override
    public AnimalQueryMenu getMenu() {
        return menu;
    }

    public void metadata(CompoundTag data) {
        portrait = data.copy();
    }

    private SdvAnimalQueryPanel.Content content() {
        var row = portrait.copy();
        if (!row.contains("Baby")) row.putBoolean("Baby", menu.isBaby());
        Component status = ui(menu.wasFedToday() ? "fed" : "hungry").copy().append(" · ")
                .append(ui(menu.wasPetToday() ? "petted" : "unpetted"));
        return new SdvAnimalQueryPanel.Content(row, menu.getFriendship(),
                Component.translatable("stardewcraft.animal.query.age", menu.getAgeDays()), status,
                Component.translatable(menu.getMoodTranslationKey(), savedName));
    }

    @Override
    protected int preferredWidth() {
        return SdvAnimalQueryPanel.WIDTH;
    }

    @Override
    protected int preferredHeight() {
        return SdvAnimalQueryPanel.height(content());
    }

    @Override
    protected int marginX() {
        return 40;
    }

    @Override
    protected void layout() {
        reproduction = menu.canToggleReproduction();
        if (confirmingSell) {
            int ch = SdvAnimalQueryPanel.confirmHeight(ui("sell_warning"));
            int top = (height - ch) / 2, by = SdvAnimalQueryPanel.confirmButtonsY(top, ch);
            setInitialFocus(iconButton(Component.translatable("stardewcraft.animal.query.hover.sell",
                    menu.getEstimatedSellPrice()), width / 2 - 17, by, SdvFarmArt.OK, () -> {
                        confirmingSell = false;
                        PacketDistributor.sendToServer(new AnimalQueryActionPayload(AnimalQueryActionPayload.Action.SELL, false));
                        relayout();
                    }));
            iconButton(ui("keep"), width / 2 + 1, by, SdvFarmArt.CANCEL, () -> {
                confirmingSell = false;
                relayout();
            });
            return;
        }
        EditBox input = field(Component.translatable("stardewcraft.animal.query.rename_hint"), name,
                SdvAnimalQueryPanel.nameFieldX(x), SdvAnimalQueryPanel.nameFieldY(y), 80, 32);
        input.setResponder(value -> name = value);
        int column = SdvAnimalQueryPanel.columnX(x), bottom = y + h;
        iconButton(Component.translatable("stardewcraft.animal.query.hover.move"), column,
                SdvAnimalQueryPanel.moveY(bottom), SdvFarmArt.MOVE_HOME,
                () -> PacketDistributor.sendToServer(new AnimalQueryActionPayload(AnimalQueryActionPayload.Action.MOVE_HOME, false)));
        iconButton(Component.translatable("stardewcraft.animal.query.hover.sell", menu.getEstimatedSellPrice()), column,
                SdvAnimalQueryPanel.sellY(bottom), SdvFarmArt.SELL, () -> {
                    confirmingSell = true;
                    relayout();
                });
        if (reproduction)
            iconButton(Component.translatable("stardewcraft.animal.query.hover.repro")
                            .append(": ").append(Component.translatable(menu.allowReproduction() ? "options.on" : "options.off")),
                    column + 3, SdvAnimalQueryPanel.reproY(bottom),
                    menu.allowReproduction() ? SdvFarmArt.REPRO_ON : SdvFarmArt.REPRO_OFF, () -> {
                        boolean allow = !menu.allowReproduction();
                        PacketDistributor.sendToServer(new AnimalQueryActionPayload(AnimalQueryActionPayload.Action.TOGGLE_REPRODUCTION, allow));
                        menu.setAllowReproductionValue(allow);
                        relayout();
                    });
        iconButton(Component.translatable("gui.done"), column, SdvAnimalQueryPanel.okY(bottom), SdvFarmArt.OK, this::onClose);
    }

    @Override
    public void tick() {
        if (reproduction != menu.canToggleReproduction()) relayout();
    }

    @Override
    protected void paint(GuiGraphics g) {
        SdvAnimalQueryPanel.paint(g, content(), x, y, h);
        if (confirmingSell) {
            int column = SdvAnimalQueryPanel.columnX(x), bottom = y + h;
            SdvFarmArt.MOVE_HOME.draw(g, column, SdvAnimalQueryPanel.moveY(bottom));
            SdvFarmArt.SELL.draw(g, column, SdvAnimalQueryPanel.sellY(bottom));
            SdvFarmArt.OK.draw(g, column, SdvAnimalQueryPanel.okY(bottom));
            SdvFarmArt.textBox(g, SdvAnimalQueryPanel.nameFieldX(x), SdvAnimalQueryPanel.nameFieldY(y), 80);
            int ch = SdvAnimalQueryPanel.confirmHeight(ui("sell_warning"));
            SdvAnimalQueryPanel.paintConfirm(g, Component.translatable("stardewcraft.animal.query.confirm_sell"),
                    ui("sell_warning"), menu.getEstimatedSellPrice(), width / 2, (height - ch) / 2, ch, width, height);
        }
    }

    /** AnimalQueryMenu applies a changed name when the menu closes. */
    private void commitName() {
        String value = name.strip();
        if (!value.equals(savedName) && FarmRenameScreen.valid(value)) {
            savedName = value;
            PacketDistributor.sendToServer(new AnimalRenamePayload(menu.getAnimalId(), value));
        }
    }

    @Override
    public boolean keyPressed(int key, int scan, int modifiers) {
        if (confirmingSell && key == 256) {
            confirmingSell = false;
            relayout();
            return true;
        }
        if ((key == 257 || key == 335) && getFocused() instanceof EditBox) {
            commitName();
            setFocused(null);
            return true;
        }
        return super.keyPressed(key, scan, modifiers);
    }

    @Override
    public void onClose() {
        commitName();
        PacketDistributor.sendToServer(new AnimalQueryActionPayload(AnimalQueryActionPayload.Action.CLOSE, false));
        minecraft.setScreen(null);
    }
}
