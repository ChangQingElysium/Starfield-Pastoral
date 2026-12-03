package com.stardew.craft.client.gui.common.sdv;

import com.mojang.blaze3d.systems.RenderSystem;
import com.stardew.craft.client.font.StardewFonts;
import com.stardew.craft.client.gui.common.CommonGuiTextures;
import com.stardew.craft.client.gui.overnight.StardewGuiUtil;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;

import java.util.List;

/**
 * Original list / scroll parts shared by the auction, race, farm and leaderboard screens:
 * the LoadGameMenu slot (Cursors 384,396,15,15, Color.Wheat when hovered), the menu-texture
 * hover box (IClickableMenu.drawHoverText) and the OptionsPage scroll bar (arrows 421,459 /
 * 421,472, runner 403,383 and thumb 435,463). All values are canvas units at scale 1.
 */
public final class SdvMenuParts {
    /** Game1.textColor as the farm menus draw it (86,22,12). */
    public static final int TEXT = 0xFF56160C, MUTED = 0xFF7C4A2C, RED = 0xFFC8231B, GREEN = 0xFF2E7D1E;

    private SdvMenuParts() { }

    /** LoadGameMenu / CoopMenu slot frame; {@code wheat} for the hovered or selected row. */
    public static void slot(GuiGraphics g, int x, int y, int w, int h, boolean wheat) {
        float r = wheat ? 245 / 255F : 1F, gr = wheat ? 222 / 255F : 1F, b = wheat ? 179 / 255F : 1F;
        StardewGuiUtil.drawTextureBoxTint(g, StardewGuiUtil.CURSORS, StardewGuiUtil.CURSORS_WIDTH,
                StardewGuiUtil.CURSORS_HEIGHT, 384, 396, 15, 15, x, y, w, h, 1, false, r, gr, b, 1, 0);
    }

    /**
     * Billboard calendar: today's day is framed with Cursors (379,357,3,3) tinted Color.Red. Used for the
     * chosen date / value / racer and the HUD editor selection.
     */
    public static void today(GuiGraphics g, int x, int y, int w, int h, float scale) {
        StardewGuiUtil.drawTextureBoxTint(g, StardewGuiUtil.CURSORS, StardewGuiUtil.CURSORS_WIDTH,
                StardewGuiUtil.CURSORS_HEIGHT, 379, 357, 3, 3, x, y, w, h, scale, false, 1, 0, 0, 1, 0);
    }

    /** IClickableMenu.drawHoverText with the menu texture, kept inside the canvas, text at scale 1. */
    public static void hoverText(GuiGraphics g, Font font, Component text, int mx, int my, int canvasW, int canvasH) {
        int lh = StardewFonts.lineHeight(font);
        List<FormattedCharSequence> lines = font.split(text, Math.max(40, Math.min(200, canvasW - 32)));
        int tw = 0;
        for (var line : lines) tw = Math.max(tw, font.width(line));
        int bw = tw + 16, bh = lines.size() * lh + 14;
        int bx = mx + 8 + bw <= canvasW - 2 ? mx + 8 : mx - bw - 4;
        bx = Math.max(2, Math.min(bx, canvasW - bw - 2));
        int by = Math.max(2, Math.min(my + 8, canvasH - bh - 2));
        g.pose().pushPose();
        g.pose().translate(0, 0, 400);
        StardewGuiUtil.drawTextureBox(g, bx, by, bw, bh);
        int ty = by + 7;
        for (var line : lines) {
            g.drawString(font, line, bx + 8, ty, TEXT, false);
            ty += lh;
        }
        g.pose().popPose();
    }

