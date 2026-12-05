package com.stardew.craft.client.gui.common;

import com.stardew.craft.inventory.FarmBackpack;

import com.stardew.craft.menu.SdvItemGrabLayout;
import com.stardew.craft.network.payload.CraftingMenuInventoryActionPayload;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import com.stardew.craft.port.net.neoforged.neoforge.network.PacketDistributor;

@SuppressWarnings("null")
public class CutsceneGiftOverflowScreen extends Screen implements StardewGuiContentSize {
    private static final SdvItemGrabLayout LAYOUT = SdvItemGrabLayout.grid(12, 3);
    private final java.util.List<ItemStack> rewards;
    private final java.util.function.IntConsumer collect;
    private final TrashCanWidget.Controller trashCan = new TrashCanWidget.Controller();
    private int leftPos, topPos;

    public CutsceneGiftOverflowScreen(Component title, java.util.List<ItemStack> rewards, java.util.function.IntConsumer collect) {
        super(title);
        this.rewards = java.util.List.copyOf(rewards);
        this.collect = collect;
    }

    @Override public int minimumCanvasWidth() { return LAYOUT.width() + 2 * (LAYOUT.trashX() + 18 - LAYOUT.width()) + 8; }
    @Override public int minimumCanvasHeight() { return LAYOUT.height() + 8; }

    @Override protected void init() {
        leftPos = (width - LAYOUT.width()) / 2;
        topPos = (height - LAYOUT.height()) / 2;
    }

    private static int slotIndex(int cell) { return cell < 27 ? cell + 9 : cell - 27; }
    private int rewardX(int cell) { return leftPos + LAYOUT.cellIndexX(cell); }
    private int rewardY(int cell) { return topPos + LAYOUT.cellIndexY(cell); }
    private int okX() { return leftPos + LAYOUT.okX(); }
    private int okY() { return topPos + LAYOUT.okY(); }
    private TrashCanWidget.Layout trashLayout() {
        return TrashCanWidget.Layout.original(leftPos + LAYOUT.trashX(), topPos + LAYOUT.trashY(), 1F, 16, 26);
    }

    @Override public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        g.fill(0, 0, width, height, 0x80000000);
        SdvItemGrabArt.drawFrames(g, leftPos, topPos, LAYOUT);
        SdvItemGrabArt.drawReceiveArrows(g, leftPos, topPos, LAYOUT, SdvItemGrabArt.Source.OVERFLOW);
        SdvItemGrabArt.drawContainerTiles(g, leftPos, topPos, LAYOUT, cell -> true);
        SdvItemGrabArt.drawInventoryTiles(g, leftPos, topPos, LAYOUT);
        trashCan.render(g, trashLayout(), mouseX, mouseY);
        SdvItemGrabArt.drawOk(g, okX(), okY());

        ItemStack hovered = ItemStack.EMPTY;
        for (int cell = 0; cell < rewards.size(); cell++) {
            var reward = rewards.get(cell);
            if (reward.isEmpty()) continue;
            g.renderItem(reward, rewardX(cell), rewardY(cell));
            g.renderItemDecorations(font, reward, rewardX(cell), rewardY(cell));
            if (SdvItemGrabArt.inside(mouseX, mouseY, rewardX(cell), rewardY(cell), 16, 16)) hovered = reward;
        }
        for (int i = 0; i < 36; i++) {
            int x = leftPos + LAYOUT.playerSlotX(i), y = topPos + LAYOUT.playerSlotY(i);
            if (BackpackSlotArt.draw(g, slotIndex(i), x, y, 16)) continue;
            ItemStack stack = minecraft.player == null ? ItemStack.EMPTY : minecraft.player.getInventory().getItem(slotIndex(i));
            if (stack.isEmpty()) continue;
            g.renderItem(stack, x, y);
            g.renderItemDecorations(font, stack, x, y);
            if (SdvItemGrabArt.inside(mouseX, mouseY, x, y, 16, 16)) hovered = stack;
        }
        if (minecraft.player == null) return;
        ItemStack carried = minecraft.player.containerMenu.getCarried();
        if (!carried.isEmpty()) {
            g.pose().pushPose();
            g.pose().translate(0, 0, 300);
            g.renderItem(carried, mouseX - 8, mouseY - 8);
            g.renderItemDecorations(font, carried, mouseX - 8, mouseY - 8);
            g.pose().popPose();
        } else if (!hovered.isEmpty()) {
            g.renderTooltip(font, hovered, mouseX, mouseY);
        }
        trashCan.renderTooltip(g, font, minecraft.player.containerMenu, trashLayout(), mouseX, mouseY);
    }

    @Override public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (minecraft.player != null && trashCan.click(minecraft.player.containerMenu, trashLayout(), mouseX, mouseY, button)) {
            return true;
        }
        for (int cell = 0; cell < rewards.size(); cell++) {
            if (SdvItemGrabArt.inside(mouseX, mouseY, rewardX(cell), rewardY(cell), 16, 16)) {
                collect.accept(cell);
                return true;
            }
        }
        if (button == 0 && SdvItemGrabArt.inside(mouseX, mouseY, okX(), okY(), 16, 16)) {
            collect.accept(-1);
            return true;
        }
        for (int i = 0; i < 36; i++) {
            int x = leftPos + LAYOUT.playerSlotX(i), y = topPos + LAYOUT.playerSlotY(i);
            if (SdvItemGrabArt.inside(mouseX, mouseY, x, y, 16, 16)) {
                if (FarmBackpack.locked(minecraft.player, slotIndex(i))) return true;
                PacketDistributor.sendToServer(new CraftingMenuInventoryActionPayload(
                    CraftingMenuInventoryActionPayload.ACTION_CLICK_SLOT, slotIndex(i), button == 1));
                return true;
            }
        }
        if (minecraft.player != null && !minecraft.player.containerMenu.getCarried().isEmpty()) {
            PacketDistributor.sendToServer(new CraftingMenuInventoryActionPayload(
                CraftingMenuInventoryActionPayload.ACTION_DROP_CARRIED, -1, false));
        }
        return true;
    }

    @Override public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        return minecraft.player != null && trashCan.deleteKey(minecraft.player.containerMenu, keyCode)
                || super.keyPressed(keyCode, scanCode, modifiers);
    }

    @Override public boolean shouldCloseOnEsc() { return false; }
}
