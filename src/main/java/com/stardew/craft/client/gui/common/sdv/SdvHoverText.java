package com.stardew.craft.client.gui.common.sdv;

import com.mojang.blaze3d.systems.RenderSystem;
import com.stardew.craft.client.gui.common.CommonGuiTextures;
import com.stardew.craft.client.gui.overnight.StardewGuiUtil;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import net.minecraft.network.chat.TextColor;
import net.minecraft.util.FormattedCharSequence;

import java.util.List;

/**
 * Pieces of IClickableMenu.drawHoverText on the art-pixel grid (1 unit = 1 source pixel = 4 SDV screen px).
 * Everything is sampled from the original MenuTiles / Cursors sheets at integer scale; text is drawn with the
 * authored Stardew fonts at native size and Game1.textColor / Game1.textShadowColor.
 */
public final class SdvHoverText {
    /** Game1.textColor (34, 17, 34). */
    public static final int TEXT = 0xFF221122;
    /** Game1.textShadowColor (206, 156, 95). */
    public static final int SHADOW = 0xFFCE9C5F;
    /** drawHoverText: padding 16 px, text inset 16 + 4 px. */
    public static final int PAD = 4, TEXT_TOP = 5;
    /** drawTextureBox shadow offset (-8, +8) px. */
    public static final int BOX_SHADOW = 2;

    private SdvHoverText() { }

    /** IClickableMenu.drawTextureBox(menuTexture, (0, 256, 60, 60)) at box scale 1. */
    public static void box(GuiGraphics g, int x, int y, int w, int h, boolean shadow, float alpha) {
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        CommonGuiTextures.drawMenuTextureBox(g, x, y, w, h, 0.25F, shadow, alpha, BOX_SHADOW);
    }

    /** The title divider: menuTexture (44, 300, 4, 4) stretched to (width - 24) x 4 px. */
    public static void divider(GuiGraphics g, int x, int y, int w, float alpha) {
        if (w <= 0) return;
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        g.setColor(1, 1, 1, alpha);
        g.blit(StardewGuiUtil.MENU_TILES, x, y, w, 1, 44, 300, 4, 4,
                StardewGuiUtil.MENU_TILES_WIDTH, StardewGuiUtil.MENU_TILES_HEIGHT);
        g.setColor(1, 1, 1, 1);
    }

    /** A standard 64x64 MenuTiles tile (10 = slot, 36 = bait, 37 = tackle) at its 16-unit art size. */
    public static void menuTile(GuiGraphics g, int x, int y, int index, float alpha) {
        int u = index * 64 % StardewGuiUtil.MENU_TILES_WIDTH, v = index * 64 / StardewGuiUtil.MENU_TILES_WIDTH * 64;
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        g.setColor(1, 1, 1, alpha);
        g.blit(StardewGuiUtil.MENU_TILES, x, y, 16, 16, u, v, 64, 64,
                StardewGuiUtil.MENU_TILES_WIDTH, StardewGuiUtil.MENU_TILES_HEIGHT);
        g.setColor(1, 1, 1, 1);
    }

    /** drawHoverText body text: three textShadowColor passes then textColor * 0.9. */
    public static void text(GuiGraphics g, Font font, FormattedCharSequence line, int x, int y, float alpha) {
        text(g, font, line, x, y, SdvUi.alpha(TEXT, 0.9F * alpha), alpha);
    }

    public static void text(GuiGraphics g, Font font, FormattedCharSequence line, int x, int y, int color, float alpha) {
        inked(g, font, paper(line), x, y, color, alpha);
    }

    /** Like {@link #text} for a sequence whose inks are already chosen for the paper box. */
    public static void inked(GuiGraphics g, Font font, FormattedCharSequence line, int x, int y, int color, float alpha) {
        FormattedCharSequence shadow = solid(line, SdvUi.alpha(SHADOW, alpha));
        int shadowColor = SdvUi.alpha(SHADOW, alpha);
        g.drawString(font, shadow, x + 1, y + 1, shadowColor, false);
        g.drawString(font, shadow, x, y + 1, shadowColor, false);
        g.drawString(font, shadow, x + 1, y, shadowColor, false);
        g.drawString(font, keepIconInk(line), x, y, color, false);
    }

    /** Bold title: dialogueFont with (+2,+2) and (0,+2) px textShadowColor passes. */
    public static void title(GuiGraphics g, Font font, FormattedCharSequence line, int x, int y, float alpha) {
        FormattedCharSequence shadow = solid(line, SdvUi.alpha(SHADOW, alpha));
        int shadowColor = SdvUi.alpha(SHADOW, alpha);
        g.drawString(font, shadow, x + 1, y + 1, shadowColor, false);
        g.drawString(font, shadow, x, y + 1, shadowColor, false);
        g.drawString(font, keepIconInk(paper(line)), x, y, SdvUi.alpha(TEXT, alpha), false);
    }

    public static int width(Font font, List<FormattedCharSequence> lines) {
        int w = 0;
        for (FormattedCharSequence line : lines) w = Math.max(w, font.width(line));
        return w;
    }

    /** Every glyph in one colour, keeping fonts (icon glyphs) but not their bold weight. */
    public static FormattedCharSequence solid(FormattedCharSequence line, int argb) {
        TextColor color = TextColor.fromRgb(argb & 0xFFFFFF);
        return sink -> line.accept((index, style, codePoint) ->
                sink.accept(index, style.withColor(color).withBold(false), codePoint));
    }

    /** Recolours text authored for Minecraft's dark tooltip so it reads on the SDV paper box. */
    public static FormattedCharSequence paper(FormattedCharSequence line) {
        return sink -> line.accept((index, style, codePoint) -> sink.accept(index, paper(style), codePoint));
    }

