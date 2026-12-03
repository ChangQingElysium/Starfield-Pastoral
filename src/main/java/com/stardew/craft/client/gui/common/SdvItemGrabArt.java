package com.stardew.craft.client.gui.common;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.math.Axis;
import com.stardew.craft.client.gui.GeodeMenuTextures;
import com.stardew.craft.client.gui.overnight.StardewGuiUtil;
import com.stardew.craft.menu.SdvItemGrabLayout;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;

import java.util.function.IntPredicate;

/**
 * Original ItemGrabMenu art at canvas units (1 unit = 1 source pixel). Every chest, reward,
 * drop-box, grange and gift screen draws through here so they share one look.
 * Source regions are the exact {@code Game1.mouseCursors} rectangles used by ItemGrabMenu.cs.
 */
@OnlyIn(Dist.CLIENT)
public final class SdvItemGrabArt {
    public static final ResourceLocation CURSORS = ResourceLocation.fromNamespaceAndPath("stardewcraft", "textures/gui/cursors.png");
    public static final int CURSORS_WIDTH = 704;
    public static final int CURSORS_HEIGHT = 2256;
    public static final int SLOT_TILE = 10;

    /** ItemGrabMenu.source: which icon rides on the upper receive arrow (source_none draws none). */
    public enum Source {
        NONE(-1), CHEST(127), GIFT(127), FISHING_CHEST(137), OVERFLOW(147);
        final int iconU;
        Source(int iconU) { this.iconU = iconU; }
    }

    /** ClickableTextureComponents on the right rail of ItemGrabMenu. */
    public enum SideButton {
        ORGANIZE(162, 440, 16, 16), FILL_STACKS(103, 469, 16, 16), COLOR_TOGGLE(119, 469, 16, 16),
        JUNIMO_NOTE(331, 374, 15, 14);
        public final int u, v, width, height;
        SideButton(int u, int v, int width, int height) { this.u = u; this.v = v; this.width = width; this.height = height; }
    }

    private SdvItemGrabArt() {}

    public static void cursors(GuiGraphics g, int x, int y, int u, int v, int width, int height) {
        g.blit(CURSORS, x, y, u, v, width, height, CURSORS_WIDTH, CURSORS_HEIGHT);
    }

    /** Upper (container) and lower (player inventory) dialogue boxes, as drawn by Game1.drawDialogueBox. */
    public static void drawFrames(GuiGraphics g, int x, int y, SdvItemGrabLayout layout) {
        drawInventoryFrame(g, x, y, layout);
        if (layout.hasContainer()) {
            StardewGuiUtil.drawDialogueBoxFrame(g, x + layout.boxX(), y + layout.boxY(), layout.boxWidth(), layout.boxHeight());
        }
    }

    public static void drawInventoryFrame(GuiGraphics g, int x, int y, SdvItemGrabLayout layout) {
        StardewGuiUtil.drawDialogueBoxFrame(g, x + layout.inventoryBoxX(), y + layout.inventoryBoxY(),
                SdvItemGrabLayout.MENU_WIDTH, SdvItemGrabLayout.INVENTORY_BOX_HEIGHT);
    }

    public static void drawTile(GuiGraphics g, int x, int y) {
        CommonGuiTextures.drawMenuTile(g, x, y, SdvItemGrabLayout.SLOT, SdvItemGrabLayout.SLOT, SLOT_TILE);
    }

    /** InventoryMenu draws menu tile 10 for every cell of the container capacity. */
    public static void drawContainerTiles(GuiGraphics g, int x, int y, SdvItemGrabLayout layout, IntPredicate drawsCell) {
        if (!layout.hasContainer()) return;
        for (int cell = 0; cell < layout.cells(); cell++) {
            if (drawsCell.test(cell)) drawTile(g, x + layout.cellIndexX(cell), y + layout.cellIndexY(cell));
        }
    }

    public static void drawInventoryTiles(GuiGraphics g, int x, int y, SdvItemGrabLayout layout) {
        drawInventoryTiles(g, x, y, layout, null);
    }

    /** Same backpack geometry and tile size, with an optional menu-specific 16px slot sprite. */
    public static void drawInventoryTiles(GuiGraphics g, int x, int y, SdvItemGrabLayout layout,
                                          @javax.annotation.Nullable ResourceLocation slotTexture) {
        for (int i = 0; i < 36; i++) {
            int sx = x + layout.playerSlotX(i);
            int sy = y + layout.playerSlotY(i);
            if (slotTexture == null) drawTile(g, sx, sy);
            else g.blit(slotTexture, sx, sy, 0, 0, 16, 16, 16, 16);
        }
    }

    /**
     * showReceivingMenu arrows. The lower arrow (Cursors 16,368 + 21,368 rotated 270 degrees and the
     * backpack 4,372) always sits left of the player box; the upper one carries the source icon.
     */
    public static void drawReceiveArrows(GuiGraphics g, int x, int y, SdvItemGrabLayout layout, Source source) {
        int ax = x + layout.inventoryBoxX() - 11;
        int ay = y + layout.inventoryBoxY() + 49;
        drawArrow(g, ax, ay);
        cursors(g, ax + 6, ay - 15, 4, 372, 8, 11);
        if (source != Source.NONE && layout.hasContainer()) {
            int ux = x + layout.gridX() - 25;
            int uy = y + layout.gridY() + 21;
            drawArrow(g, ux, uy);
            cursors(g, ux + 5, uy - 15, source.iconU, 412, 10, 11);
        }
    }

    /** Two arrow halves at (x, y) and (x, y - 8), rotated like SpriteBatch rotation 4.712389 rad. */
    private static void drawArrow(GuiGraphics g, int x, int y) {
        g.pose().pushPose();
        g.pose().translate(x, y, 0);
        g.pose().mulPose(Axis.ZP.rotationDegrees(-90));
        cursors(g, 0, 0, 16, 368, 12, 16);
        cursors(g, 8, 0, 21, 368, 11, 16);
        g.pose().popPose();
    }

    public static void drawSideButton(GuiGraphics g, SideButton button, int x, int y) {
        cursors(g, x, y, button.u, button.v, button.width, button.height);
    }

    /** MenuWithInventory.okButton: Cursors standard tile 46 drawn at 1x (64px = 16 units). */
    public static void drawOk(GuiGraphics g, int x, int y) {
        GeodeMenuTextures.drawOkButton(g, x, y, (float) (1 / StardewGuiViewport.REFERENCE_SCALE));
    }

    /**
     * InventoryMenu draws non-highlighted items at 25% opacity. ItemStack rendering has no alpha, so
     * the slot tile is laid over the icon at 75% instead, giving the same faded result.
     */
    public static void fadeItem(GuiGraphics g, int x, int y) {
        g.pose().pushPose();
        g.pose().translate(0, 0, 250);
        RenderSystem.enableBlend();
        g.setColor(1F, 1F, 1F, .75F);
        drawTile(g, x, y);
        g.setColor(1F, 1F, 1F, 1F);
        g.pose().popPose();
    }

    public static boolean inside(double mx, double my, int x, int y, int width, int height) {
        return mx >= x && mx < x + width && my >= y && my < y + height;
    }
}
