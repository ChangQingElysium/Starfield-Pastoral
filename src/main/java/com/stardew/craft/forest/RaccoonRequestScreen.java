package com.stardew.craft.forest;

import com.stardew.craft.client.gui.common.BackpackSlotArt;
import com.stardew.craft.client.gui.common.StardewGuiContentSize;
import com.stardew.craft.sound.ModSounds;
import net.minecraft.Util;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;

public final class RaccoonRequestScreen extends AbstractContainerScreen<RaccoonMenu> implements StardewGuiContentSize {
    private static final ResourceLocation WOOD = ResourceLocation.parse("stardewcraft:textures/gui/raccoon_bundle.png");
    private static final ResourceLocation BUNDLES = ResourceLocation.parse("stardewcraft:textures/gui/bundle_sprites.png");
    private static final ResourceLocation CURSORS = ResourceLocation.parse("stardewcraft:textures/gui/cursors_1_6.png");
    private long swipeStart = -1;
    private boolean swipeExpanded;
    private boolean swipeLeaving;

    public RaccoonRequestScreen(RaccoonMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        imageWidth = 320;
        imageHeight = 180;
    }

    @Override public int minimumCanvasWidth() { return imageWidth + 16; }
    @Override public int minimumCanvasHeight() { return imageHeight + 16; }
    @Override protected void renderLabels(GuiGraphics g, int x, int y) {}

    private int slotX(int i) { return leftPos + 211 + i * 26; }

    @Override protected void renderBg(GuiGraphics g, float partial, int mx, int my) {
        g.blit(WOOD, leftPos, topPos, 320, 0, 320, 180, 640, 308);
        int icon = 14 + menu.kind;
        g.blit(BUNDLES, leftPos + 218, topPos + 22, (icon % 8) * 32, (icon / 8) * 32, 32, 32, 256, 128);
        for (var slot : menu.slots)
            BackpackSlotArt.draw(g, slot.getContainerSlot(), leftPos + slot.x, topPos + slot.y, 16);
        for (int i = 0; i < 2; i++) {
            int x = slotX(i);
            var item = menu.icons[i];
            g.renderItem(item, x + 1, topPos + 81);
            g.renderItemDecorations(font, item, x + 1, topPos + 81);
            g.blit(WOOD, x, topPos + 126, 512, 244, 18, 18, 640, 308);
            if ((menu.mask() & (1 << i)) != 0) g.renderItem(item, x + 1, topPos + 127);
        }
    }

    private int target(double x, double y) {
        if (!(y >= topPos + 80 && y < topPos + 98 || y >= topPos + 126 && y < topPos + 144)) return -1;
        for (int i = 0; i < 2; i++) if (x >= slotX(i) && x < slotX(i) + 18) return i;
        return -1;
    }

    @Override public void render(GuiGraphics g, int x, int y, float partial) {
        super.render(g, x, y, partial);
        if (menu.mask() == 3) {
            drawSwipe(g);
        } else {
            int i = target(x, y);
            if (i >= 0) g.renderTooltip(font, (i == 0 ? menu.request.first() : menu.request.second()).label(), x, y);
            else renderTooltip(g, x, y);
        }
    }

    public boolean showsInventory() { return menu.mask() != 3; }

    private void drawSwipe(GuiGraphics g) {
        long now = Util.getMillis();
        if (swipeStart < 0) {
            swipeStart = now;
            minecraft.getSoundManager().play(SimpleSoundInstance.forUI(ModSounds.THROW_DOWN_ITEM.get(), 1));
        }
        long elapsed = now - swipeStart;
        int expand = (int) Math.ceil(width / 1.25);
        int left = (int) Math.max(0, (elapsed - expand - 2700) * 1.25);
        int right = Math.min(width, 1 + (int) (elapsed * 1.25));
        if (left >= width) { onClose(); return; }
        if (right == width && !swipeExpanded) {
            swipeExpanded = true;
            minecraft.getSoundManager().play(SimpleSoundInstance.forUI(ModSounds.REWARD.get(), 1));
        }
        if (left > 0 && !swipeLeaving) {
            swipeLeaving = true;
            minecraft.getSoundManager().play(SimpleSoundInstance.forUI(ModSounds.TINY_WHIP.get(), 1));
        }
        int top = (height - 71) / 2;
        g.flush();
        g.pose().pushPose();
        g.pose().translate(0, 0, 400);
        g.enableScissor(left, top, right, top + 71);
        g.blit(CURSORS, left, top, width, 71, 0, 361, 1, 71, 512, 512);
        g.blit(CURSORS, Math.max(left, (width - 159) / 2), top, 1, 361, 159, 71, 512, 512);
        g.blit(CURSORS, Math.max(left, width / 2 + 48), top + 43 - (int)(elapsed / 134), 161, 412, 17, 16, 512, 512);
        g.disableScissor();
        g.pose().popPose();
    }

    @Override public boolean mouseClicked(double x, double y, int button) {
        if (menu.mask() == 3) {
            if (swipeExpanded && !swipeLeaving) swipeStart = Math.min(swipeStart, Util.getMillis() - (long)Math.ceil(width / 1.25) - 2700);
            return true;
        }
        int index = target(x, y);
        if (button == 0 && index >= 0 && minecraft.gameMode != null) {
            minecraft.gameMode.handleInventoryButtonClick(menu.containerId, index);
            return true;
        }
        return super.mouseClicked(x, y, button);
    }
}
