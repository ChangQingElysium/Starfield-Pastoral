package com.stardew.craft.client.gui;

import com.stardew.craft.client.gui.common.CommonGuiTextures;
import com.stardew.craft.client.gui.overnight.StardewGuiUtil;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

import java.util.function.BiConsumer;

/**
 * AnimalPage list: dialogue-box frame, 28-unit rows separated by small horizontal partitions,
 * two vertical partitions (name | hearts | care), and the page's scroll arrows and runner.
 * The name column is wider than the original and carries a second, muted line (home / bowl).
 */
public final class SdvAnimalPageList {
    public static final int WIDTH = 264, ROW_H = 28, VISIBLE = 5, TOP = 14,
            HEIGHT = TOP + VISIBLE * ROW_H + 14, NAME_X = 48, NAME_W = 92, SPLIT1 = 144, HEARTS_X = 152,
            SPLIT2 = 198, CARE_X = 206;

    private SdvAnimalPageList() {}

    public record Row(BiConsumer<GuiGraphics, int[]> sprite, Component name, Component sub, int friendship,
                      boolean petted, Boolean fed) {}

    public static int rowY(int by, int visibleIndex) {
        return by + TOP + visibleIndex * ROW_H;
    }

    public static void paintFrame(GuiGraphics g, int bx, int by, int shown) {
        SdvFarmArt.dialogueBox(g, bx, by, WIDTH, HEIGHT);
        for (int i = 1; i < Math.max(1, shown); i++)
            StardewGuiUtil.drawHorizontalPartitionSmall(g, bx, rowY(by, i) - 8, WIDTH, 0.25F);
        if (shown > 0) {
            int end = rowY(by, shown);
            StardewGuiUtil.drawVerticalPartitionSmallSpan(g, bx + SPLIT1 - 8, by + 8, end, 0.25F);
            StardewGuiUtil.drawVerticalPartitionSmallSpan(g, bx + SPLIT2 - 8, by + 8, end, 0.25F);
        }
    }

    public static void paintRow(GuiGraphics g, SdvFarmMenuScreen screen, Row row, int bx, int ry, boolean selected) {
        if (selected) SdvFarmArt.highlight(g, bx + 8, ry, WIDTH - 16, ROW_H - 4);
        row.sprite().accept(g, new int[] {bx + 10, ry - 2, 34, 28});
        SdvFarmArt.text(g, SdvFarmArt.ellipsize(row.name(), NAME_W), bx + NAME_X, ry + 3, SdvFarmArt.TEXT);
        if (row.sub() != null)
            g.drawString(SdvFarmArt.font(), SdvFarmArt.ellipsize(row.sub(), NAME_W), bx + NAME_X, ry + 13, SdvFarmArt.MUTED, false);
        SdvFarmArt.hearts(g, bx + HEARTS_X, ry + 9, row.friendship());
        CommonGuiTextures.drawAnimalPagePetIcon(g, bx + CARE_X, ry + 2, 1, 0.8F);
        CommonGuiTextures.drawAnimalPagePetStatus(g, bx + CARE_X + 1, ry + 13, row.petted() ? 2 : 0, 1, 0.8F);
        if (row.fed() != null) {
            g.renderItem(new ItemStack(com.stardew.craft.item.ModItems.HAY.get()), bx + CARE_X + 16, ry + 1);
            (row.fed() ? SdvFarmArt.CHECKBOX_ON : SdvFarmArt.CHECKBOX_OFF).draw(g, bx + CARE_X + 36, ry + 5);
        }
    }

    /** AnimalPage scroll arrows / runner to the right of the frame. */
    public static int arrowsX(int bx) {
        return bx + WIDTH + 4;
    }

    public static void paintRunner(GuiGraphics g, int bx, int by, int scroll, int total) {
        if (total <= VISIBLE) return;
        int rx = arrowsX(bx) + 3, top = by + 14 + 14, bottom = by + HEIGHT - 14 - 2;
        CommonGuiTextures.drawScrollTrackBox(g, rx, top, 6, bottom - top, 1);
        int max = total - VISIBLE, thumbY = top + (bottom - top - 10) * scroll / Math.max(1, max);
        CommonGuiTextures.drawScrollBarThumb(g, rx, thumbY, 1);
    }

    public static int upY(int by) {
        return by + 14;
    }

    public static int downY(int by) {
        return by + HEIGHT - 14;
    }
}
