package com.stardew.craft.client.gui.overnight;

import com.stardew.craft.client.font.StardewFonts;
import com.stardew.craft.client.gui.common.CommonGuiTextures;
import com.stardew.craft.client.gui.common.GuiText;
import com.stardew.craft.client.gui.common.sdv.SdvUi;
import com.stardew.craft.network.overnight.ClientOvernightHandler;
import com.stardew.craft.network.payload.PassOutPayload;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

import java.util.List;

/**
 * 晕倒惩罚摘要屏幕，按原版 ItemListMenu 绘制。
 * 显示倒地原因、金币损失、丢失物品列表。
 * 保持显示直到玩家主动确认，忽略刚进入界面时的操作及按键连发。
 */
@OnlyIn(Dist.CLIENT)
@SuppressWarnings("null")
public class PassOutSummaryScreen extends Screen implements com.stardew.craft.port.PortScreen {

    private static final int INPUT_GUARD_TICKS = 20;

    private final PassOutPayload payload;
    /** null = 独立模式；非 null = 链式模式（2AM 夜间结算） */
    @javax.annotation.Nullable
    private final java.util.List<net.minecraft.client.gui.screens.Screen> siblingScreens;
    private int ticksOpen;
    private final java.util.Set<Integer> heldConfirmKeys = new java.util.HashSet<>();
    private boolean closeRequested;
    private int page;

    @Override
    protected void init() {
        // A key held through the rescue dialogue must be released before it can dismiss this screen.
        for (int key : new int[]{org.lwjgl.glfw.GLFW.GLFW_KEY_ENTER, org.lwjgl.glfw.GLFW.GLFW_KEY_KP_ENTER,
                org.lwjgl.glfw.GLFW.GLFW_KEY_SPACE, org.lwjgl.glfw.GLFW.GLFW_KEY_ESCAPE}) {
            if (com.mojang.blaze3d.platform.InputConstants.isKeyDown(minecraft.getWindow().getWindow(), key)) {
                heldConfirmKeys.add(key);
            }
        }
    }

    /** 独立模式构造（战斗死亡/体力耗尽） */
    public PassOutSummaryScreen(PassOutPayload payload) {
        this(payload, null);
    }

    /** 链式模式构造（2AM 晕倒 → 接入夜间结算画面链） */
    public PassOutSummaryScreen(PassOutPayload payload, @javax.annotation.Nullable java.util.List<net.minecraft.client.gui.screens.Screen> siblingScreens) {
        super(Component.empty());
        this.payload = payload;
        this.siblingScreens = siblingScreens;
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public void tick() {
        ticksOpen++;
    }

    /**
     * ItemListMenu.draw on the design canvas (1 unit = 4 SDV px): drawTextureBox, the SpriteText title, one
     * row per lost item (MenuTiles slot, item, SpriteText name, 68 px apart) and a closing row that carries the
     * money lost, back/forward arrows when the list pages, and the OK tile beside the box. The black backdrop is
     * Game1.fadeToBlackRect. Our reason line sits under the title.
     */
    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        SdvUi.fade(graphics, width, height, 1.0F);
        Layout layout = layout();
        SdvUi.textureBox(graphics, 384, 373, 18, layout.x, layout.y, layout.w, layout.h, true, 1.0F);

        List<ItemStack> lostItems = lostItems();
        Component title = lostItems.isEmpty() ? getReasonText()
                : Component.translatable("stardewcraft.passout.items_lost");
        int centerX = layout.x + layout.w / 2;
        int titleY = layout.y + 11;
        drawSpriteText(graphics, title, centerX, titleY, layout.w - 16, true);
        int rowY = layout.y + 25;
        if (!lostItems.isEmpty()) {
            Component reason = getReasonText();
            Font small = SdvUi.small();
            int reasonWidth = Math.min(small.width(reason), layout.w - 16);
            SdvUi.shadowed(graphics, small, GuiText.ellipsize(small, reason, layout.w - 16).getVisualOrderText(),
                    centerX - reasonWidth / 2, rowY - 2, SdvUi.TEXT, 1.0F);
            rowY += SdvUi.line(small);
        }
        int rowX = layout.x + 8;
        int perPage = layout.rowsPerPage;
        int rows = lostItems.size() + 1;
        page = Math.max(0, Math.min(page, (rows - 1) / perPage));
        for (int index = page * perPage; index < Math.min(rows, (page + 1) * perPage); index++) {
            if (index < lostItems.size()) {
                ItemStack stack = lostItems.get(index);
                com.stardew.craft.client.gui.common.sdv.SdvHoverText.menuTile(graphics, rowX, rowY, 10, 1.0F);
                CommonGuiTextures.drawItem(graphics, stack, rowX, rowY, 1.0F);
                if (stack.getCount() > 1) CommonGuiTextures.drawItemDecorations(graphics, font, stack, rowX, rowY, 1.0F);
                drawSpriteText(graphics, stack.getHoverName(), rowX + 19, rowY + 3, layout.w - 35, false);
                rowY += 17;
            } else if (payload.moneyLost() > 0) {
                drawSpriteText(graphics, Component.translatable("stardewcraft.passout.money_lost", payload.moneyLost()),
                        rowX + 19, rowY + 3, layout.w - 35, false);
            }
        }
        if (page > 0) SdvUi.cursors(graphics, layout.backX(), layout.arrowY(), 352, 495, 12, 11);
        if (rows > (page + 1) * perPage) SdvUi.cursors(graphics, layout.forwardX(), layout.arrowY(), 365, 495, 12, 11);
        boolean okHover = SdvUi.inside(mouseX, mouseY, layout.okX(), layout.okY(), 16, 16);
        SdvUi.tile(graphics, layout.okX(), layout.okY(), SdvUi.TILE_OK, ticksOpen < INPUT_GUARD_TICKS ? 0.5F
                : okHover ? 1.0F : 0.9F);
    }

