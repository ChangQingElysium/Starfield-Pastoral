package com.stardew.craft.client.gui.common;

import com.stardew.craft.block.utility.CushionBlock;
import com.stardew.craft.block.utility.CushionStyle;
import com.stardew.craft.block.utility.WoodenChestColorPalette;
import com.stardew.craft.client.gui.overnight.StardewGuiUtil;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

import java.util.ArrayList;
import java.util.List;

/**
 * Port of DiscreteColorPicker on the design canvas: a light-grey menu texture box, 7x7 swatches on
 * a 9-unit pitch inset by borderWidth / 2 (5 units), Cursors (295,503) for "no colour" and the
 * black (375,357,3,3) selection frame. Swatches map our WoodenChestColorPalette: "original"
 * (-1) first like source index 0, then palette colours in the original hue order (1..16, our
 * extra ink black 0, greys 17..20), so every colour our payload accepts stays selectable.
 */
@OnlyIn(Dist.CLIENT)
public final class SdvColorPicker {
    public static final int NONE = Integer.MIN_VALUE;
    public static final int HEIGHT = 17;
    private static final int INSET = 5;
    private static final int PITCH = 9;
    private static final int SWATCH = 7;
    /** Farmer.showChestColorPicker: remembered for the session, visible by default. */
    private static boolean shown = true;

    private final List<Integer> ids = new ArrayList<>();
    private final List<Component> labels = new ArrayList<>();

    private final int columns;
    private final CushionStyle cushion;

    public SdvColorPicker() { this(false); }

    public SdvColorPicker(boolean sofa) { this(sofa, null); }

    public SdvColorPicker(boolean sofa, CushionStyle cushion) {
        this.cushion = cushion;
        ids.add(-1);
        labels.add(Component.translatable("stardewcraft.color_wheel.original"));
        if (cushion != null) {
            // The reset swatch already restores this pattern’s first source colour.
            for (int i = 1; i < cushion.swatches.size(); i++) {
                ids.add(CushionBlock.ORIGINAL + i);
                labels.add(Component.translatable(cushion.swatches.get(i).label()));
            }
        }
        for (ChestColorWheel.Option option : ChestColorWheel.chestOptions()) {
            ids.add(option.id());
            labels.add(option.label());
        }
        if (sofa) {
            ids.add(WoodenChestColorPalette.SOFA_BROWN);
            labels.add(Component.translatable("color.minecraft.brown"));
        }
        columns = ids.size();
        if (sofa) {
            // The first button restores the original dark couch (red cushions). Then follow the swatches.
            int original = WoodenChestColorPalette.DARK_SOFA_OFFSET + com.stardew.craft.item.UpholsteredSeatItem.RED;
            ids.add(original);
            labels.add(Component.translatable("stardewcraft.color_wheel.dark_frame", labels.get(0)));
            for (int i = 1; i < columns; i++) {
                ids.add(WoodenChestColorPalette.DARK_SOFA_OFFSET + ids.get(i));
                labels.add(Component.translatable("stardewcraft.color_wheel.dark_frame", labels.get(i)));
            }
        }
    }

    public static boolean shown() { return shown; }
    public static void toggle() { shown = !shown; }

    public int count() { return ids.size(); }
    public int rowStep() { return count() > columns ? columns : 1; }
    public int width() { return columns * PITCH + INSET * 2; }
    public int height() { return count() > columns ? HEIGHT + PITCH : HEIGHT; }
    public int colorAt(int index) { return ids.get(index); }
    public Component label(int index) { return labels.get(index); }

    /** Swatch index under the mouse, or {@link #NONE}. */
    public int hovered(int x, int y, double mx, double my) {
        double dx = mx - x - INSET, dy = my - y - INSET;
        if (dx < 0 || dy < 0 || dx >= columns * PITCH || dy % PITCH >= SWATCH) return NONE;
        int index = (int) (dy / PITCH) * columns + (int) (dx / PITCH);
        return index < ids.size() ? index : NONE;
    }

    public void render(GuiGraphics g, int x, int y, int selectedColor) {
        CommonGuiTextures.drawMenuTextureBoxTint(g, x, y, width(), height(), .25F, true,
                211 / 255F, 211 / 255F, 211 / 255F, 1F);
        for (int i = 0; i < ids.size(); i++) {
            int sx = x + INSET + i % columns * PITCH, sy = y + INSET + i / columns * PITCH;
            int id = ids.get(i);
            if (i == columns) {
                g.fill(sx, sy, sx + SWATCH, sy + SWATCH, 0xFF000000 | WoodenChestColorPalette.DARK_SOFA_FRAME_RGB);
                SdvItemGrabArt.cursors(g, sx + 1, sy + 1, 295, 503, SWATCH - 2, SWATCH - 2);
            } else if (id < 0) {
                SdvItemGrabArt.cursors(g, sx, sy, 295, 503, SWATCH, SWATCH);
            } else {
                boolean framed = i >= columns;
                int color = framed ? id - WoodenChestColorPalette.DARK_SOFA_OFFSET : id;
                int rgb = color == WoodenChestColorPalette.SOFA_BROWN ? WoodenChestColorPalette.SOFA_BROWN_RGB : WoodenChestColorPalette.rgbAt(color);
                if (cushion != null && color > CushionBlock.ORIGINAL)
                    rgb = cushion.swatches.get(color - CushionBlock.ORIGINAL).rgb();
                if (framed) g.fill(sx, sy, sx + SWATCH, sy + SWATCH, 0xFF000000 | WoodenChestColorPalette.DARK_SOFA_FRAME_RGB);
                int edge = framed ? 1 : 0;
                g.fill(sx + edge, sy + edge, sx + SWATCH - edge, sy + SWATCH - edge, 0xFF000000 | rgb);
            }
            if (i != columns && (id == selectedColor || selectedColor < 0 && id < 0)) {
                StardewGuiUtil.drawTextureBoxTint(g, SdvItemGrabArt.CURSORS, SdvItemGrabArt.CURSORS_WIDTH,
                        SdvItemGrabArt.CURSORS_HEIGHT, 375, 357, 3, 3, sx - 1, sy - 1, 9, 9, 1F, false,
                        0F, 0F, 0F, 1F, 0);
            }
        }
    }
}
