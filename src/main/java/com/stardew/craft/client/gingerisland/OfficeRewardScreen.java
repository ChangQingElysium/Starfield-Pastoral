package com.stardew.craft.client.gingerisland;

import com.stardew.craft.inventory.FarmBackpack;

import com.stardew.craft.client.gui.common.BackpackSlotArt;

import com.mojang.math.Axis;
import com.stardew.craft.client.gui.GeodeMenuTextures;
import com.stardew.craft.client.gui.common.CommonGuiTextures;
import com.stardew.craft.client.gui.common.StardewGuiContentSize;
import com.stardew.craft.client.gui.common.StardewGuiViewport;
import com.stardew.craft.client.gui.common.TrashCanWidget;
import com.stardew.craft.client.gui.overnight.StardewGuiUtil;
import com.stardew.craft.gingerisland.OfficeDonations;
import com.stardew.craft.gingerisland.OfficeDonations.Panel;
import com.stardew.craft.network.payload.CraftingMenuInventoryActionPayload;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import com.stardew.craft.port.net.neoforged.neoforge.network.PacketDistributor;

/** Professor Snail opens the ordinary 36-slot receiving ItemGrabMenu (source 0). */
public final class OfficeRewardScreen extends Screen implements com.stardew.craft.port.PortScreen, StardewGuiContentSize {
    private static final ResourceLocation CURSORS = new ResourceLocation("stardewcraft", "textures/gui/cursors.png");
    private static final int COLUMNS = 12;
    private static final int SLOT = 16;
    private static final int ROW_STEP = 17;
    private static final int INVENTORY_Y = 78;
    private final TrashCanWidget.Controller trash = new TrashCanWidget.Controller();
    private Panel board;
    private int ticks;

    OfficeRewardScreen(Panel board) {
        super(Component.translatable("stardewcraft.snail.choice.1"));
        this.board = board;
    }

    boolean accepts(Panel next) { return board.token().equals(next.token()); }
    void update(Panel next) { board = next; }

    @Override public int minimumCanvasWidth() { return 256; }
    @Override public int minimumCanvasHeight() { return 164; }
    @Override public boolean isPauseScreen() { return false; }

    // ItemGrabMenu and MenuWithInventory coordinates converted to the project's 4:1 design canvas.
    private int left() { return (width - 224) / 2; }
    private int top() { return (height - 120) / 2; }
    private int gridX(boolean rewards) { return left() + (rewards ? 8 : 9); }
    private int gridY(boolean rewards) { return top() + (rewards ? 0 : INVENTORY_Y) - 1; }
    private TrashCanWidget.Layout trashLayout() {
        return TrashCanWidget.Layout.original(left()+221, top()+78, 1f, 16, 26);
    }

    private int slotAt(boolean rewards, double mx, double my) {
        double dx = mx - gridX(rewards), dy = my - gridY(rewards);
        if (dx < 0 || dx >= COLUMNS*SLOT || dy < 0 || dy >= 3*ROW_STEP || dy % ROW_STEP >= SLOT) return -1;
        return (int) dy / ROW_STEP * COLUMNS + (int) dx / SLOT;
    }

    private ItemStack stackAt(boolean rewards, int index) {
        if (index < 0) return ItemStack.EMPTY;
        if (!rewards) return FarmBackpack.locked(minecraft.player, index) ? ItemStack.EMPTY : minecraft.player.getInventory().getItem(index);
        if (index >= board.rewards().size()) return ItemStack.EMPTY;
        var prize = board.rewards().get(index);
        return new ItemStack(OfficeDonations.reward(prize.item()), prize.count());
    }

    @Override public void tick() {
        if (++ticks % 20 == 0) OfficeDonationScreen.action(board, OfficeDonations.KEEP, -1, -1);
    }

    @Override public void renderBackground(GuiGraphics g, int mx, int my, float partialTick) {
        g.fill(0, 0, width, height, 0x80000000);
    }

