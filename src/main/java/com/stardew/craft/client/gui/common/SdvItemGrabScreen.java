package com.stardew.craft.client.gui.common;

import com.stardew.craft.menu.SdvItemGrabLayout;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.renderer.Rect2i;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

import java.util.ArrayList;
import java.util.List;

/**
 * Container screen drawn as the original ItemGrabMenu family on the design canvas.
 * Subclasses only describe which container slots exist and which original controls are present;
 * server menus, slot semantics and payloads stay untouched. Slot hit targets are moved client-side
 * onto the 16-unit tiles (Slot.x/y are mutable through the access transformer / widener).
 */
@OnlyIn(Dist.CLIENT)
public abstract class SdvItemGrabScreen<T extends AbstractContainerMenu> extends AbstractContainerScreen<T>
        implements com.stardew.craft.port.PortContainerScreen, StardewGuiContentSize {
    protected final TrashCanWidget.Controller trashCan = new TrashCanWidget.Controller();
    protected SdvItemGrabLayout layout;

    protected SdvItemGrabScreen(T menu, Inventory inventory, Component title, SdvItemGrabLayout layout) {
        super(menu, inventory, title);
        setLayout(layout);
    }

    protected final void setLayout(SdvItemGrabLayout layout) {
        this.layout = layout;
        this.imageWidth = layout.width();
        this.imageHeight = layout.height();
    }

    public SdvItemGrabLayout layout() { return layout; }

    /** Number of container slots at the start of {@code menu.slots}; the next 36 are the player's. */
    protected abstract int containerSlots();
    /** Grid cell for a container slot (default: one cell per slot, row-major). */
    protected int containerCell(int index) { return index; }
    /** Whether a grid cell draws its slot tile. */
    protected boolean drawsCell(int cell) { return true; }
    protected boolean hasTrash() { return true; }
    protected boolean hasOk() { return true; }
    /** null hides both receive arrows (showReceivingMenu = false). */
    protected SdvItemGrabArt.Source receiveSource() { return SdvItemGrabArt.Source.NONE; }
    /** Extra units needed above the image (colour picker, shipping holder). */
    protected int topOverflow() { return 0; }
    /** Rightmost local x of the side controls. */
    protected int sideRight() {
        int right = layout.width();
        if (hasTrash()) right = Math.max(right, layout.trashX() + 18);
        if (hasOk()) right = Math.max(right, layout.okX() + 16);
        return right;
    }
    protected int sideLeft() {
        if (receiveSource() == null) return 0;
        int left = Math.min(0, layout.inventoryBoxX() - 11);
        if (receiveSource() != SdvItemGrabArt.Source.NONE && layout.hasContainer()) left = Math.min(left, layout.gridX() - 25);
        return left;
    }

    @Override public int minimumCanvasWidth() {
        int overflow = Math.max(-sideLeft(), sideRight() - layout.width());
        return layout.width() + overflow * 2 + 8;
    }

    @Override public int minimumCanvasHeight() { return layout.height() + topOverflow() * 2 + 8; }

    @Override
    protected void init() {
        super.init();
        placeSlots();
    }

    protected void placeSlots() {
        int container = containerSlots();
        for (int i = 0; i < menu.slots.size(); i++) {
            Slot slot = menu.slots.get(i);
            if (i < container) {
                // Inventory-only layouts leave special holders at their menu-defined positions.
                if (layout.hasContainer()) {
                    int cell = containerCell(i);
                    slot.x = layout.cellIndexX(cell);
                    slot.y = layout.cellIndexY(cell);
                }
            } else if (i - container < 36) {
                slot.x = layout.playerSlotX(i - container);
                slot.y = layout.playerSlotY(i - container);
            }
        }
    }

    protected TrashCanWidget.Layout trashLayout() {
        return TrashCanWidget.Layout.original(leftPos + layout.trashX(), topPos + layout.trashY(), 1F, 16, 26);
    }

    protected boolean overOk(double mx, double my) {
        return hasOk() && SdvItemGrabArt.inside(mx, my, leftPos + layout.okX(), topPos + layout.okY(), 16, 16);
    }

    @Override
    public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        // ItemGrabMenu: fadeToBlackRect * 0.5, never the 1.21 blur pass.
        g.fill(0, 0, width, height, 0x80000000);
        renderBg(g, partialTick, mouseX, mouseY);
    }

    @Override
    protected void renderBg(GuiGraphics g, float partialTick, int mouseX, int mouseY) {
        drawMenuSurface(g);
        renderExtras(g, mouseX, mouseY);
        if (hasTrash()) trashCan.render(g, trashLayout(), mouseX, mouseY);
        if (hasOk()) SdvItemGrabArt.drawOk(g, leftPos + layout.okX(), topPos + layout.okY());
    }

    /** Full menu art and slot backgrounds, below interactive content. */
    protected void drawMenuSurface(GuiGraphics g) {
        SdvItemGrabArt.drawFrames(g, leftPos, topPos, layout);
        if (receiveSource() != null) SdvItemGrabArt.drawReceiveArrows(g, leftPos, topPos, layout, receiveSource());
        SdvItemGrabArt.drawContainerTiles(g, leftPos, topPos, layout, this::drawsCell);
        SdvItemGrabArt.drawInventoryTiles(g, leftPos, topPos, layout);
    }

    /** Screen-specific original art drawn after the tiles (holders, labels, rail buttons). */
    protected void renderExtras(GuiGraphics g, int mouseX, int mouseY) {}

    /** ItemGrabMenu shows no title or inventory caption. */
    @Override
    protected void renderLabels(GuiGraphics g, int mouseX, int mouseY) {}

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        super.render(g, mouseX, mouseY, partialTick);
        renderTooltip(g, mouseX, mouseY);
        if (hasTrash()) trashCan.renderTooltip(g, font, menu, trashLayout(), mouseX, mouseY);
        renderExtraTooltips(g, mouseX, mouseY);
    }

    protected void renderExtraTooltips(GuiGraphics g, int mouseX, int mouseY) {}

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (hasTrash() && trashCan.click(menu, trashLayout(), mouseX, mouseY, button)) return true;
        if (button == 0 && overOk(mouseX, mouseY)) {
            onClose();
            return true;
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        return hasTrash() && trashCan.deleteKey(menu, keyCode) || super.keyPressed(keyCode, scanCode, modifiers);
    }

    @Override
    protected boolean hasClickedOutside(double mouseX, double mouseY, int left, int top, int button) {
        for (Rect2i area : controlAreas()) {
            if (area.contains((int) Math.floor(mouseX), (int) Math.floor(mouseY))) return false;
        }
        return super.hasClickedOutside(mouseX, mouseY, left, top, button);
    }

    /** Canvas-space rectangles of the controls outside the image (also used by JEI exclusion). */
    protected List<Rect2i> controlAreas() {
        List<Rect2i> areas = new ArrayList<>(4);
        if (hasTrash()) areas.add(new Rect2i(leftPos + layout.trashX() - 4, topPos + layout.trashY() - 8, 27, 36));
        if (hasOk()) areas.add(new Rect2i(leftPos + layout.okX(), topPos + layout.okY(), 16, 16));
        return areas;
    }

    /** Canvas coordinates: JEI render/input events share StardewGuiViewport's transform. */
    public List<Rect2i> jeiGuiExtraAreas() {
        var areas = new ArrayList<>(controlAreas());
        int left = sideLeft();
        int top = topOverflow();
        areas.add(new Rect2i(leftPos + left, topPos - top, sideRight() - left, layout.height() + top));
        return List.copyOf(areas);
    }
}
