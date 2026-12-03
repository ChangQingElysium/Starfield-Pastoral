package com.stardew.craft.client.hud;

import com.stardew.craft.Config;
import com.stardew.craft.client.ModClientEvents;
import com.stardew.craft.sound.ModSounds;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.util.Mth;
import org.lwjgl.glfw.GLFW;

import java.util.EnumMap;

/**
 * Direct-manipulation editor for the player-facing HUD groups selected for customization. The editor shell
 * uses original Stardew parts at an integer sprite scale (one sprite pixel = {@link #k()} GUI pixels): a
 * menu-texture toolbar with the title / selection, an OptionsButton reset and the OK tile to finish; the
 * selected group gets the Billboard "today" frame with option-highlight handles, hovered groups the
 * option highlight. Editing, snapping and saving are unchanged.
 */
public final class StardewHudLayoutEditorScreen extends Screen implements com.stardew.craft.port.PortScreen {
    private static final Config.HudElement[] EDITABLE_ELEMENTS = {
            Config.HudElement.MAIN,
            Config.HudElement.PLAYER_BARS,
            Config.HudElement.NOTIFICATIONS,
            Config.HudElement.WEAPON_SKILLS,
            Config.HudElement.SKILL_XP
    };

    private static final int SNAP_DISTANCE = 8;
    private static final int GRID_SIZE = 8;
    private static final int HANDLE_HIT_SIZE = 7;

    private final Screen parent;
    private final EnumMap<Config.HudElement, HudBox> boxes = new EnumMap<>(Config.HudElement.class);
    private Config.HudElement selected;
    private DragMode dragMode = DragMode.NONE;
    private double dragStartMouseX;
    private double dragStartMouseY;
    private HudBox dragStartBox;

    public StardewHudLayoutEditorScreen(Screen parent) {
        super(Component.translatable("stardewcraft.hud_editor.title"));
        this.parent = parent;
    }

    @Override
    protected void init() {
        super.init();
        loadPlacements();
    }

    private void loadPlacements() {
        boxes.clear();
        for (Config.HudElement element : EDITABLE_ELEMENTS) {
            int baseWidth = element == Config.HudElement.PLAYER_BARS ? StardewPlayerHud.baseWidth() : element.baseWidth();
            int baseHeight = element == Config.HudElement.PLAYER_BARS ? StardewPlayerHud.baseHeight() : element.baseHeight();
            StardewHudLayout.Placement placement = StardewHudLayout.current(
                    element, width, height, baseWidth, baseHeight);
            boxes.put(element, new HudBox(placement.x(), placement.y(), placement.width(), placement.height(),
                    placement.scale(), baseWidth, baseHeight));
        }
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button != 0) {
            return super.mouseClicked(mouseX, mouseY, button);
        }
        updateToolbarEdge();
        if (doneButton().contains(mouseX, mouseY)) {
            onClose();
            return true;
        }
        if (toolbar().contains(mouseX, mouseY) && !resetButton().contains(mouseX, mouseY)) return true;
        if (resetButton().contains(mouseX, mouseY)) {
            if (selected == null) {
                StardewHudLayout.reset();
            } else {
                StardewHudLayout.reset(selected);
            }
            loadPlacements();
            playUi(ModSounds.SMALL_SELECT.get(), 0.7F, 0.9F);
            return true;
        }

        if (selected != null) {
            HudBox selectedBox = boxes.get(selected);
            DragMode handle = handleAt(selectedBox, mouseX, mouseY);
            if (handle != DragMode.NONE) {
                beginDrag(handle, mouseX, mouseY, selectedBox);
                return true;
            }
        }

