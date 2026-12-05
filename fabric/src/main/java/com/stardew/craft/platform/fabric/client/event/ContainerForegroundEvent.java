package com.stardew.craft.platform.fabric.client.event;

import com.stardew.craft.platform.fabric.event.Event;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;

@Environment(EnvType.CLIENT)
public final class ContainerForegroundEvent extends Event {
    private final AbstractContainerScreen<?> screen;
    private final GuiGraphics graphics;

    public ContainerForegroundEvent(AbstractContainerScreen<?> screen, GuiGraphics graphics) {
        this.screen = screen;
        this.graphics = graphics;
    }

    public AbstractContainerScreen<?> getContainerScreen() { return screen; }
    public GuiGraphics getGuiGraphics() { return graphics; }
}
