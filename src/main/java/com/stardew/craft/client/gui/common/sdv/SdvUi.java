package com.stardew.craft.client.gui.common.sdv;

import com.mojang.blaze3d.systems.RenderSystem;
import com.stardew.craft.client.font.StardewFonts;
import com.stardew.craft.client.gui.common.CommonGuiTextures;
import com.stardew.craft.client.gui.overnight.StardewGuiUtil;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.util.FormattedCharSequence;

/**
 * Original Stardew menu primitives on the design canvas (1 unit = 1 source sprite pixel = 4 SDV screen pixels).
 * Sprites are sampled from the unmodified LooseSprites/Cursors sheet at integer scales only; text is drawn at
 * the font's native size, without pose scaling.
 */
public final class SdvUi {
    public static final ResourceLocation CURSORS = StardewGuiUtil.CURSORS;
    public static final int CURSORS_W = StardewGuiUtil.CURSORS_WIDTH, CURSORS_H = StardewGuiUtil.CURSORS_HEIGHT;
    /** Game1.textColor (34, 17, 34). */
    public static final int TEXT = 0xFF221122;
    /** Game1.textShadowDarkerColor (221, 148, 84). */
    public static final int TEXT_SHADOW = 0xFFDD9454;
    /** Color.Red, used by NumberSelectionMenu for an unaffordable price. */
    public static final int RED = 0xFFFF0000;
    /** Game1.textColor * 0.33f — OptionsElement.greyedOut. */
    public static final float GREYED = 0.33F;

    /** Cursors standard tile 46 (OK) and 47 (cancel): getSourceRectForStandardTileSheet(mouseCursors, n). */
    public static final int TILE_OK = 46, TILE_CANCEL = 47;

    private SdvUi() { }

    /** Draws a Cursors region at the SDV pixelZoom of 4, i.e. one unit per source pixel. */
    public static void cursors(GuiGraphics g, int x, int y, int u, int v, int w, int h) {
        cursors(g, x, y, u, v, w, h, 1.0F);
    }

    public static void cursors(GuiGraphics g, int x, int y, int u, int v, int w, int h, float alpha) {
        if (alpha <= 0) return;
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        g.setColor(1, 1, 1, alpha);
        g.blit(CURSORS, x, y, u, v, w, h, CURSORS_W, CURSORS_H);
        g.setColor(1, 1, 1, 1);
    }

    /** Cursors region tinted like an XNA Color multiply. */
    public static void cursorsTint(GuiGraphics g, int x, int y, int u, int v, int w, int h, int argb) {
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        g.setColor((argb >> 16 & 255) / 255F, (argb >> 8 & 255) / 255F, (argb & 255) / 255F, (argb >>> 24) / 255F);
        g.blit(CURSORS, x, y, u, v, w, h, CURSORS_W, CURSORS_H);
        g.setColor(1, 1, 1, 1);
    }

    /** A 64x64 standard-tile-sheet button drawn at its SDV scale of 1 (16x16 units). */
    public static void tile(GuiGraphics g, int x, int y, int index, float alpha) {
        int u = index * 64 % CURSORS_W, v = index * 64 / CURSORS_W * 64;
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        g.setColor(1, 1, 1, alpha);
        g.blit(CURSORS, x, y, 16, 16, u, v, 64, 64, CURSORS_W, CURSORS_H);
        g.setColor(1, 1, 1, 1);
    }

    /** IClickableMenu.drawTextureBox with a Cursors source at scale 4 (corner = source/3, one unit per pixel). */
    public static void textureBox(GuiGraphics g, int u, int v, int size, int x, int y, int w, int h,
                                  boolean shadow, float alpha) {
        StardewGuiUtil.drawTextureBox(g, CURSORS, CURSORS_W, CURSORS_H, u, v, size, size, x, y, w, h, 1.0F,
                shadow, alpha, 2);
    }

    /**
     * Game1.drawDialogueBox(x, y, w, h, speaker: false, drawOnlyBox: true) as menus see it: with no question
     * choices pending, addedTileHeightForQuestions is -1, so the frame actually starts 64 px (16 units) below y.
     */
    public static void dialogueBox(GuiGraphics g, int x, int y, int w, int h) {
        StardewGuiUtil.drawDialogueBoxFrame(g, x, y + 16, w, h - 16);
    }

    /** Game1.fadeToBlackRect at the given opacity. */
    public static void fade(GuiGraphics g, int w, int h, float alpha) {
        g.fill(0, 0, w, h, Math.round(alpha * 255) << 24);
    }

    public static Font dialogue() { return StardewFonts.dialogue(); }
    public static Font small() { return StardewFonts.small(); }
    public static int line(Font font) { return StardewFonts.lineHeight(font); }

    /**
     * First font whose native-size width fits {@code maxWidth}; the last candidate otherwise. Lets a control keep
     * the original dialogueFont and fall back to smallFont for long translations instead of fractional scaling.
     */
    public static Font fitting(Component text, int maxWidth, Font... candidates) {
        for (Font candidate : candidates) {
            if (candidate.width(text) <= maxWidth) return candidate;
        }
        return candidates[candidates.length - 1];
    }

    /** Utility.drawTextWithShadow with the default three-pass shadow, one unit down and left. */
    public static void shadowed(GuiGraphics g, Font font, Component text, int x, int y, int color) {
        shadowed(g, font, text.getVisualOrderText(), x, y, color, 1.0F);
    }

    public static void shadowed(GuiGraphics g, Font font, FormattedCharSequence text, int x, int y, int color,
                                float shadowIntensity) {
        int alpha = Math.round((color >>> 24) * shadowIntensity);
        int shadow = (alpha << 24) | (TEXT_SHADOW & 0xFFFFFF);
        g.drawString(font, text, x - 1, y + 1, shadow, false);
        g.drawString(font, text, x, y + 1, shadow, false);
        g.drawString(font, text, x, y, color, false);
    }

    public static int alpha(int argb, float alpha) {
        return (Math.round((argb >>> 24) * alpha) << 24) | (argb & 0xFFFFFF);
    }

    /** SpriteText.drawStringWithScrollCenteredAt: the gold scroll banner with the baked SpriteText sheet. */
    public static void scrollTitle(GuiGraphics g, Component title, int centerX, int y, int maxWidth) {
        Font font = Minecraft.getInstance().font;
        Component shown = com.stardew.craft.client.gui.common.GuiText.ellipsize(font,
                StardewFonts.bannerTitle(title), Math.max(1, maxWidth - 24));
        int width = font.width(shown);
        int textX = centerX - width / 2;
        CommonGuiTextures.drawScrollBanner(g, textX, y - 3, width, 1.0F);
        g.drawString(font, shown, textX, y, 0xFFFFFFFF, false);
    }

    /** Height of the scroll banner drawn by {@link #scrollTitle}. */
    public static final int SCROLL_HEIGHT = 18;

    public static boolean inside(double mx, double my, int x, int y, int w, int h) {
        return mx >= x && mx < x + w && my >= y && my < y + h;
    }

    public static void play(SoundEvent sound) {
        Minecraft mc = Minecraft.getInstance();
        if (mc != null && sound != null) mc.getSoundManager().play(SimpleSoundInstance.forUI(sound, 1.0F));
    }
}
