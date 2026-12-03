package com.stardew.craft.client.gui;

import com.stardew.craft.StardewCraft;
import com.stardew.craft.client.deco.PaintbrushSelectionManager;
import com.stardew.craft.client.gui.common.CommonGuiTextures;
import com.stardew.craft.client.gui.common.GuiText;
import com.stardew.craft.client.gui.common.StardewGuiContentSize;
import com.stardew.craft.client.gui.common.sdv.SdvUi;
import com.stardew.craft.network.payload.ApplyDecorationStylePayload;
import com.stardew.craft.network.payload.OpenDecorationScreenPayload;
import com.stardew.craft.sound.ModSounds;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;
import com.stardew.craft.port.net.neoforged.neoforge.network.PacketDistributor;

import com.mojang.blaze3d.systems.RenderSystem;

import java.util.ArrayList;
import java.util.List;

/**
 * Wallpaper / flooring picker in the original ChooseFromIconsMenu idiom on the design canvas (1 unit = 1 source
 * pixel): 0.7 black fade, SpriteText scroll title, a grid of 16-unit icon backs from Cursors_1_6 (222,317) /
 * hovered (256,317) on a 17-unit pitch (iconSpacing 4 px), the red staminaRect frame around the current style
 * and the (272,317) lock tile for locked styles. Each icon is the original Wallpaper.drawInMenu container from
 * Cursors2 (39,31) / (55,31); the pattern inside is cropped at 1x instead of the source's 2x downscale so the
 * canvas keeps integer sprite scales. The grid and our extras (tiled preview, names, unlock hints, wallpaper
 * segment choice, region apply) sit in standard IClickableMenu texture boxes; scrolling uses the original
 * scroll arrows, runner and thumb.
 */
@SuppressWarnings("null")
public class DecorationSelectionScreen extends Screen implements StardewGuiContentSize, com.stardew.craft.port.PortScreen {

    private static final ResourceLocation CURSORS_1_6 = new ResourceLocation(StardewCraft.MODID, "textures/gui/cursors_1_6.png");
    private static final ResourceLocation CURSORS2 = new ResourceLocation(StardewCraft.MODID, "textures/gui/cursors2.png");
    private static final int C16_SIZE = 512;
    private static final int C2_W = 256, C2_H = 320;

    private static final int COLS = 10;
    private static final int VISIBLE_ROWS = 7;
    private static final int ICON = 16;
    private static final int PITCH = 17;
    private static final int PAD = 12;
    private static final int LEFT_W = 96;
    private static final int PREVIEW_H = 60;
    private static final int GAP = 10;
    private static final int GRID_W = COLS * PITCH - 1;
    private static final int GRID_H = VISIBLE_ROWS * PITCH - 1;
    private static final int ARROW_W = 11, ARROW_H = 12;
    private static final int PANEL_W = PAD + LEFT_W + GAP + GRID_W + 6 + ARROW_W + PAD;
    private static final int PANEL_H = PAD + 8 + GRID_H + 8 + PAD;
    private static final int TITLE_SPACE = SdvUi.SCROLL_HEIGHT + 4;
    private static final int SEGMENT_H = 26;
    private static final int BUTTON_H = 14;

    private final OpenDecorationScreenPayload payload;
    private final List<OpenDecorationScreenPayload.DecorationOption> options;
    private final boolean isWallpaper;

    private int scrollRow = 0;
    private int currentFocusIndex = -1;

    // Segment override for wallpaper blocks (-1 = auto, 0/1/2 = bottom/middle/top)
    private int selectedSegment;
    private static final String[] SEGMENT_KEYS = {
            "stardewcraft.ui.deco.segment.auto",
            "stardewcraft.ui.deco.segment.bottom",
            "stardewcraft.ui.deco.segment.middle",
            "stardewcraft.ui.deco.segment.top"
    };

    public DecorationSelectionScreen(OpenDecorationScreenPayload payload) {
        super(Component.translatable("stardewcraft.deco.screen.title"));
        this.payload = payload;
        this.options = new ArrayList<>(payload.options());
        this.isWallpaper = "WALLPAPER".equals(payload.decorationType());
        this.selectedSegment = payload.currentSegment();
    }