    /** Sprite glyphs (weapon, quality, emote icons) keep their painted colours; only their shadow is inked. */
    public static FormattedCharSequence keepIconInk(FormattedCharSequence line) {
        return sink -> line.accept((index, style, codePoint) ->
                sink.accept(index, isIcon(style) ? style.withColor(ICON_INK) : style, codePoint));
    }

    private static final TextColor ICON_INK = TextColor.fromRgb(0xFFFFFF);

    private static boolean isIcon(Style style) {
        var font = style.getFont();
        return font.getNamespace().equals("stardewcraft") && font.getPath().endsWith("_icons");
    }

    public static Style paper(Style style) {
        if (isIcon(style)) return style.withBold(false).withColor(ICON_INK);
        Style out = style.withBold(false);
        TextColor color = style.getColor();
        return color == null ? out : out.withColor(TextColor.fromRgb(paperRgb(color.getValue())));
    }

    /**
     * Maps the sixteen chat colours to readable inks on the paper box (Object.GetCategoryColor family where one
     * exists) and darkens any other light colour while keeping its hue.
     */
    public static int paperRgb(int rgb) {
        rgb &= 0xFFFFFF;
        for (ChatFormatting format : ChatFormatting.values()) {
            Integer value = format.getColor();
            if (value == null || value != rgb) continue;
            return switch (format) {
                case BLACK, WHITE, GRAY -> TEXT & 0xFFFFFF;
                case DARK_GRAY -> 0x696969;      // Color.DimGray
                case DARK_BLUE -> 0x00008B;      // Color.DarkBlue
                case DARK_GREEN -> 0x0A8232;     // (10, 130, 50)
                case DARK_AQUA -> 0x406672;      // (64, 102, 114)
                case DARK_RED -> 0x8B0000;       // Color.DarkRed
                case DARK_PURPLE -> 0x6E005A;    // (110, 0, 90)
                case GOLD -> 0xB04400;
                case BLUE -> 0x2B2BC8;
                case GREEN -> 0x008000;          // Color.Green
                case AQUA -> 0x008B8B;           // Color.DarkCyan
                case RED -> 0xD00000;
                case LIGHT_PURPLE -> 0x9A148C;
                case YELLOW -> 0x8A6200;
                default -> rgb;
            };
        }
        float r = (rgb >> 16 & 255) / 255F, gr = (rgb >> 8 & 255) / 255F, b = (rgb & 255) / 255F;
        float max = Math.max(r, Math.max(gr, b)), min = Math.min(r, Math.min(gr, b));
        float light = (max + min) / 2;
        if (light <= 0.40F) return rgb;
        float delta = max - min;
        if (delta < 0.08F) return TEXT & 0xFFFFFF;
        float sat = delta / (1 - Math.abs(2 * light - 1));
        float hue;
        if (max == r) hue = ((gr - b) / delta % 6 + 6) % 6;
        else if (max == gr) hue = (b - r) / delta + 2;
        else hue = (r - gr) / delta + 4;
        // Same hue, darkened until it reads on the paper box (yellows need a lower HSL lightness than blues).
        int ink = hsl(hue * 60, Math.min(1, sat), 0.34F);
        for (float l = 0.32F; luminance(ink) > 0.26F && l > 0.08F; l -= 0.02F) ink = hsl(hue * 60, Math.min(1, sat), l);
        return ink;
    }

    private static float luminance(int rgb) {
        return (0.2126F * (rgb >> 16 & 255) + 0.7152F * (rgb >> 8 & 255) + 0.0722F * (rgb & 255)) / 255F;
    }

    private static int hsl(float hue, float sat, float light) {
        float c = (1 - Math.abs(2 * light - 1)) * sat;
        float x = c * (1 - Math.abs(hue / 60 % 2 - 1));
        float m = light - c / 2;
        float r, g, b;
        if (hue < 60) { r = c; g = x; b = 0; }
        else if (hue < 120) { r = x; g = c; b = 0; }
        else if (hue < 180) { r = 0; g = c; b = x; }
        else if (hue < 240) { r = 0; g = x; b = c; }
        else if (hue < 300) { r = x; g = 0; b = c; }
        else { r = c; g = 0; b = x; }
        return Math.round((r + m) * 255) << 16 | Math.round((g + m) * 255) << 8 | Math.round((b + m) * 255);
    }

    /** Rebuilds a styled component from a visual-order sequence so it can be re-wrapped with another font. */
    public static Component component(FormattedCharSequence line) {
        MutableComponent out = Component.empty();
        StringBuilder run = new StringBuilder();
        Style[] current = {null};
        line.accept((index, style, codePoint) -> {
            if (current[0] != null && !style.equals(current[0])) {
                out.append(Component.literal(run.toString()).withStyle(current[0]));
                run.setLength(0);
            }
            current[0] = style;
            run.appendCodePoint(codePoint);
            return true;
        });
        if (current[0] != null && !run.isEmpty()) out.append(Component.literal(run.toString()).withStyle(current[0]));
        return out;
    }

    /** Drops the first {@code count} code points (e.g. a "Type: " prefix) from a sequence. */
    public static FormattedCharSequence skip(FormattedCharSequence line, int count) {
        return sink -> {
            int[] seen = {0};
            return line.accept((index, style, codePoint) -> seen[0]++ < count || sink.accept(index, style, codePoint));
        };
    }

    public static String plain(FormattedCharSequence line) {
        StringBuilder out = new StringBuilder();
        line.accept((index, style, codePoint) -> {
            out.appendCodePoint(codePoint);
            return true;
        });
        return out.toString();
    }
}