        for (int i = EDITABLE_ELEMENTS.length - 1; i >= 0; i--) {
            Config.HudElement element = EDITABLE_ELEMENTS[i];
            HudBox box = boxes.get(element);
            if (box.contains(mouseX, mouseY)) {
                selected = element;
                beginDrag(DragMode.MOVE, mouseX, mouseY, box);
                return true;
            }
        }
        selected = null;
        dragMode = DragMode.NONE;
        dragStartBox = null;
        return true;
    }

    private void beginDrag(DragMode mode, double mouseX, double mouseY, HudBox box) {
        dragMode = mode;
        dragStartMouseX = mouseX;
        dragStartMouseY = mouseY;
        dragStartBox = box.copy();
        playUi(ModSounds.SMALL_SELECT.get(), 0.4F, 1.08F);
    }

    @Override
    public boolean mouseDragged(double mouseX, double mouseY, int button, double dragX, double dragY) {
        if (button != 0 || selected == null || dragMode == DragMode.NONE || dragStartBox == null) {
            return super.mouseDragged(mouseX, mouseY, button, dragX, dragY);
        }
        HudBox box = boxes.get(selected);
        if (dragMode == DragMode.MOVE) {
            moveSelected(box, mouseX, mouseY);
        } else {
            resizeSelected(box, mouseX, mouseY);
        }
        return true;
    }

    private void moveSelected(HudBox box, double mouseX, double mouseY) {
        int rawX = (int) Math.round(dragStartBox.x + mouseX - dragStartMouseX);
        int rawY = (int) Math.round(dragStartBox.y + mouseY - dragStartMouseY);
        int x = snapToGrid(rawX);
        int y = snapToGrid(rawY);
        int centeredX = width / 2 - box.width / 2;
        int centeredY = height / 2 - box.height / 2;
        if (Math.abs(rawX - centeredX) <= SNAP_DISTANCE) x = centeredX;
        if (Math.abs(rawY - centeredY) <= SNAP_DISTANCE) y = centeredY;
        box.x = Mth.clamp(x, 0, Math.max(0, width - box.width));
        box.y = Mth.clamp(y, 0, Math.max(0, height - box.height));
    }

    private static int snapToGrid(int value) {
        return Math.round(value / (float) GRID_SIZE) * GRID_SIZE;
    }

    private void resizeSelected(HudBox box, double mouseX, double mouseY) {
        int baseWidth = box.baseWidth;
        int baseHeight = box.baseHeight;
        float startScale = dragStartBox.scale;
        float scaleX = startScale;
        float scaleY = startScale;
        if (dragMode.left) scaleX = (float) (dragStartBox.right() - mouseX) / baseWidth;
        if (dragMode.right) scaleX = (float) (mouseX - dragStartBox.x) / baseWidth;
        if (dragMode.top) scaleY = (float) (dragStartBox.bottom() - mouseY) / baseHeight;
        if (dragMode.bottom) scaleY = (float) (mouseY - dragStartBox.y) / baseHeight;

        float nextScale;
        if (dragMode.hasHorizontal() && dragMode.hasVertical()) {
            nextScale = Math.abs(scaleX - startScale) >= Math.abs(scaleY - startScale) ? scaleX : scaleY;
        } else {
            nextScale = dragMode.hasHorizontal() ? scaleX : scaleY;
        }
        float visualScale = StardewHudLayout.visualScaleFactor(selected);
        nextScale = Mth.clamp(nextScale,
                StardewHudLayout.MIN_SCALE_PERCENT / 100.0F * visualScale,
                StardewHudLayout.MAX_SCALE_PERCENT / 100.0F * visualScale);

        if (selected == Config.HudElement.PLAYER_BARS
                || com.stardew.craft.client.font.StardewFonts.readingScale() != 1.0F) {
            nextScale = com.stardew.craft.client.gui.common.ReadingTextLayout.fitHudScale(
                    nextScale, baseWidth, baseHeight, width, height);
        }
        int nextWidth = Math.max(1, Math.round(baseWidth * nextScale));
        int nextHeight = Math.max(1, Math.round(baseHeight * nextScale));
        int nextX = dragMode.left ? dragStartBox.right() - nextWidth
                : dragMode.right ? dragStartBox.x : dragStartBox.centerX() - nextWidth / 2;
        int nextY = dragMode.top ? dragStartBox.bottom() - nextHeight
                : dragMode.bottom ? dragStartBox.y : dragStartBox.centerY() - nextHeight / 2;

        box.scale = nextScale;
        box.width = nextWidth;
        box.height = nextHeight;
        box.x = Mth.clamp(nextX, 0, Math.max(0, width - nextWidth));
        box.y = Mth.clamp(nextY, 0, Math.max(0, height - nextHeight));
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        if (button == 0 && dragMode != DragMode.NONE) {
            saveSelected();
            dragMode = DragMode.NONE;
            dragStartBox = null;
            playUi(ModSounds.SMALL_SELECT.get(), 0.35F, 0.94F);
            return true;
        }
        return super.mouseReleased(mouseX, mouseY, button);
    }

    private void saveSelected() {
        if (selected == null) return;
        HudBox box = boxes.get(selected);
        float visualScale = StardewHudLayout.visualScaleFactor(selected);
        StardewHudLayout.setScalePercent(selected, Math.round(box.scale / visualScale * 100.0F));
        StardewHudLayout.saveDraggedPosition(selected, width, height,
                box.x, box.y, box.width, box.height);
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (selected == null) return super.keyPressed(keyCode, scanCode, modifiers);
        int step = hasShiftDown() ? 5 : 1;
        HudBox box = boxes.get(selected);
        if (keyCode == GLFW.GLFW_KEY_LEFT) box.x -= step;
        else if (keyCode == GLFW.GLFW_KEY_RIGHT) box.x += step;
        else if (keyCode == GLFW.GLFW_KEY_UP) box.y -= step;
        else if (keyCode == GLFW.GLFW_KEY_DOWN) box.y += step;
        else return super.keyPressed(keyCode, scanCode, modifiers);
        box.x = Mth.clamp(box.x, 0, Math.max(0, width - box.width));
        box.y = Mth.clamp(box.y, 0, Math.max(0, height - box.height));
        return true;
    }

    @Override
    public boolean keyReleased(int keyCode, int scanCode, int modifiers) {
        if (selected != null && (keyCode == GLFW.GLFW_KEY_LEFT || keyCode == GLFW.GLFW_KEY_RIGHT
                || keyCode == GLFW.GLFW_KEY_UP || keyCode == GLFW.GLFW_KEY_DOWN)) {
            saveSelected();
            return true;
        }
        return super.keyReleased(keyCode, scanCode, modifiers);
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        graphics.fill(0, 0, width, height, 0x78000000);
        // While a group is being dragged the toolbar stays put; it relocates once the drag ends (next frame).
        if (dragMode == DragMode.NONE) updateToolbarEdge();
        drawGrid(graphics);
        for (Config.HudElement element : EDITABLE_ELEMENTS) {
            renderActualPreview(graphics, element, boxes.get(element));
        }
        Config.HudElement hovered = elementAt(mouseX, mouseY);
        if (hovered != null && hovered != selected && !toolbar().contains(mouseX, mouseY)) {
            HudBox box = boxes.get(hovered);
            com.stardew.craft.client.gui.common.CommonGuiTextures.drawOptionHighlightBox(
                    graphics, box.x, box.y, box.width, box.height, k());
        }
        if (selected != null) {
            drawSelectedFrame(graphics, boxes.get(selected));
        }
        drawToolbar(graphics, mouseX, mouseY);
    }

    private void drawGrid(GuiGraphics graphics) {
        int dotColor = 0x28FFFFFF;
        for (int y = 0; y < height; y += GRID_SIZE) {
            for (int x = 0; x < width; x += GRID_SIZE) {
                graphics.fill(x, y, x + 1, y + 1, dotColor);
            }
        }
        drawDashedVertical(graphics, width / 3, 0x407A5638);
        drawDashedVertical(graphics, width * 2 / 3, 0x407A5638);
        drawDashedHorizontal(graphics, height / 3, 0x407A5638);
        drawDashedHorizontal(graphics, height * 2 / 3, 0x407A5638);
        drawDashedVertical(graphics, width / 2, 0x70E5B85D);
        drawDashedHorizontal(graphics, height / 2, 0x70E5B85D);
    }

    private void drawDashedVertical(GuiGraphics graphics, int x, int color) {
        for (int y = 0; y < height; y += 8) {
            graphics.fill(x, y, x + 1, Math.min(y + 4, height), color);
        }
    }

    private void drawDashedHorizontal(GuiGraphics graphics, int y, int color) {
        for (int x = 0; x < width; x += 8) {
            graphics.fill(x, y, Math.min(x + 4, width), y + 1, color);
        }
    }

    private void renderActualPreview(GuiGraphics graphics, Config.HudElement element, HudBox box) {
        switch (element) {
            case MAIN -> StardewTimeHud.renderPreview(graphics, box.x, box.y, box.scale);
            case PLAYER_BARS -> StardewPlayerHud.renderPreview(graphics, box.x, box.y, box.scale);
            case NOTIFICATIONS -> StardewHudMessageManager.renderNotificationPreview(
                    graphics, box.x, box.y, box.scale);
            case WEAPON_SKILLS -> ModClientEvents.renderWeaponSkillPreview(
                    graphics, box.x, box.y, box.scale);
            case SKILL_XP -> SkillExperienceHud.renderPreview(graphics, box.x, box.y, box.scale);
            default -> {
            }
        }
    }

    private Config.HudElement elementAt(double mouseX, double mouseY) {
        for (int i = EDITABLE_ELEMENTS.length - 1; i >= 0; i--) {
            Config.HudElement element = EDITABLE_ELEMENTS[i];
            if (boxes.get(element).contains(mouseX, mouseY)) return element;
        }
        return null;
    }

    /** Billboard "today" frame around the selection; each resize handle is an option-highlight square. */
    private void drawSelectedFrame(GuiGraphics graphics, HudBox box) {
        int k = k(), pad = 2 * k;
        com.stardew.craft.client.gui.common.sdv.SdvMenuParts.today(graphics,
                box.x - pad, box.y - pad, box.width + pad * 2, box.height + pad * 2, k);
        int half = 3 * k;
        for (DragMode handle : DragMode.RESIZE_HANDLES) {
            Point point = handlePoint(box, handle);
            com.stardew.craft.client.gui.common.CommonGuiTextures.drawOptionHighlightBox(graphics,
                    point.x - half, point.y - half, half * 2, half * 2, k);
        }
    }

    private DragMode handleAt(HudBox box, double mouseX, double mouseY) {
        for (DragMode handle : DragMode.RESIZE_HANDLES) {
            Point point = handlePoint(box, handle);
            if (Math.abs(mouseX - point.x) <= HANDLE_HIT_SIZE
                    && Math.abs(mouseY - point.y) <= HANDLE_HIT_SIZE) return handle;
        }
        return DragMode.NONE;
    }

    private static Point handlePoint(HudBox box, DragMode mode) {
        int x = mode.left ? box.x : mode.right ? box.right() : box.centerX();
        int y = mode.top ? box.y : mode.bottom ? box.bottom() : box.centerY();
        return new Point(x, y);
    }

    /** Integer sprite scale: one original sprite pixel is four physical pixels, rounded to whole GUI pixels. */
    private int k() {
        double guiScale = minecraft == null ? 4 : minecraft.getWindow().getGuiScale();
        return Math.max(1, (int) Math.round(4.0 / guiScale));
    }

    private int buttonHeight() {
        int line = Math.max(com.stardew.craft.client.font.StardewFonts.lineHeight(captionFont()), com.stardew.craft.client.font.StardewFonts.lineHeight(buttonFont()));
        return Math.max(16 * k(), line + 6 * k());
    }

    /** Self-made toolbar in the original look: smallFont caption, OptionsButton dialogueFont label. */
    private static net.minecraft.client.gui.Font captionFont() {
        return com.stardew.craft.client.font.StardewFonts.small();
    }

    private static net.minecraft.client.gui.Font buttonFont() {
        return com.stardew.craft.client.font.StardewFonts.dialogue();
    }

    private Component toolbarText() {
        Component head = title.copy().append(": ");
        return selected == null ? head.copy().append(Component.translatable("stardewcraft.hud_editor.instructions"))
                : head.copy().append(Component.translatable("stardewcraft.hud_editor.element." + selected.configKey()));
    }

    /** True while the toolbar sits at the bottom edge because HUD groups occupy its top position. */
    private boolean toolbarAtBottom;

    /**
     * Menu texture box at the top centre (or bottom centre, see {@link #updateToolbarEdge}), holding the caption,
     * the reset button and the OK tile.
     */
    private Rect toolbar() {
        return toolbarAt(toolbarAtBottom);
    }

    private Rect toolbarAt(boolean bottom) {
        int k = k(), pad = 6 * k, gap = 4 * k;
        int controls = resetWidth() + gap + 16 * k;
        int maxText = Math.max(40, width - 24 - pad * 2 - gap - controls);
        int textW = Math.min(maxText, captionFont().width(toolbarText()));
        int w = pad * 2 + textW + gap + controls, h = buttonHeight() + pad * 2;
        return new Rect((width - w) / 2, bottom ? height - 4 * k - h : 4 * k, w, h);
    }

    /** Area of HUD groups (with their handle margin) under a toolbar position. */
    private long toolbarCover(boolean bottom) {
        Rect bar = toolbarAt(bottom);
        int margin = 6 * k();
        long area = 0;
        for (Config.HudElement element : EDITABLE_ELEMENTS) {
            HudBox box = boxes.get(element);
            if (box == null) continue;
            int x0 = Math.max(bar.x, box.x - margin), y0 = Math.max(bar.y, box.y - margin);
            int x1 = Math.min(bar.right(), box.right() + margin), y1 = Math.min(bar.bottom(), box.y + box.height + margin);
            if (x1 > x0 && y1 > y0) area += (long) (x1 - x0) * (y1 - y0);
        }
        return area;
    }

    /**
     * The toolbar would otherwise swallow clicks on any group dragged under it. It moves to the opposite edge
     * when a group (or its handles) reaches its current position and that edge is less covered, and only
     * returns once its home edge is clear, so it never flickers while a group is dragged along an edge.
     */
    private void updateToolbarEdge() {
        long here = toolbarCover(toolbarAtBottom);
        if (here == 0) {
            if (toolbarAtBottom && toolbarCover(false) == 0) toolbarAtBottom = false;
            return;
        }
        if (toolbarCover(!toolbarAtBottom) < here) toolbarAtBottom = !toolbarAtBottom;
    }

    private int resetWidth() {
        return buttonFont().width(resetButtonLabel()) + 12 * k();
    }

    private Rect resetButton() {
        Rect bar = toolbar();
        int k = k(), pad = 6 * k;
        return new Rect(bar.right() - pad - 16 * k - 4 * k - resetWidth(), bar.y + pad, resetWidth(), buttonHeight());
    }

    private Rect doneButton() {
        Rect bar = toolbar();
        int k = k(), pad = 6 * k;
        return new Rect(bar.right() - pad - 16 * k, bar.y + pad + (buttonHeight() - 16 * k) / 2, 16 * k, 16 * k);
    }

    private void drawToolbar(GuiGraphics graphics, int mouseX, int mouseY) {
        int k = k(), pad = 6 * k;
        Rect bar = toolbar();
        com.stardew.craft.client.gui.common.CommonGuiTextures.drawMenuTextureBox(graphics, bar.x, bar.y, bar.width, bar.height,
                k / 4.0F, false);
        Component caption = toolbarText();
        int textW = resetButton().x - 4 * k - (bar.x + pad);
        net.minecraft.client.gui.Font captionFont = captionFont();
        String shown = captionFont.width(caption) <= textW ? caption.getString()
                : captionFont.plainSubstrByWidth(caption.getString(), Math.max(0, textW - captionFont.width("..."))) + "...";
        int ty = bar.y + pad + (buttonHeight() - com.stardew.craft.client.font.StardewFonts.lineHeight(captionFont)) / 2 + 1;
        graphics.drawString(captionFont, shown, bar.x + pad - 1, ty + 1, 0xFFDD9454, false);
        graphics.drawString(captionFont, shown, bar.x + pad, ty, 0xFF56160C, false);
        Rect reset = resetButton();
        boolean hot = reset.contains(mouseX, mouseY);
        com.stardew.craft.client.gui.overnight.StardewGuiUtil.drawTextureBoxTint(graphics,
                com.stardew.craft.client.gui.overnight.StardewGuiUtil.CURSORS,
                com.stardew.craft.client.gui.overnight.StardewGuiUtil.CURSORS_WIDTH,
                com.stardew.craft.client.gui.overnight.StardewGuiUtil.CURSORS_HEIGHT,
                432, 439, 9, 9, reset.x, reset.y, reset.width, reset.height, k, false, 1, 1, 1, 1, 0);
        if (hot) com.stardew.craft.client.gui.common.CommonGuiTextures.drawOptionHighlightBox(graphics,
                reset.x + 2 * k, reset.y + 2 * k, reset.width - 4 * k, reset.height - 4 * k, k);
        Component label = resetButtonLabel();
        net.minecraft.client.gui.Font buttonFont = buttonFont();
        graphics.drawString(buttonFont, label, reset.centerX() - buttonFont.width(label) / 2,
                reset.y + (reset.height - com.stardew.craft.client.font.StardewFonts.lineHeight(buttonFont)) / 2, 0xFF56160C, false);
        Rect done = doneButton();
        boolean doneHot = done.contains(mouseX, mouseY);
        int grow = doneHot ? k : 0;
        // Cursors standard tile 46 (OK), slightly larger on hover like ClickableTextureComponent.
        graphics.blit(com.stardew.craft.client.gui.overnight.StardewGuiUtil.CURSORS, done.x - grow, done.y - grow,
                done.width + grow * 2, done.height + grow * 2, 46 * 64 % 704, 46 * 64 / 704 * 64, 64, 64,
                com.stardew.craft.client.gui.overnight.StardewGuiUtil.CURSORS_WIDTH,
                com.stardew.craft.client.gui.overnight.StardewGuiUtil.CURSORS_HEIGHT);
        if (doneHot) com.stardew.craft.client.gui.common.SdvTooltipRenderer.draw(graphics, font,
                Component.translatable("stardewcraft.hud_editor.done"), mouseX, mouseY, width, height,
                (float) minecraft.getWindow().getGuiScale(), minecraft.getLanguageManager().getSelected());
    }

    private Component resetButtonLabel() {
        return Component.translatable(selected == null
                ? "stardewcraft.hud_editor.reset_all"
                : "stardewcraft.hud_editor.reset_selected");
    }

    private void playUi(SoundEvent sound, float volume, float pitch) {
        if (minecraft != null) minecraft.getSoundManager().play(SimpleSoundInstance.forUI(sound, volume, pitch));
    }

    @Override
    public void onClose() {
        if (dragMode != DragMode.NONE) saveSelected();
        playUi(ModSounds.BIG_DESELECT.get(), 0.65F, 1.0F);
        if (minecraft != null) minecraft.setScreen(parent);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    private static final class HudBox {
        int x;
        int y;
        int width;
        int height;
        float scale;
        final int baseWidth;
        final int baseHeight;

        HudBox(int x, int y, int width, int height, float scale, int baseWidth, int baseHeight) {
            this.x = x;
            this.y = y;
            this.width = width;
            this.height = height;
            this.scale = scale;
            this.baseWidth = baseWidth;
            this.baseHeight = baseHeight;
        }

        HudBox copy() { return new HudBox(x, y, width, height, scale, baseWidth, baseHeight); }
        int right() { return x + width; }
        int bottom() { return y + height; }
        int centerX() { return x + width / 2; }
        int centerY() { return y + height / 2; }
        boolean contains(double px, double py) { return px >= x && px < right() && py >= y && py < bottom(); }
    }

    private enum DragMode {
        NONE(false, false, false, false),
        MOVE(false, false, false, false),
        TOP_LEFT(true, false, true, false),
        TOP(false, false, true, false),
        TOP_RIGHT(false, true, true, false),
        RIGHT(false, true, false, false),
        BOTTOM_RIGHT(false, true, false, true),
        BOTTOM(false, false, false, true),
        BOTTOM_LEFT(true, false, false, true),
        LEFT(true, false, false, false);

        static final DragMode[] RESIZE_HANDLES = {
                TOP_LEFT, TOP, TOP_RIGHT, RIGHT, BOTTOM_RIGHT, BOTTOM, BOTTOM_LEFT, LEFT
        };
        final boolean left;
        final boolean right;
        final boolean top;
        final boolean bottom;

        DragMode(boolean left, boolean right, boolean top, boolean bottom) {
            this.left = left;
            this.right = right;
            this.top = top;
            this.bottom = bottom;
        }

        boolean hasHorizontal() { return left || right; }
        boolean hasVertical() { return top || bottom; }
    }

    private record Point(int x, int y) {
    }

    private record Rect(int x, int y, int width, int height) {
        int right() { return x + width; }
        int bottom() { return y + height; }
        int centerX() { return x + width / 2; }
        boolean contains(double px, double py) { return px >= x && px < right() && py >= y && py < bottom(); }
    }
}