    @Override
    public int minimumCanvasWidth() {
        return Math.max(PANEL_W, segmentRowWidth(SdvUi.small())) + 16;
    }

    @Override
    public int minimumCanvasHeight() {
        return TITLE_SPACE + PANEL_H + (isWallpaper ? 4 + SEGMENT_H : 0) + 16;
    }

    @Override
    protected void init() {
        super.init();
        // ChooseFromIconsMenu measures and draws its texts with Game1.smallFont; native size, same font everywhere.
        font = SdvUi.small();
        currentFocusIndex = -1;
        for (int i = 0; i < options.size(); i++) {
            if (options.get(i).styleId().equals(payload.currentStyleId())) {
                currentFocusIndex = i;
                scrollRow = Math.max(0, (i / COLS) - VISIBLE_ROWS / 2);
                break;
            }
        }
        if (currentFocusIndex == -1 && !options.isEmpty()) {
            currentFocusIndex = 0;
        }
        capScroll();
    }

    // ---- geometry ----------------------------------------------------------------------------

    private int totalHeight() { return TITLE_SPACE + PANEL_H + (isWallpaper ? 4 + SEGMENT_H : 0); }
    private int panelX() { return (width - PANEL_W) / 2; }
    private int panelY() { return (height - totalHeight()) / 2 + TITLE_SPACE; }
    private int gridX() { return panelX() + PAD + LEFT_W + GAP; }
    private int gridY() { return panelY() + PAD + 8; }
    private int arrowX() { return gridX() + GRID_W + 6; }
    private int upArrowY() { return gridY(); }
    private int downArrowY() { return gridY() + GRID_H - ARROW_H; }
    private int segmentY() { return panelY() + PANEL_H + 4; }

    private int maxScroll() {
        int rows = options.isEmpty() ? 0 : (options.size() - 1) / COLS + 1;
        return Math.max(0, rows - VISIBLE_ROWS);
    }

    private void capScroll() {
        scrollRow = Mth.clamp(scrollRow, 0, maxScroll());
    }

    private int cellAt(double mouseX, double mouseY) {
        int gx = gridX(), gy = gridY();
        if (mouseX < gx || mouseY < gy) return -1;
        int c = (int) ((mouseX - gx) / PITCH), r = (int) ((mouseY - gy) / PITCH);
        if (c >= COLS || r >= VISIBLE_ROWS) return -1;
        if (mouseX - gx - c * PITCH >= ICON || mouseY - gy - r * PITCH >= ICON) return -1;
        int idx = (scrollRow + r) * COLS + c;
        return idx < options.size() ? idx : -1;
    }

