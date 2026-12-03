package com.stardew.craft.client.gui;

import com.stardew.craft.port.PortItemData;
import com.stardew.craft.StardewCraft;
import com.stardew.craft.client.ClientPlayerDataCache;
import com.stardew.craft.client.gui.common.StardewGuiContentSize;
import com.stardew.craft.client.gui.common.sdv.SdvUi;
import com.stardew.craft.menu.ClothingDyeMenu;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import com.stardew.craft.port.PortInventoryScreen;
import com.stardew.craft.port.net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import com.stardew.craft.port.net.minecraft.world.item.component.DyedItemColor;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.awt.Color;

/** CharacterCustomization's clothing-only page, in source sprite units. */
public final class ClothingDyeScreen extends AbstractContainerScreen<ClothingDyeMenu> implements com.stardew.craft.port.PortContainerScreen, StardewGuiContentSize {
    private static final ResourceLocation SKY = new ResourceLocation(StardewCraft.MODID, "textures/gui/daybg.png");
    private static final int BAR_X = 105, BAR_WIDTH = 54, ROW_HEIGHT = 7;
    private final int[][] values = new int[2][3];
    private final boolean[] initialized = new boolean[2], changed = new boolean[2];
    private int activePart = -1, activeChannel, facing;
    private int selectedPart = -1, selectedChannel;
    private net.minecraft.client.player.RemotePlayer portrait;

    public ClothingDyeScreen(ClothingDyeMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        imageWidth = 190;
        imageHeight = panelHeight();
    }

    private int panelHeight() {
        // CharacterCustomization adds 72 original screen pixels per additional garment.
        return !menu.garment(0).isEmpty() && !menu.garment(1).isEmpty() ? 161 : 143;
    }

    @Override public int minimumCanvasWidth() { return imageWidth + 8; }
    @Override public int minimumCanvasHeight() { return panelHeight() + 8; }

    private int rowsTop(int part) {
        return topPos + 84 + (part == 1 && !menu.garment(0).isEmpty() ? 25 : 0);
    }

    private void readInitialColors() {
        for (int part = 0; part < 2; part++) {
            var garment = menu.garment(part);
            if (initialized[part] || garment.isEmpty()) continue;
            int rgb = DyedItemColor.getOrDefault(garment, 0xFFFFFF);
            float[] hsv = Color.RGBtoHSB(rgb >> 16 & 255, rgb >> 8 & 255, rgb & 255, null);
            for (int i = 0; i < 3; i++) values[part][i] = (int)(100 * hsv[i]);
            initialized[part] = true;
        }
    }

    private int rgb(int part) {
        int[] hsv = values[part];
        return originalRgb(hsv[0] / 100.0, hsv[1] / 100.0, hsv[2] / 100.0);
    }

    // ColorPicker.HsvToRgb truncates each double channel to a byte.
    private static int originalRgb(double hue, double saturation, double value) {
        double sector = (hue * 360 % 360) / 60;
        int index = (int) sector;
        double fraction = sector - index;
        double p = value * (1 - saturation);
        double q = value * (1 - saturation * fraction);
        double t = value * (1 - saturation * (1 - fraction));
        double r = switch (index) { case 0, 5 -> value; case 1 -> q; case 4 -> t; default -> p; };
        double g = switch (index) { case 0 -> t; case 1, 2 -> value; case 3 -> q; default -> p; };
        double b = switch (index) { case 2 -> t; case 3, 4 -> value; case 5 -> q; default -> p; };
        return (int)(r * 255) << 16 | (int)(g * 255) << 8 | (int)(b * 255);
    }

    private ItemStack preview(int part) {
        var item = menu.garment(part).copy();
        if (changed[part] && !item.isEmpty()) PortItemData.set(item, DataComponents.DYED_COLOR, new DyedItemColor(rgb(part), true));
        return item;
    }

    @Override public void renderBackground(GuiGraphics g, int mx, int my, float partial) {
        SdvUi.fade(g, width, height, .6f);
        renderBg(g, partial, mx, my);
    }

    @Override protected void renderLabels(GuiGraphics g, int mx, int my) { }