    @Override public void render(GuiGraphics g, int mx, int my, float partialTick) {
        super.render(g, mx, my, partialTick);
        int x = left(), y = top();
        StardewGuiUtil.drawDialogueBoxFrame(g, x-6, y-18, 220, 80);
        StardewGuiUtil.drawDialogueBoxFrame(g, x-5, y+66, 220, 72);
        drawReceiveIcon(g, x, y);
        drawGrid(g, true);
        drawGrid(g, false);
        trash.render(g, trashLayout(), mx, my);
        GeodeMenuTextures.drawOkButton(g, x+221, y+112, (float)(1 / StardewGuiViewport.REFERENCE_SCALE));

        var menu = minecraft.player.containerMenu;
        var carried = menu.getCarried();
        if (!carried.isEmpty()) {
            g.renderItem(carried, mx-8, my-8);
            g.renderItemDecorations(font, carried, mx-8, my-8);
        }
        if (trash.renderTooltip(g, font, menu, trashLayout(), mx, my) || !carried.isEmpty()) return;
        var hovered = stackAt(true, slotAt(true, mx, my));
        if (hovered.isEmpty()) hovered = stackAt(false, slotAt(false, mx, my));
        if (!hovered.isEmpty()) g.renderTooltip(font, hovered, mx, my);
    }

    private void drawGrid(GuiGraphics g, boolean rewards) {
        for (int i = 0; i < COLUMNS*3; i++) {
            int x = gridX(rewards) + i%COLUMNS*SLOT, y = gridY(rewards) + i/COLUMNS*ROW_STEP;
            CommonGuiTextures.drawMenuTile(g, x, y, SLOT, SLOT, 10);
            if (!rewards && BackpackSlotArt.draw(g, i, x, y, SLOT)) continue;
            ItemStack stack = stackAt(rewards, i);
            if (!stack.isEmpty()) {
                g.renderItem(stack, x, y);
                g.renderItemDecorations(font, stack, x, y);
            }
        }
    }

    private static void drawReceiveIcon(GuiGraphics g, int x, int y) {
        g.pose().pushPose();
        g.pose().translate(x-16, y+105, 0);
        g.pose().mulPose(Axis.ZP.rotationDegrees(-90));
        g.blit(CURSORS, 0, 0, 16, 368, 12, 16, 704, 2256);
        g.blit(CURSORS, 8, 0, 21, 368, 11, 16, 704, 2256);
        g.pose().popPose();
        g.blit(CURSORS, x-10, y+90, 4, 372, 8, 11, 704, 2256);
    }

    @Override public boolean mouseClicked(double mx, double my, int button) {
        if (button != 0) return super.mouseClicked(mx, my, button);
        var menu = minecraft.player.containerMenu;
        if (trash.click(menu, trashLayout(), mx, my, button)) return true;
        if (mx >= left()+221 && mx < left()+237 && my >= top()+112 && my < top()+128) {
            onClose();
            return true;
        }
        int reward = slotAt(true, mx, my);
        if (reward >= 0 && reward < board.rewards().size() && menu.getCarried().isEmpty()) {
            OfficeDonationScreen.action(board, OfficeDonations.COLLECT, board.rewards().get(reward).ticket(), -1);
            return true;
        }
        int slot = slotAt(false, mx, my);
        if (slot < 0) return false;
        if (FarmBackpack.locked(minecraft.player, slot)) return true;
        PacketDistributor.sendToServer(new CraftingMenuInventoryActionPayload(
                CraftingMenuInventoryActionPayload.ACTION_CLICK_SLOT, slot, false));
        return true;
    }

    @Override public boolean keyPressed(int key, int scan, int mods) {
        return trash.deleteKey(minecraft.player.containerMenu, key) || super.keyPressed(key, scan, mods);
    }

    @Override public void onClose() {
        if (!minecraft.player.containerMenu.getCarried().isEmpty()) return;
        OfficeDonationScreen.action(board, OfficeDonations.CLOSE, -1, -1);
        super.onClose();
    }
}