    // ---- input -------------------------------------------------------------------------------

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollY) {
        double scrollX = 0.0D; // PORT(1.20.1): no horizontal scroll before 1.20.2
        if (scrollY == 0) return super.mouseScrolled(mouseX, mouseY, scrollY);
        int before = scrollRow;
        scrollRow += scrollY > 0 ? -1 : 1;
        capScroll();
        if (before != scrollRow) SdvUi.play(ModSounds.SHWIP.get());
        return true;
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button == 0) {
            if (isWallpaper) {
                int segResult = checkSegmentButtonClick(mouseX, mouseY);
                if (segResult != Integer.MIN_VALUE) {
                    selectedSegment = segResult;
                    SdvUi.play(ModSounds.SMALL_SELECT.get());
                    return true;
                }
            }
            if (maxScroll() > 0 && SdvUi.inside(mouseX, mouseY, arrowX(), upArrowY(), ARROW_W, ARROW_H)) {
                return mouseScrolled(mouseX, mouseY, 1);
            }
            if (maxScroll() > 0 && SdvUi.inside(mouseX, mouseY, arrowX(), downArrowY(), ARROW_W, ARROW_H)) {
                return mouseScrolled(mouseX, mouseY, -1);
            }
            int idx = cellAt(mouseX, mouseY);
            if (idx >= 0) {
                onConfirm(idx);
                return true;
            }
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    private void onConfirm(int index) {
        OpenDecorationScreenPayload.DecorationOption option = options.get(index);
        if (!option.unlocked()) {
            com.stardew.craft.client.hud.StardewHudMessageManager.showError(
                    Component.translatable(option.unlockHintKey()));
            return;
        }
        PacketDistributor.sendToServer(buildApplyPayload(option.styleId()));
        // Clear selection state after applying
        PaintbrushSelectionManager.get().clearSelection();
        onClose();
    }

    private ApplyDecorationStylePayload buildApplyPayload(String styleId) {
        PaintbrushSelectionManager mgr = PaintbrushSelectionManager.get();
        if (mgr.hasCompleteSelection() && mgr.getFirstPos() != null && mgr.getSecondPos() != null) {
            return ApplyDecorationStylePayload.region(
                payload.decorationType(), payload.targetPos(), styleId, isWallpaper ? selectedSegment : -1,
                mgr.getFirstPos(), mgr.getSecondPos()
            );
        }
        return new ApplyDecorationStylePayload(payload.decorationType(), payload.targetPos(), styleId,
            isWallpaper ? selectedSegment : -1);
    }

    // ---- drawing -----------------------------------------------------------------------------

    @Override
    public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        SdvUi.fade(g, width, height, 0.7F); // ChooseFromIconsMenu: fadeToBlackRect * 0.7
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        renderBackground(g, mouseX, mouseY, partialTick);
        int px = panelX();
        int py = panelY();
        CommonGuiTextures.drawTextureBox(g, px, py, PANEL_W, PANEL_H, 1.0F, true);
        SdvUi.scrollTitle(g, title, px + PANEL_W / 2, py - TITLE_SPACE + 3, PANEL_W);

        int hovered = cellAt(mouseX, mouseY);
        if (hovered >= 0) currentFocusIndex = hovered;
        if (currentFocusIndex >= 0 && currentFocusIndex < options.size()) {
            drawShowcase(g, px + PAD, py + PAD, currentFocusIndex);
        }

        int gx = gridX(), gy = gridY();
        for (int r = 0; r < VISIBLE_ROWS; r++) {
            for (int c = 0; c < COLS; c++) {
                int idx = (scrollRow + r) * COLS + c;
                if (idx >= options.size()) continue;
                OpenDecorationScreenPayload.DecorationOption option = options.get(idx);
                int cx = gx + c * PITCH;
                int cy = gy + r * PITCH;
                if (option.styleId().equals(payload.currentStyleId())) {
                    // ChooseFromIconsMenu: the selected icon sits on a red staminaRect inflated by one unit.
                    g.fill(cx - 1, cy - 1, cx + ICON + 1, cy + ICON + 1, 0xFFFF0000);
                }
                if (!option.unlocked()) {
                    g.blit(CURSORS_1_6, cx, cy, 272, 317, ICON, ICON, C16_SIZE, C16_SIZE);
                    continue;
                }
                g.blit(CURSORS_1_6, cx, cy, idx == hovered ? 256 : 222, 317, ICON, ICON, C16_SIZE, C16_SIZE);
                drawDecorationIcon(g, option, cx, cy);
            }
        }
        drawScrollBar(g);
        if (isWallpaper) drawSegmentButtons(g, mouseX, mouseY);

        if (hovered >= 0) {
            OpenDecorationScreenPayload.DecorationOption option = options.get(hovered);
            List<Component> lines = new ArrayList<>();
            lines.add(displayName(hovered));
            if (!option.unlocked()) lines.add(Component.translatable(option.unlockHintKey()));
            g.renderComponentTooltip(font, lines, mouseX, mouseY);
        }
    }

    /** Wallpapers and floors have no individual names; ShopMenu shows the item name, so we number it. */
    private Component displayName(int index) {
        return Component.translatable(isWallpaper ? "stardewcraft.catalogue.tab.wallpaper" : "stardewcraft.catalogue.tab.flooring")
                .append(" #" + (index + 1));
    }

    private void drawScrollBar(GuiGraphics g) {
        if (maxScroll() <= 0) return;
        int ax = arrowX();
        CommonGuiTextures.drawScrollArrowUp(g, ax, upArrowY(), 1.0F);
        CommonGuiTextures.drawScrollArrowDown(g, ax, downArrowY(), 1.0F);
        int runnerX = ax + 2;
        int runnerY = upArrowY() + ARROW_H + 2;
        int runnerH = downArrowY() - 2 - runnerY;
        CommonGuiTextures.drawScrollTrackBox(g, runnerX, runnerY, 6, runnerH, 1.0F);
        int thumbY = runnerY + (runnerH - 10) * scrollRow / maxScroll();
        CommonGuiTextures.drawScrollBarThumb(g, runnerX, thumbY, 1.0F);
    }

    private void drawShowcase(GuiGraphics g, int x, int y, int focusIdx) {
        OpenDecorationScreenPayload.DecorationOption option = options.get(focusIdx);
        boolean unlocked = option.unlocked();

        CommonGuiTextures.drawTextureBox(g, x, y, LEFT_W, PREVIEW_H, 1.0F, false);
        int ix = x + 4, iy = y + 4, iw = LEFT_W - 8, ih = PREVIEW_H - 8;
        if (unlocked) {
            drawTiledPreview(g, option, ix, iy, iw, ih, 1.0F);
        } else {
            drawTiledPreview(g, option, ix, iy, iw, ih, 0.4F);
            g.blit(CURSORS_1_6, x + (LEFT_W - ICON) / 2, y + (PREVIEW_H - ICON) / 2, 272, 317, ICON, ICON, C16_SIZE, C16_SIZE);
        }

        int textY = y + PREVIEW_H + 4;
        Component name = GuiText.ellipsize(font, displayName(focusIdx), LEFT_W);
        g.drawString(font, name, x + (LEFT_W - font.width(name)) / 2, textY, SdvUi.TEXT, false);
        textY += SdvUi.line(font) + 2;

        Component info = !unlocked ? Component.translatable(option.unlockHintKey())
                : option.styleId().equals(payload.currentStyleId()) ? Component.translatable("stardewcraft.ui.deco.currently_equipped")
                : null;
        if (info == null) return;
        int color = unlocked ? SdvUi.TEXT : 0xFFA01010;
        int maxLines = Math.max(1, (gridY() + GRID_H - textY) / SdvUi.line(font));
        List<FormattedCharSequence> lines = font.split(info, LEFT_W);
        for (int i = 0; i < Math.min(maxLines, lines.size()); i++) {
            FormattedCharSequence line = lines.get(i);
            g.drawString(font, line, x + (LEFT_W - font.width(line)) / 2, textY, color, false);
            textY += SdvUi.line(font);
        }
    }

    // ---- wallpaper segment buttons (our extra), drawn as OptionsButton boxes ----------------

    private static int buttonWidth(Font font, Component label) { return font.width(label) + 12; }

    private int segmentRowWidth(Font font) {
        if (!isWallpaper) return 0;
        int w = font.width(positionLabel()) + 6;
        for (String key : SEGMENT_KEYS) w += buttonWidth(font, Component.translatable(key)) + 3;
        return w - 3 + 16;
    }

    /** "Position: x, z" of the wallpapered wall block the segment buttons apply to. */
    private Component positionLabel() {
        var pos = payload.targetPos();
        return Component.translatable("stardewcraft.ui.deco.position", pos.getX(), pos.getZ());
    }

    private int segmentStartX() { return (width - segmentRowWidth(font)) / 2 + 8; }

    private void drawSegmentButtons(GuiGraphics g, int mouseX, int mouseY) {
        int rowW = segmentRowWidth(font);
        int boxX = (width - rowW) / 2;
        int y = segmentY();
        CommonGuiTextures.drawTextureBox(g, boxX, y, rowW, SEGMENT_H, 1.0F, true);
        Component label = positionLabel();
        int bx = segmentStartX();
        int by = y + (SEGMENT_H - BUTTON_H) / 2;
        g.drawString(font, label, bx, by + 3, SdvUi.TEXT, false);
        bx += font.width(label) + 6;
        for (int i = 0; i < SEGMENT_KEYS.length; i++) {
            Component text = Component.translatable(SEGMENT_KEYS[i]);
            int bw = buttonWidth(font, text);
            boolean active = selectedSegment == i - 1;
            boolean hover = SdvUi.inside(mouseX, mouseY, bx, by, bw, BUTTON_H);
            // OptionsButton: drawTextureBox(Cursors (432,439,9,9)); the chosen one keeps full opacity.
            SdvUi.textureBox(g, 432, 439, 9, bx, by, bw, BUTTON_H, false, active || hover ? 1.0F : 0.5F);
            int color = active ? SdvUi.TEXT : SdvUi.alpha(SdvUi.TEXT, 0.6F);
            g.drawString(font, text, bx + 6, by + 3, color, false);
            bx += bw + 3;
        }
    }

    /** Returns the segment value if a segment button was clicked, or Integer.MIN_VALUE if not. */
    private int checkSegmentButtonClick(double mouseX, double mouseY) {
        int bx = segmentStartX() + font.width(positionLabel()) + 6;
        int by = segmentY() + (SEGMENT_H - BUTTON_H) / 2;
        for (int i = 0; i < SEGMENT_KEYS.length; i++) {
            int bw = buttonWidth(font, Component.translatable(SEGMENT_KEYS[i]));
            if (SdvUi.inside(mouseX, mouseY, bx, by, bw, BUTTON_H)) return i - 1;
            bx += bw + 3;
        }
        return Integer.MIN_VALUE;
    }

    // ---- sprites -----------------------------------------------------------------------------

    private void drawTiledPreview(GuiGraphics graphics, OpenDecorationScreenPayload.DecorationOption option,
                                  int areaX, int areaY, int areaW, int areaH, float brightness) {
        ResourceLocation tex = new ResourceLocation(option.texture());
        RenderSystem.enableBlend();
        graphics.setColor(brightness, brightness, brightness, 1.0F);
        graphics.enableScissor(areaX, areaY, areaX + areaW, areaY + areaH);
        if (isWallpaper) {
            int idx = parseStyleIndex(option.styleId());
            int baseX = (idx % 16) * 16;
            int srcY = (idx / 16) * 48 + 8;
            int sampleH = 28;
            int sampleY = areaY + (areaH - sampleH) / 2;
            for (int px = 0; px < areaW; px += 16) {
                graphics.blit(tex, areaX + px, sampleY, baseX, srcY, 16, sampleH, option.texWidth(), option.texHeight());
            }
        } else {
            int idx = parseStyleIndex(option.styleId());
            int bx = (idx % 8) * 32;
            int by = option.styleId().startsWith("MoreFloors:") ? (idx / 8) * 32 : 336 + (idx / 8) * 32;
            for (int py = 0; py < areaH; py += 16) {
                int pz = (py / 16) % 2;
                for (int px = 0; px < areaW; px += 16) {
                    int px2 = (px / 16) % 2;
                    graphics.blit(tex, areaX + px, areaY + py, bx + px2 * 16, by + pz * 16, 16, 16,
                            option.texWidth(), option.texHeight());
                }
            }
        }
        graphics.disableScissor();
        graphics.setColor(1.0F, 1.0F, 1.0F, 1.0F);
    }

    private int parseStyleIndex(String styleId) {
        int split = styleId.indexOf(':');
        try {
            if (split >= 0 && split + 1 < styleId.length()) {
                return Integer.parseInt(styleId.substring(split + 1));
            }
            return Integer.parseInt(styleId);
        } catch (NumberFormatException ex) {
            return 0;
        }
    }

    /** Wallpaper.drawInMenu: Cursors2 container, then the pattern; here cropped at 1x to its window. */
    private void drawDecorationIcon(GuiGraphics graphics, OpenDecorationScreenPayload.DecorationOption option, int x, int y) {
        graphics.blit(CURSORS2, x, y, isWallpaper ? 39 : 55, 31, ICON, ICON, C2_W, C2_H);
        int innerW = isWallpaper ? 8 : 14;
        int innerH = isWallpaper ? 14 : 13;
        int innerX = x + (ICON - innerW) / 2;
        int innerY = y + 1;
        int srcX = option.sourceX() + Math.max(0, (option.sourceWidth() - innerW) / 2);
        int srcY = option.sourceY() + Math.max(0, (option.sourceHeight() - innerH) / 2);
        graphics.blit(new ResourceLocation(option.texture()), innerX, innerY, srcX, srcY,
                Math.min(innerW, option.sourceWidth()), Math.min(innerH, option.sourceHeight()),
                option.texWidth(), option.texHeight());
    }
}