    /** SpriteText (baked gold sheet) at its native size, centred or left-aligned, ellipsized to fit. */
    private void drawSpriteText(GuiGraphics graphics, Component text, int x, int y, int maxWidth, boolean centered) {
        Font sprite = Minecraft.getInstance().font;
        Component shown = GuiText.ellipsize(sprite, StardewFonts.bannerTitle(text), Math.max(1, maxWidth));
        int drawX = centered ? x - sprite.width(shown) / 2 : x;
        graphics.drawString(sprite, shown, drawX, y, 0xFFFFFFFF, false);
    }

    private List<ItemStack> lostItems() {
        List<ItemStack> items = payload.lostItems();
        return items == null ? List.of() : items;
    }

    /** ItemListMenu: width min(800, w - 128) px, height min(720, h - 128) px, 68 px rows below a 96 px header. */
    private Layout layout() {
        int w = Math.min(200, width - 32 - 20);
        int h = Math.min(180, height - 32);
        int x = width / 2 - w / 2;
        int y = height / 2 - h / 2;
        int header = lostItems().isEmpty() ? 25 : 25 + SdvUi.line(SdvUi.small());
        int rowsPerPage = Math.max(1, (h - header - 16) / 17);
        return new Layout(x, y, w, h, rowsPerPage);
    }

    private record Layout(int x, int y, int w, int h, int rowsPerPage) {
        int okX() { return x + w + 1; }
        int okY() { return y + h - 24; }
        int arrowY() { return y + h - 16; }
        int backX() { return x - 16; }
        int forwardX() { return x + w - 20; }
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (isConfirmKey(keyCode) && heldConfirmKeys.add(keyCode)) requestClose();
        return true;
    }

    @Override
    public boolean keyReleased(int keyCode, int scanCode, int modifiers) {
        heldConfirmKeys.remove(keyCode);
        return true;
    }

    private static boolean isConfirmKey(int key) {
        return key == org.lwjgl.glfw.GLFW.GLFW_KEY_ENTER || key == org.lwjgl.glfw.GLFW.GLFW_KEY_KP_ENTER
                || key == org.lwjgl.glfw.GLFW.GLFW_KEY_SPACE || key == org.lwjgl.glfw.GLFW.GLFW_KEY_ESCAPE;
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button != org.lwjgl.glfw.GLFW.GLFW_MOUSE_BUTTON_LEFT) return true;
        // The page arrows turn pages; any other left click (the OK tile included) confirms, as before.
        if (minecraft != null && pageArrowClicked(mouseX, mouseY)) return true;
        requestClose();
        return true;
    }

    private boolean pageArrowClicked(double mouseX, double mouseY) {
        Layout layout = layout();
        int rows = lostItems().size() + 1;
        if (page > 0 && SdvUi.inside(mouseX, mouseY, layout.backX(), layout.arrowY(), 12, 11)) {
            page--;
            SdvUi.play(net.minecraft.sounds.SoundEvents.UI_BUTTON_CLICK.value());
            return true;
        }
        if (rows > (page + 1) * layout.rowsPerPage
                && SdvUi.inside(mouseX, mouseY, layout.forwardX(), layout.arrowY(), 12, 11)) {
            page++;
            SdvUi.play(net.minecraft.sounds.SoundEvents.UI_BUTTON_CLICK.value());
            return true;
        }
        return false;
    }

    private void requestClose() {
        if (ticksOpen < INPUT_GUARD_TICKS || closeRequested) return;
        closeRequested = true;
        close();
    }

    protected void close() {
        com.stardew.craft.StardewCraft.LOGGER.info("[OVERNIGHT_CLIENT] PassOutSummaryScreen.close() chainMode={}, siblingCount={}",
            siblingScreens != null, siblingScreens != null ? siblingScreens.size() : -1);
        if (siblingScreens != null) {
            ClientOvernightHandler.openNextScreen("passout_summary");
        } else {
            Minecraft.getInstance().setScreen(null);
        }
    }

    @Override
    public void onClose() {
        requestClose();
    }

    private Component getReasonText() {
        return switch (payload.passOutType()) {
            case COMBAT_MINE -> Component.translatable("stardewcraft.passout.reason.mine");
            case COMBAT_OVERWORLD, COMBAT_ISLAND -> Component.translatable("stardewcraft.passout.reason.overworld");
            case COMBAT_DESERT_FESTIVAL -> Component.translatable("stardewcraft.passout.reason.mine");
            case EXHAUSTION_2AM -> Component.translatable("stardewcraft.passout.reason.2am");
            case EXHAUSTION_STAMINA -> Component.translatable("stardewcraft.passout.reason.stamina");
        };
    }
}