    /** Utility.drawTextWithShadow: shadow one unit down and left. */
    public static void text(GuiGraphics g, Font font, Component text, int x, int y, int color) {
        if (color == TEXT || color == MUTED) {
            g.drawString(font, text, x - 1, y + 1, SdvUi.TEXT_SHADOW, false);
            g.drawString(font, text, x - 1, y, SdvUi.TEXT_SHADOW, false);
            g.drawString(font, text, x, y + 1, SdvUi.TEXT_SHADOW, false);
        }
        g.drawString(font, text, x, y, color, false);
    }

    public static void text(GuiGraphics g, Font font, FormattedCharSequence text, int x, int y, int color) {
        if (color == TEXT || color == MUTED) {
            g.drawString(font, text, x - 1, y + 1, SdvUi.TEXT_SHADOW, false);
            g.drawString(font, text, x - 1, y, SdvUi.TEXT_SHADOW, false);
            g.drawString(font, text, x, y + 1, SdvUi.TEXT_SHADOW, false);
        }
        g.drawString(font, text, x, y, color, false);
    }

    /**
     * OptionsPage scroll column: up arrow at {@code top}, down arrow ending at {@code bottom}, runner and
     * thumb between them. Width 11; the runner is centred (x + 3).
     */
    public record ScrollBar(int x, int top, int bottom) {
        public static final int WIDTH = 11;
        public int upY() { return top; }
        public int downY() { return bottom - 12; }
        public int runnerY() { return top + 13; }
        public int runnerH() { return Math.max(10, downY() - 1 - runnerY()); }
        public int thumbY(int index, int max) {
            return max <= 0 ? runnerY() : runnerY() + (runnerH() - 10) * Math.max(0, Math.min(index, max)) / max;
        }
        public boolean onUp(double mx, double my) { return SdvUi.inside(mx, my, x, upY(), WIDTH, 12); }
        public boolean onDown(double mx, double my) { return SdvUi.inside(mx, my, x, downY(), WIDTH, 12); }
        public boolean onRunner(double mx, double my) { return SdvUi.inside(mx, my, x, runnerY(), WIDTH, runnerH()); }
        /** Scroll index for a thumb dragged to {@code my}. */
        public int indexAt(double my, int max) {
            if (max <= 0) return 0;
            double t = (my - runnerY() - 5) / Math.max(1, runnerH() - 10);
            return Math.max(0, Math.min(max, (int) Math.round(t * max)));
        }

        public void draw(GuiGraphics g, int index, int max) {
            SdvUi.cursors(g, x, upY(), 421, 459, 11, 12, index > 0 ? 1F : 0.5F);
            SdvUi.cursors(g, x, downY(), 421, 472, 11, 12, index < max ? 1F : 0.5F);
            SdvUi.textureBox(g, 403, 383, 6, x + 3, runnerY(), 6, runnerH(), false, 1F);
            SdvUi.cursors(g, x + 3, thumbY(index, max), 435, 463, 6, 10);
        }
    }

    /**
     * IClickableMenu.drawHorizontalPartition(small): MenuTiles tile 25 at its native 16 units; the line sits
     * on rows 7-8 of the tile, so pass {@code y} = line position - 7.
     */
    public static void partition(GuiGraphics g, int x, int y, int w) {
        StardewGuiUtil.drawHorizontalPartitionSmall(g, x, y, w, 1.0F);
    }

    /** OptionsButton frame (432,439,9,9); disabled is drawn at 0.7 tint like the farm menus. */
    public static void button(GuiGraphics g, int x, int y, int w, int h, boolean active, boolean hot) {
        float tint = active ? 1F : 0.7F;
        StardewGuiUtil.drawTextureBoxTint(g, StardewGuiUtil.CURSORS, StardewGuiUtil.CURSORS_WIDTH,
                StardewGuiUtil.CURSORS_HEIGHT, 432, 439, 9, 9, x, y, w, h, 1, false, tint, tint, tint, 1, 0);
        if (active && hot) CommonGuiTextures.drawOptionHighlightBox(g, x + 2, y + 2, w - 4, h - 4, 1);
    }

    public static void blend() {
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
    }
}