    @Override protected void renderBg(GuiGraphics g, float partial, int mx, int my) {
        readInitialColors();
        if (imageHeight != panelHeight()) {
            imageHeight = panelHeight();
            topPos = (height - imageHeight) / 2;
        }
        SdvUi.dialogueBox(g, leftPos, topPos, imageWidth, imageHeight);
        int x = leftPos + (imageWidth - 32) / 2, y = topPos + 28;
        g.blit(SKY, x, y, 32, 48, 0, 0, 128, 192, 128, 192);
        if (minecraft != null && minecraft.player != null) {
            var player = minecraft.player;
            if (portrait == null) {
                portrait = new net.minecraft.client.player.RemotePlayer(minecraft.level, player.getGameProfile()) {
                    @Override public net.minecraft.resources.ResourceLocation getSkinTextureLocation() { return player.getSkinTextureLocation(); }
                    @Override public String getModelName() { return player.getModelName(); }
                    @Override public net.minecraft.resources.ResourceLocation getCloakTextureLocation() { return player.getCloakTextureLocation(); }
                    @Override public net.minecraft.resources.ResourceLocation getElytraTextureLocation() { return player.getElytraTextureLocation(); }
                    @Override public boolean isModelPartShown(net.minecraft.world.entity.player.PlayerModelPart part) {
                        return player.isModelPartShown(part);
                    }
                };
                portrait.yBodyRot = portrait.yBodyRotO = portrait.yHeadRot = portrait.yHeadRotO = 180;
            }
            g.enableScissor(x, y, x + 32, y + 48);
            try {
                ClientPlayerDataCache.renderDyePreview(player.getUUID(), preview(0), preview(1), () -> {
                    var rotation = new Quaternionf().rotationZ((float)Math.PI)
                            .rotateY((float)Math.toRadians(facing * 90));
                    PortInventoryScreen.renderEntityInInventory(g, x + 16f, y + 24f, 22,
                            new Vector3f(0, portrait.getBbHeight() / 2, 0), rotation, new Quaternionf(), portrait);
                });
            } finally {
                g.disableScissor();
            }
        }
        SdvUi.tile(g, x - 12, y + 34, 44, 1);
        SdvUi.tile(g, x + 28, y + 34, 33, 1);
        SdvUi.tile(g, leftPos + imageWidth - 28, topPos + imageHeight - 23, SdvUi.TILE_OK, 1);
        for (int part = 0; part < 2; part++) {
            if (!initialized[part]) continue;
            String key = !menu.dyeingWorn() ? "Character_DyeColor" : part == 0 ? "Character_ShirtColor" : "Character_PantsColor";
            int y0 = rowsTop(part), x0 = leftPos + BAR_X;
            var small = SdvUi.small();
            int labelY = y0 + ROW_HEIGHT;
            for (var line : small.split(Component.translatable("gui.stardewcraft.tailoring." + key), BAR_X - 19)) {
                g.drawString(small, line, leftPos + 13, labelY, SdvUi.TEXT, false);
                labelY += SdvUi.line(small);
            }
            int[] hsv = values[part];
            for (int row = 0; row < 3; row++) {
                int lineY = y0 + row * ROW_HEIGHT;
                for (int segment = 0; segment < 24; segment++) {
                    float t = segment / 24f;
                    int color = 0xFF000000 | originalRgb(row == 0 ? t : hsv[0] / 100f,
                            row == 0 ? .9f : row == 1 ? t : hsv[1] / 100f,
                            row == 0 ? .9f : row == 2 ? t : hsv[2] / 100f);
                    g.fill(x0 + segment * BAR_WIDTH / 24, lineY, x0 + (segment + 1) * BAR_WIDTH / 24, lineY + 2, color);
                }
                int knob = x0 + hsv[row] * BAR_WIDTH / 100;
                g.blit(SdvUi.CURSORS, knob - 4, lineY - 2, 8, 8, 64, 256, 32, 32, SdvUi.CURSORS_W, SdvUi.CURSORS_H);
                g.drawString(small, Integer.toString(hsv[row]), x0 + BAR_WIDTH + 6, lineY - 2, SdvUi.TEXT, false);
            }
        }
    }

    private void setChannel(int part, int channel, int value) {
        if (minecraft == null || minecraft.gameMode == null) return;
        values[part][channel] = com.stardew.craft.port.PortJava.clamp(value, 0, 100);
        changed[part] = true;
        minecraft.gameMode.handleInventoryButtonClick(menu.containerId, ClothingDyeMenu.colorButton(part, rgb(part)));
    }

    private void drag(double mouseX) {
        int value = com.stardew.craft.port.PortJava.clamp((int)((mouseX - leftPos - BAR_X) * 100 / BAR_WIDTH), 0, 100);
        if (value != values[activePart][activeChannel]) setChannel(activePart, activeChannel, value);
    }

    @Override public boolean mouseClicked(double mx, double my, int button) {
        if (button != 0) return false;
        int x = (int)Math.floor(mx - leftPos), y = (int)Math.floor(my - topPos);
        int portraitX = (imageWidth - 32) / 2;
        if (y >= 62 && y < 78) {
            if (x >= portraitX - 12 && x < portraitX + 4) { facing = (facing + 3) % 4; return true; }
            if (x >= portraitX + 28 && x < portraitX + 44) { facing = (facing + 1) % 4; return true; }
        }
        if (x >= imageWidth - 28 && x < imageWidth - 12 && y >= imageHeight - 23 && y < imageHeight - 7) {
            onClose();
            return true;
        }
        for (int part = 0; part < 2; part++) {
            int offset = (int)Math.floor(my - rowsTop(part) + 2);
            if (!initialized[part] || x < BAR_X - 3 || x > BAR_X + BAR_WIDTH + 3 || offset < 0 || offset >= 3 * ROW_HEIGHT) continue;
            activePart = selectedPart = part;
            activeChannel = selectedChannel = offset / ROW_HEIGHT;
            drag(mx);
            return true;
        }
        return false;
    }

    @Override public boolean mouseDragged(double mx, double my, int button, double dx, double dy) {
        if (activePart < 0 || button != 0) return false;
        drag(mx);
        return true;
    }

    @Override public boolean mouseReleased(double mx, double my, int button) {
        if (activePart < 0) return false;
        activePart = -1;
        return true;
    }

    @Override public boolean keyPressed(int key, int scan, int mods) {
        if (selectedPart >= 0 && (key == org.lwjgl.glfw.GLFW.GLFW_KEY_LEFT || key == org.lwjgl.glfw.GLFW.GLFW_KEY_RIGHT)) {
            setChannel(selectedPart, selectedChannel, values[selectedPart][selectedChannel] + (key == org.lwjgl.glfw.GLFW.GLFW_KEY_RIGHT ? 1 : -1));
            return true;
        }
        return super.keyPressed(key, scan, mods);
    }
}
