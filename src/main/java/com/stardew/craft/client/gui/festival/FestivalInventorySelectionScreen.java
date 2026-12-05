package com.stardew.craft.client.gui.festival;

import com.stardew.craft.inventory.FarmBackpack;

import com.stardew.craft.client.gui.common.BackpackSlotArt;

import com.stardew.craft.client.gui.common.SdvItemGrabArt;
import com.stardew.craft.client.gui.common.StardewGuiContentSize;
import com.stardew.craft.client.gui.overnight.StardewGuiUtil;
import com.stardew.craft.client.font.StardewFonts;
import com.stardew.craft.menu.SdvItemGrabLayout;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.item.ItemStack;

import java.util.List;

/** Inventory-only festival ItemGrabMenu with a localized message and eligible-slot highlighting. */
@SuppressWarnings("null")
public abstract class FestivalInventorySelectionScreen extends Screen implements StardewGuiContentSize {
    /** The receiving grid's dialogue box (80) plus the 4-unit gap the inventory keeps below it. */
    private static final int MESSAGE_SPACE = 84;
    private static final int MESSAGE_MAX_TEXT = 196;
    private static final int TEXT_COLOR = 0xFF56160C;
    private static final SdvItemGrabLayout LAYOUT = SdvItemGrabLayout.inventoryOnly(MESSAGE_SPACE);

    private int leftPos;
    private int topPos;

    protected FestivalInventorySelectionScreen(Component title) {
        super(title);
    }

    protected abstract boolean selectable(ItemStack stack);
    protected abstract void choose(int slot);
    protected boolean showsDoneButton() { return false; }
    protected boolean acceptsButton(int button) { return true; }

    @Override public int minimumCanvasWidth() { return showsDoneButton() ? LAYOUT.width() + 2 * (LAYOUT.okX() + 16 - LAYOUT.width()) + 8 : LAYOUT.width() + 16; }
    @Override public int minimumCanvasHeight() { return LAYOUT.height() + 16; }

    @Override
    protected void init() {
        leftPos = (width - LAYOUT.width()) / 2;
        topPos = (height - LAYOUT.height()) / 2;
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        // Deliberately avoid Screen.renderBackground(): it enables the 1.21 blur pass.
        graphics.fill(0, 0, width, height, 0x80000000);
        drawMessage(graphics);
        SdvItemGrabArt.drawInventoryFrame(graphics, leftPos, topPos, LAYOUT);
        if (showsDoneButton()) SdvItemGrabArt.drawOk(graphics, leftPos + LAYOUT.okX(), topPos + LAYOUT.okY());

        ItemStack hovered = ItemStack.EMPTY;
        for (int i = 0; i < 36; i++) {
            int x = leftPos + LAYOUT.playerSlotX(i), y = topPos + LAYOUT.playerSlotY(i);
            SdvItemGrabArt.drawTile(graphics, x, y);
            if (BackpackSlotArt.draw(graphics, slotIndex(i), x, y, 16)) continue;
            ItemStack stack = inventoryStack(slotIndex(i));
            if (stack.isEmpty()) continue;
            graphics.renderItem(stack, x, y);
            graphics.renderItemDecorations(font, stack, x, y);
            if (!selectable(stack)) SdvItemGrabArt.fadeItem(graphics, x, y);
            if (SdvItemGrabArt.inside(mouseX, mouseY, x, y, 16, 16)) hovered = stack;
        }
        if (!hovered.isEmpty()) graphics.renderTooltip(font, hovered, mouseX, mouseY);
    }

    /** Game1.drawDialogueBox(centerX, centerY, message): the box is sized to the wrapped text. */
    private void drawMessage(GuiGraphics graphics) {
        // Game1.drawDialogueBox(x, y, message) measures and draws with Game1.dialogueFont; smallFont when the
        // native-size dialogueFont would not fit the 80-unit message area.
        int maxBoxHeight = MESSAGE_SPACE - SdvItemGrabLayout.BOX_GAP;
        net.minecraft.client.gui.Font font = StardewFonts.dialogue();
        List<FormattedCharSequence> lines = font.split(title, MESSAGE_MAX_TEXT);
        if (lines.size() * (StardewFonts.lineHeight(font) + 2) + 26 > maxBoxHeight) {
            font = StardewFonts.small();
            lines = font.split(title, MESSAGE_MAX_TEXT);
        }
        int lineHeight = StardewFonts.lineHeight(font) + 2;
        int maxLines = Math.max(1, (maxBoxHeight - 26) / lineHeight);
        if (lines.size() > maxLines) lines = lines.subList(0, maxLines); // keeps the box inside the grid area
        int textWidth = 0;
        for (FormattedCharSequence line : lines) textWidth = Math.max(textWidth, font.width(line));
        int boxWidth = Math.max(48, textWidth + 28);
        int boxHeight = Math.max(40, lines.size() * lineHeight + 26);
        int boxX = leftPos + LAYOUT.width() / 2 - boxWidth / 2;
        int boxY = topPos + (MESSAGE_SPACE - SdvItemGrabLayout.BOX_GAP - boxHeight) / 2;
        StardewGuiUtil.drawDialogueBoxFrame(graphics, boxX, boxY, boxWidth, boxHeight);
        int y = boxY + (boxHeight - lines.size() * lineHeight) / 2 + 1;
        for (FormattedCharSequence line : lines) {
            graphics.drawString(font, line, boxX + boxWidth / 2 - font.width(line) / 2, y, TEXT_COLOR, false);
            y += lineHeight;
        }
    }

    /** Layout order is 27 backpack cells then the hotbar; Minecraft inventory indexes 9..35 then 0..8. */
    private static int slotIndex(int cell) { return cell < 27 ? cell + 9 : cell - 27; }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (!acceptsButton(button)) return false;
        if (showsDoneButton() && button == 0 && SdvItemGrabArt.inside(mouseX, mouseY,
                leftPos + LAYOUT.okX(), topPos + LAYOUT.okY(), 16, 16)) {
            onClose();
            return true;
        }
        for (int i = 0; i < 36; i++) {
            int x = leftPos + LAYOUT.playerSlotX(i), y = topPos + LAYOUT.playerSlotY(i);
            if (!SdvItemGrabArt.inside(mouseX, mouseY, x, y, 16, 16)) continue;
            int slot = slotIndex(i);
            ItemStack stack = inventoryStack(slot);
            if (!stack.isEmpty() && selectable(stack)) {
                choose(slot);
                minecraft.setScreen(null);
            }
            return true;
        }
        return true;
    }

    private ItemStack inventoryStack(int slot) {
        if (minecraft.player == null || slot < 0 || slot >= FarmBackpack.capacity(minecraft.player)) {
            return ItemStack.EMPTY;
        }
        return minecraft.player.getInventory().getItem(slot);
    }

}
