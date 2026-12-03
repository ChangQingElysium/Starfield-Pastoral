package com.stardew.craft.client.gui;

import com.stardew.craft.port.PortItemData;
import com.stardew.craft.StardewCraft;
import com.stardew.craft.client.ClientPlayerDataCache;
import com.stardew.craft.client.font.StardewFonts;
import com.stardew.craft.client.gui.common.SdvItemGrabArt;
import com.stardew.craft.client.gui.common.SdvItemGrabScreen;
import com.stardew.craft.menu.DyePotsMenu;
import net.minecraft.Util;
import net.minecraft.client.gui.GuiGraphics;
import com.stardew.craft.port.net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

public final class DyePotsScreen extends SdvItemGrabScreen<DyePotsMenu> {
    private static final ResourceLocation SHEET = texture("dye_bench");
    private static final ResourceLocation FRAME = texture("tailoring_frame");
    private static final ResourceLocation TILE = texture("tailoring_slot");
    private static final int[] COLORS = {0xDC0000, 0xFF8000, 0xFFE600, 0x0A8F00, 0x2E69CB, 0x7329B5};
    private boolean shortenedHelp;
    private final ItemStack[] last = new ItemStack[DyePotsMenu.POT_COUNT];
    private final ItemStack[] highlightedStacks = new ItemStack[36];
    private final int[] highlightedPots = new int[36];
    private final long[] added = new long[DyePotsMenu.POT_COUNT];

    private static ResourceLocation texture(String name) {
        return new ResourceLocation(StardewCraft.MODID, "textures/gui/" + name + ".png");
    }

    public DyePotsScreen(DyePotsMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title, DyePotsMenu.LAYOUT);
    }

    @Override protected int containerSlots() { return DyePotsMenu.POT_COUNT; }
    @Override protected SdvItemGrabArt.Source receiveSource() { return null; }

    @Override protected void drawMenuSurface(GuiGraphics g) {
        // The blue upper panel and the project's four-by-nine backpack share the tailoring frame.
        g.blit(FRAME, leftPos + 4, topPos + 20, 28, 36, 213, 170, 244, 210);
        SdvItemGrabArt.drawInventoryTiles(g, leftPos, topPos, layout, TILE);
    }

    private void sprite(GuiGraphics g, int x, int y, int u, int v, int w, int h) {
        g.blit(SHEET, leftPos + x, topPos + y, u, v, w, h, 160, 204);
    }

    private boolean over(double x, double y, int left, int top, int w, int h) {
        return SdvItemGrabArt.inside(x, y, leftPos + left, topPos + top, w, h);
    }

    private int hoveredPot(double x, double y) {
        for (int i = 0; i < containerSlots(); i++) if (over(x, y, 25 + 18 * i, 57, 16, 16)) return i;
        return -1;
    }

    @Override protected void renderExtras(GuiGraphics g, int mx, int my) {
        sprite(g, 8, 24, 0, 0, 142, 80);
        long now = Util.getMillis();
        for (int i = 0; i < containerSlots(); i++) {
            var item = menu.getSlot(i).getItem();
            if (last[i] == null || !ItemStack.isSameItemSameTags(item, last[i])) {
                if (last[i] != null && !item.isEmpty()) added[i] = now;
                last[i] = item.copyWithCount(1);
            }
            int x = 25 + 18 * i;
            if (!item.isEmpty()) g.renderItem(item, leftPos + x, topPos + 53);
            int frame = (int)Math.min(10L, (now - added[i]) / 50);
            if (frame >= 0 && frame < 10) {
                int color = COLORS[i];
                g.setColor((color >> 16 & 255) / 255f, (color >> 8 & 255) / 255f, (color & 255) / 255f, 1);
                sprite(g, x, 54, frame * 16, 128, 16, 16);
                g.setColor(1, 1, 1, 1);
            }
            sprite(g, x, 57, 32 + 16 * i, 80, 16, 16);
        }
        boolean full = menu.full();
        if (!full) g.setColor(1, 1, 1, .55f);
        sprite(g, 122, 76, full ? (int)(now / 100 % 6) * 24 : 0, full ? 180 : 80, 24, 24);
        g.setColor(1, 1, 1, 1);
        var small = StardewFonts.small();
        int lineHeight = StardewFonts.lineHeight(small);
        int y = topPos + 26;
        var description = small.split(label(full ? "DyePot_CanDye" : "DyePot_Help"), 57);
        var lines = small.split(label("DyePot_WillDye"), 57);
        int labelTop = topPos + 84 - lines.size() * lineHeight;
        shortenedHelp = y + description.size() * lineHeight > labelTop - 4;
        for (var line : description) {
            if (y + lineHeight > labelTop - 4) break;
            g.drawString(small, line, leftPos + 155, y, 0xFF39455C, false);
            y += lineHeight;
        }
        var shirt = ClientPlayerDataCache.getEquippedShirtStack();
        var pants = ClientPlayerDataCache.getEquippedPantsStack();
        y = labelTop;
        for (var line : lines) {
            g.drawString(small, line, leftPos + 184 - small.width(line) / 2, y, 0xFF39455C, false);
            y += lineHeight;
        }
        int x = leftPos + (eligible(shirt) && eligible(pants) ? 168 : 176);
        if (eligible(shirt)) { g.renderItem(shirt, x, y); x += 16; }
        if (eligible(pants)) g.renderItem(pants, x, y);

        int hovered = hoveredPot(mx, my);
        for (int i = containerSlots(); i < menu.slots.size(); i++) {
            Slot slot = menu.getSlot(i);
            var item = slot.getItem();
            if (item.isEmpty()) continue;
            int index = i - containerSlots();
            if (highlightedStacks[index] == null || !ItemStack.isSameItemSameTags(item, highlightedStacks[index])) {
                highlightedStacks[index] = item.copyWithCount(1);
                highlightedPots[index] = DyePotsMenu.potIndex(item);
            }
            int pot = highlightedPots[index];
            if (pot < 0 || (hovered >= 0 ? hovered != pot : menu.getSlot(pot).hasItem())) continue;
            int color = COLORS[pot];
            g.setColor((color >> 16 & 255) / 255f, (color >> 8 & 255) / 255f, (color & 255) / 255f, .85f);
            g.blit(SHEET, leftPos + slot.x, topPos + slot.y, 16, 16, 32, 96, 32, 32, 160, 204);
            g.setColor(1, 1, 1, 1);
        }
    }

    private static boolean eligible(ItemStack item) { return com.stardew.craft.port.PortItemProperties.has(item.getItem(), DataComponents.DYED_COLOR); }
    private static Component label(String key) { return Component.translatable("gui.stardewcraft.tailoring." + key); }

    @Override protected void renderExtraTooltips(GuiGraphics g, int x, int y) {
        if (shortenedHelp && over(x, y, 152, 24, 62, 49))
            g.renderTooltip(font, label(menu.full() ? "DyePot_CanDye" : "DyePot_Help"), x, y);
    }

    @Override public void port$renderSlot(GuiGraphics g, Slot slot) {
        if (slot.index >= containerSlots()) super.port$renderSlot(g, slot);
    }

    @Override public boolean mouseClicked(double x, double y, int button) {
        if (button == 0 && over(x, y, 122, 76, 24, 24)) {
            if (minecraft != null && minecraft.gameMode != null && menu.full() && menu.getCarried().isEmpty())
                minecraft.gameMode.handleInventoryButtonClick(menu.containerId, 0);
            return true;
        }
        return super.mouseClicked(x, y, button);
    }
}
