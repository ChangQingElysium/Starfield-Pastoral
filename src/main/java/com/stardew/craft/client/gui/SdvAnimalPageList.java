package com.stardew.craft.client.gui;

import com.stardew.craft.client.gui.common.CommonGuiTextures;
import com.stardew.craft.client.font.StardewFonts;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

import java.util.function.BiConsumer;

/** Row bounds are shared by painting, hover and the management screen's buttons. */
public final class SdvAnimalPageList {
    public static final int WIDTH = 292, ROW_H = 30, VISIBLE = 5, TOP = 10,
            HEIGHT = TOP * 2 + VISIBLE * ROW_H;
    private static final int NAME_X = 49, NAME_W = 114, HEARTS_X = 169, PET_X = 221, FOOD_X = 253;

    private SdvAnimalPageList() {}

    public record Row(BiConsumer<GuiGraphics, int[]> sprite, Component name, Component sub, int friendship,
                      int petStatus, boolean fed) {}

    public static Component petLabel(int status) {
        return SdvFarmMenuScreen.ui(switch (status) {
            case 2 -> "petted";
            case 1 -> "auto_petted";
            default -> "unpetted";
        });
    }

    public static int rowY(int by, int visibleIndex) {
        return by + TOP + visibleIndex * ROW_H;
    }

    public static void title(GuiGraphics g, Component title, int center, int y) {
        var font = SdvFarmArt.font();
        var shown = StardewFonts.bannerTitle(title);
        int width = font.width(shown);
        CommonGuiTextures.drawScrollBanner(g, center - width / 2, y, width, 1);
        g.drawString(font, shown, center - width / 2, y + 2, 0xFFFFFFFF, false);
    }

    public static void paintFrame(GuiGraphics g, int bx, int by, int shown) {
        int height = TOP * 2 + Math.max(1, shown) * ROW_H;
        // The bottom corner tiles contain a stray strip beyond the visible wooden rim.
        g.enableScissor(bx, by, bx + WIDTH, by + height - 4);
        try {
            SdvFarmArt.box(g, bx + 8, by + 8, WIDTH - 16, height - 16);
        } finally {
            g.disableScissor();
        }
        for (int i = 1; i < shown; i++) {
            int y = rowY(by, i);
            g.fill(bx + 12, y, bx + WIDTH - 12, y + 1, 0x48884A25);
        }
    }

    private static void line(GuiGraphics g, SdvFarmMenuScreen screen, Component value, int x, int y, int hitTop, int color) {
        Component shown = SdvFarmArt.ellipsize(value, NAME_W);
        g.drawString(SdvFarmArt.font(), shown, x, y, color, false);
        if (shown != value && screen.inside(x, hitTop, NAME_W, ROW_H / 2)) screen.setHover(value);
    }

    public static void paintRow(GuiGraphics g, SdvFarmMenuScreen screen, Row row, int bx, int ry, boolean selected) {
        int cy = ry + ROW_H / 2;
        if (selected) SdvFarmArt.highlight(g, bx + 8, ry + 1, WIDTH - 16, ROW_H - 1);
        row.sprite().accept(g, new int[] {bx + 11, cy - 14, 32, 28});
        int lh = SdvFarmArt.lineHeight();
        line(g, screen, row.name(), bx + NAME_X, cy - lh - 1, ry, SdvFarmArt.TEXT);
        line(g, screen, row.sub(), bx + NAME_X, cy + 1, cy, SdvFarmArt.MUTED);
        SdvFarmArt.hearts(g, bx + HEARTS_X, cy - 3, row.friendship());
        int pet = bx + PET_X, food = bx + FOOD_X;
        CommonGuiTextures.drawAnimalPagePetIcon(g, pet, cy - 5, 1, 1);
        CommonGuiTextures.drawAnimalPagePetStatus(g, pet + 14, cy - 4, row.petStatus(), 1, 1);
        if (screen.inside(pet - 3, ry, 30, ROW_H)) screen.setHover(petLabel(row.petStatus()));
        g.pose().pushPose();
        g.pose().translate(food - 1, cy - 6, 0);
        g.pose().scale(0.75F, 0.75F, 1);
        g.renderItem(new ItemStack(com.stardew.craft.item.ModItems.HAY.get()), 0, 0);
        g.pose().popPose();
        // Both care columns use the same empty / partially filled / complete indicators.
        CommonGuiTextures.drawAnimalPagePetStatus(g, food + 14, cy - 4, row.fed() ? 2 : 0, 1, 1);
        if (screen.inside(food - 3, ry, 30, ROW_H))
            screen.setHover(SdvFarmMenuScreen.ui(row.fed() ? "fed" : "hungry"));
    }

    /** AnimalPage scroll arrows / runner to the right of the frame. */
    public static int arrowsX(int bx) {
        return bx + WIDTH + 4;
    }

    /** Drag by the thumb centre, using exactly the track drawn below. */
    public static int runnerIndex(int by, double mouseY, int total) {
        int max = Math.max(0, total - VISIBLE);
        double fraction = (mouseY - runnerTop(by) - 5) / runnerTravel();
        return com.stardew.craft.port.PortJava.clamp((int) Math.round(fraction * max), 0, max);
    }

    public static int runnerTop(int by) {
        return by + 23;
    }

    private static int runnerTravel() {
        return downY(0) - 2 - runnerTop(0) - 10;
    }

    public static int thumbY(int by, int scroll, int total) {
        return runnerTop(by) + runnerTravel() * scroll / Math.max(1, total - VISIBLE);
    }

    public static void paintRunner(GuiGraphics g, int bx, int by, int scroll, int total) {
        if (total <= VISIBLE) return;
        int rx = arrowsX(bx) + 3, top = runnerTop(by), bottom = top + runnerTravel() + 10;
        CommonGuiTextures.drawScrollTrackBox(g, rx, top, 6, bottom - top, 1);
        CommonGuiTextures.drawScrollBarThumb(g, rx, thumbY(by, scroll, total), 1);
    }

    public static int upY(int by) {
        return by + 9;
    }

    public static int downY(int by) {
        return by + HEIGHT - 21;
    }
}
