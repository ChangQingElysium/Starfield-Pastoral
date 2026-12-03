package com.stardew.craft.client.gui;

import com.mojang.blaze3d.systems.RenderSystem;
import com.stardew.craft.client.gui.common.sdv.SdvMenuParts;
import com.stardew.craft.client.gui.common.sdv.SdvUi;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;

/**
 * Opening-flow art (farm creation, profile repair, farm join list) drawn with the original Stardew menu
 * pieces, the same ones CharacterCustomization / CoopMenu use: the Cursors menu box, LoadGameMenu slot
 * frames, OptionsButton frames, the textured TextBox, OptionsCheckbox and the scroll arrows. Every piece is
 * drawn at one unit per source pixel; callers keep their own layout and logic.
 */
final class FarmSetupArt {
    static final int INK = SdvMenuParts.TEXT;
    static final int MUTED = SdvMenuParts.MUTED;
    /** Text on the frame itself (title, status); the frame is now the light original menu box. */
    static final int LIGHT = SdvMenuParts.TEXT;
    static final int GOOD = SdvMenuParts.GREEN;
    static final int BAD = SdvMenuParts.RED;
    private static final ResourceLocation TEXT_BOX =
            ResourceLocation.fromNamespaceAndPath("stardewcraft", "textures/gui/textbox_frame.png");
    private FarmSetupArt() { }

    private static ResourceLocation texture(String name) {
        return ResourceLocation.fromNamespaceAndPath("stardewcraft", "textures/gui/farm_setup/" + name + ".png");
    }

    /** Original Cursors source for the small glyphs; {u, v, w, h}. Null keeps our own icon. */
    private static int[] cursorsGlyph(String name) {
        return switch (name) {
            case "check_on", "radio_on" -> new int[]{236, 425, 9, 9};
            case "check_off", "radio_off" -> new int[]{227, 425, 9, 9};
            case "arrow_left", "arrow_left_disabled" -> new int[]{352, 495, 12, 11};
            case "arrow_right", "arrow_right_disabled" -> new int[]{365, 495, 12, 11};
            case "dice" -> new int[]{381, 361, 10, 10};
            default -> null;
        };
    }

    static void sprite(GuiGraphics g, String name, int x, int y, int w, int h) {
        if (name.equals("sprout") || name.equals("fold")) return;          // stationery decoration retired
        int[] src = cursorsGlyph(name);
        if (src != null) {
            // Native size, centred in the slot the caller reserved: no fractional resampling.
            SdvUi.cursors(g, x + (w - src[2]) / 2, y + (h - src[3]) / 2, src[0], src[1], src[2], src[3],
                    name.endsWith("_disabled") ? 0.35F : 1.0F);
            return;
        }
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        g.blit(texture(name), x, y, 0, 0, w, h, w, h);
    }

    static void box(GuiGraphics g, String name, int x, int y, int w, int h, int border) {
        if (w < 4 || h < 4) return;
        switch (name) {
            case "folio" -> SdvUi.textureBox(g, 384, 373, 18, x, y, w, h, true, 1.0F);
            case "packet", "note", "plaque" -> SdvMenuParts.slot(g, x, y, w, h, false);
            case "packet_selected" -> SdvMenuParts.slot(g, x, y, w, h, true);
            case "button_hover" -> SdvMenuParts.button(g, x, y, w, h, true, true);
            default -> SdvMenuParts.button(g, x, y, w, h, true, false);   // button, tab
        }
    }

    /** The original menu box already carries its own paper; the old tiled canvas is gone. */
    static void tile(GuiGraphics g, String name, int x, int y, int w, int h, int size) { }

    static void paper(GuiGraphics g, int x, int y, int w, int h) {
        SdvMenuParts.slot(g, x, y, w, h, false);
    }

    /** Where the painted landscape used to sit: an original small partition across the band. */
    static void landscape(GuiGraphics g, int x, int y, int w) {
        SdvMenuParts.partition(g, x, y + 24 - 7, w);
    }

    /** LooseSprites/textBox, three-slice, as OptionsTextEntry draws it. */
    static void field(GuiGraphics g, int x, int y, int w, int h, boolean focus) {
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        g.blit(TEXT_BOX, x, y, 4, h, 0, 0, 16, 48, 192, 48);
        g.blit(TEXT_BOX, x + 4, y, Math.max(0, w - 8), h, 16, 0, 4, 48, 192, 48);
        g.blit(TEXT_BOX, x + w - 4, y, 4, h, 176, 0, 16, 48, 192, 48);
        if (focus) g.fill(x + 3, y + h - 3, x + w - 3, y + h - 2, 0x40000000);
    }

    static void panel(GuiGraphics g, FarmSetupLayout l, int titleWidth) {
        box(g, "folio", l.x(), l.y() + 6, l.width(), l.height() - 6, 6);
        box(g, "packet_selected", l.x() + 10, l.y(), Math.min(l.width() - 28, titleWidth + 28), 28, 4);
    }
}
