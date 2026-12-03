package com.stardew.craft.client.gui;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import java.util.List;

/**
 * ConfirmationDialog: dialogue box with the wrapped message and OK (tile 46) / cancel
 * (tile 47) at its lower right. A blocked confirmation keeps OK greyed with the reason as
 * hover text; an optional text button offers the way out (for example managing residents).
 */
public final class SdvConfirmScreen extends SdvFarmMenuScreen {
    private static final int WIDTH = 224;
    private final List<Component> lines;
    private final Component warning;
    private final Runnable confirm;
    private final boolean allowed;
    private Component extraLabel;
    private Runnable extraAction;
    private String artId;

    public SdvConfirmScreen(Screen parent, Component title, List<Component> lines, Component warning,
                            boolean allowed, Runnable confirm) {
        super(title, parent);
        this.lines = List.copyOf(lines);
        this.warning = warning;
        this.allowed = allowed;
        this.confirm = confirm;
    }

    public SdvConfirmScreen withExtra(Component label, Runnable action) {
        extraLabel = label;
        extraAction = action;
        return this;
    }

    /** Building art shown left of the message (Carpenter demolish confirmation). */
    public SdvConfirmScreen withBuilding(String artId) {
        this.artId = artId;
        return this;
    }

    private int textX() {
        return x + (artId == null ? 14 : 70);
    }

    private int textWidth() {
        return WIDTH - (artId == null ? 28 : 84);
    }

    private int bodyHeight() {
        int body = lineHeight() + 6;
        for (var line : lines) body += wrappedHeight(line, textWidth()) + 4;
        if (warning != null) body += wrappedHeight(warning, textWidth()) + 4;
        return Math.max(artId == null ? 0 : 64, body);
    }

    @Override
    protected int preferredWidth() {
        return WIDTH;
    }

    @Override
    protected int preferredHeight() {
        return 12 + bodyHeight() + 8 + (extraLabel == null ? 0 : 20) + 16 + 12;
    }

    @Override
    protected void layout() {
        int by = y + h - 28;
        var ok = iconButton(title, x + w - 50, by, SdvFarmArt.OK, () -> {
            minecraft.setScreen(parent);
            confirm.run();
        });
        ok.active = allowed;
        if (!allowed && warning != null) disabledReason(ok, warning);
        setInitialFocus(iconButton(Component.translatable("gui.cancel"), x + w - 30, by, SdvFarmArt.CANCEL, this::onClose));
        if (extraLabel != null)
            textButton(extraLabel, x + 14, by - 20, w - 28, 16, () -> {
                minecraft.setScreen(parent);
                extraAction.run();
            });
    }

    @Override
    protected void paint(GuiGraphics g) {
        SdvFarmArt.dialogueBox(g, x, y, w, h);
        if (artId != null) {
            SdvFarmArt.itemBox(g, x + 12, y + 12, 52, 64, false);
            SdvFarmArt.building(g, artId, x + 14, y + 14, 48, 60);
        }
        int ty = y + 12;
        label(g, title, textX(), ty, textWidth(), TEXT);
        ty += lineHeight() + 6;
        for (var line : lines) ty = paragraph(g, line, textX(), ty, textWidth(), y + h, TEXT) + 4;
        if (warning != null) paragraph(g, warning, textX(), ty, textWidth(), y + h, RED);
    }
}
