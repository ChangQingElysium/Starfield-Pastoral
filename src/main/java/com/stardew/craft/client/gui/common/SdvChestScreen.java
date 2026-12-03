package com.stardew.craft.client.gui.common;

import com.stardew.craft.block.utility.ChestVariant;
import com.stardew.craft.client.ClientPlayerDataCache;
import com.stardew.craft.communitycenter.network.BundleClientData;
import com.stardew.craft.communitycenter.network.OpenBundleViewerPayload;
import com.stardew.craft.inventory.ChestMenuActions;
import com.stardew.craft.menu.ChestMenuLayout;
import com.stardew.craft.network.payload.InventoryOrganizePayload;
import com.stardew.craft.sound.ModSounds;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.Rect2i;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import com.stardew.craft.port.net.neoforged.neoforge.network.PacketDistributor;

import java.util.ArrayList;
import java.util.List;

/**
 * Chest variant of ItemGrabMenu (source_chest): chest grid above the 9x4 inventory, right rail with
 * organize / fill stacks / colour toggle / Junimo note (RepositionSideButtons order), trash can, OK,
 * and the DiscreteColorPicker above the chest box. Our extras stay: right-click on the colour
 * toggle restores the original colour, hovering a swatch previews it on the 3D chest model,
 * recovery slots get their own labelled rows, and every action still goes through our payloads.
 */
@OnlyIn(Dist.CLIENT)
public abstract class SdvChestScreen<T extends AbstractContainerMenu> extends SdvItemGrabScreen<T> {
    private static final int PREVIEW_SCALE = 14;
    private final ChestMenuLayout chestLayout;
    private final SdvColorPicker picker = new SdvColorPicker();
    private final ChestModelPreview modelPreview = new ChestModelPreview();

    protected SdvChestScreen(T menu, Inventory inventory, Component title, ChestMenuLayout chestLayout) {
        super(menu, inventory, title, chestLayout.geometry());
        this.chestLayout = chestLayout;
    }

    protected abstract boolean canOrganize();
    protected abstract boolean canChangeColor();
    protected abstract int colorSelection();
    protected abstract void sendColor(int color);
    /** null: an addon/mine chest without one of our models, so no 3D preview is drawn. */
    protected abstract ChestVariant previewVariant();
    protected abstract Component colorTooltip();
    protected boolean allowJunimoNote() { return previewVariant() != ChestVariant.JUNIMO && chestLayout != ChestMenuLayout.ENRICHER; }

    @Override protected int containerSlots() { return chestLayout.visibleSlots(); }
    @Override protected int containerCell(int index) { return chestLayout.cell(index); }
    @Override protected boolean drawsCell(int cell) { return chestLayout.drawsTile(cell); }
    @Override protected boolean hasTrash() { return canOrganize(); }
    @Override protected SdvItemGrabArt.Source receiveSource() {
        boolean special = previewVariant() == ChestVariant.JUNIMO || chestLayout == ChestMenuLayout.ENRICHER;
        return canOrganize() && !special ? SdvItemGrabArt.Source.CHEST : SdvItemGrabArt.Source.NONE;
    }
    @Override protected int topOverflow() { return -layout.pickerY() + 3; }
    @Override protected int sideRight() {
        return Math.max(super.sideRight(), Math.max(layout.sideX() + 16, previewX() + PREVIEW_SCALE));
    }

    // ---- side rail -------------------------------------------------------------------------

    private enum Rail { ORGANIZE, FILL_STACKS, COLOR, NOTE }

    private List<Rail> rail() {
        List<Rail> rail = new ArrayList<>(4);
        if (canOrganize()) { rail.add(Rail.ORGANIZE); rail.add(Rail.FILL_STACKS); }
        if (canChangeColor()) rail.add(Rail.COLOR);
        if (noteVisible()) rail.add(Rail.NOTE);
        return rail;
    }

    private boolean noteVisible() {
        if (!canOrganize() || !allowJunimoNote()) return false;
        var data = BundleClientData.INSTANCE;
        if (!data.canReadJunimoText() || ClientPlayerDataCache.hasMailFlag("JojaMember")) return false;
        for (int area = 0; area < 6; area++) if (!data.isAreaComplete(area)) return true;
        return false;
    }

    private int railX() { return leftPos + layout.sideX(); }
    private int railY(int index, int count) { return topPos + layout.sideY(index, count); }

    private Rail railAt(double mx, double my) {
        List<Rail> rail = rail();
        for (int i = 0; i < rail.size(); i++) {
            if (SdvItemGrabArt.inside(mx, my, railX(), railY(i, rail.size()), 16, 16)) return rail.get(i);
        }
        return null;
    }

    private static SdvItemGrabArt.SideButton art(Rail rail) {
        return switch (rail) {
            case ORGANIZE -> SdvItemGrabArt.SideButton.ORGANIZE;
            case FILL_STACKS -> SdvItemGrabArt.SideButton.FILL_STACKS;
            case COLOR -> SdvItemGrabArt.SideButton.COLOR_TOGGLE;
            case NOTE -> SdvItemGrabArt.SideButton.JUNIMO_NOTE;
        };
    }

    // ---- colour picker ---------------------------------------------------------------------

    private boolean pickerVisible() { return canChangeColor() && SdvColorPicker.shown(); }
    private int pickerX() { return leftPos + layout.pickerX(); }
    private int pickerY() { return topPos + layout.pickerY(); }
    /** DiscreteColorPicker draws the coloured chest at x + width + borderWidth / 2. */
    private int previewX() { return layout.pickerX() + picker.width() + 5 + PREVIEW_SCALE / 2; }

    // ---- rendering -------------------------------------------------------------------------

    @Override
    protected void renderExtras(GuiGraphics g, int mouseX, int mouseY) {
        if (chestLayout.recoverySlots() > 0) {
            // Our recovery-row label: smallFont at native size (10-unit line inside the 12-unit gap).
            var smallFont = com.stardew.craft.client.font.StardewFonts.small();
            g.drawString(smallFont, GuiText.ellipsize(smallFont, Component.translatable("stardewcraft.chest.recover_old_items"),
                    layout.columns() * 16), leftPos + layout.gridX(), topPos + layout.splitY() + 1, 0x542C24, false);
        }
        List<Rail> rail = rail();
        for (int i = 0; i < rail.size(); i++) {
            SdvItemGrabArt.drawSideButton(g, art(rail.get(i)), railX(), railY(i, rail.size()));
        }
        if (pickerVisible()) {
            picker.render(g, pickerX(), pickerY(), colorSelection());
            ChestVariant variant = previewVariant();
            if (variant != null) {
                int hovered = picker.hovered(pickerX(), pickerY(), mouseX, mouseY);
                int color = hovered == SdvColorPicker.NONE ? colorSelection() : picker.colorAt(hovered);
                modelPreview.draw(g, leftPos + previewX(), pickerY() + 9, color, variant, PREVIEW_SCALE);
            }
        }
    }

    @Override
    protected void renderExtraTooltips(GuiGraphics g, int mouseX, int mouseY) {
        if (!menu.getCarried().isEmpty()) return;
        Rail hoveredRail = railAt(mouseX, mouseY);
        if (hoveredRail != null) {
            g.renderTooltip(font, switch (hoveredRail) {
                case ORGANIZE -> Component.translatable("stardewcraft.game_menu.inventory.organize");
                case FILL_STACKS -> Component.translatable("stardewcraft.chest.fill_stacks");
                case COLOR -> colorTooltip();
                case NOTE -> Component.translatable("stardewcraft.bundle.viewer");
            }, mouseX, mouseY);
            return;
        }
        if (pickerVisible()) {
            int swatch = picker.hovered(pickerX(), pickerY(), mouseX, mouseY);
            if (swatch != SdvColorPicker.NONE) g.renderTooltip(font, picker.label(swatch), mouseX, mouseY);
        }
    }

    // ---- input -----------------------------------------------------------------------------

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        Rail hit = railAt(mouseX, mouseY);
        if (hit != null) {
            clickRail(hit, button);
            return true;
        }
        if (pickerVisible()) {
            int swatch = picker.hovered(pickerX(), pickerY(), mouseX, mouseY);
            if (swatch != SdvColorPicker.NONE) {
                if (button == 0) {
                    sendColor(picker.colorAt(swatch));
                    play(ModSounds.COIN.get());
                }
                return true;
            }
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    private void clickRail(Rail rail, int button) {
        boolean empty = menu.getCarried().isEmpty();
        switch (rail) {
            case ORGANIZE -> {
                if (button != 0) return;
                PacketDistributor.sendToServer(new InventoryOrganizePayload(InventoryOrganizePayload.TARGET_OPEN_CONTAINER));
                play(ModSounds.SHIP.get());
            }
            case FILL_STACKS -> {
                if (button != 0 || !empty || minecraft == null || minecraft.gameMode == null) return;
                minecraft.gameMode.handleInventoryButtonClick(menu.containerId, ChestMenuActions.FILL_STACKS);
                play(ModSounds.SHIP.get());
            }
            case COLOR -> {
                if (!empty) return;
                if (button == 0) {
                    SdvColorPicker.toggle();
                    play(ModSounds.DRUMKIT6.get());
                } else if (button == 1) {
                    sendColor(-1);
                }
            }
            case NOTE -> {
                if (button == 0 && empty) PacketDistributor.sendToServer(new OpenBundleViewerPayload());
            }
        }
    }

    private void play(SoundEvent sound) {
        if (minecraft != null) minecraft.getSoundManager().play(SimpleSoundInstance.forUI(sound, 1F));
    }

    @Override
    protected List<Rect2i> controlAreas() {
        List<Rect2i> areas = new ArrayList<>(super.controlAreas());
        List<Rail> rail = rail();
        for (int i = 0; i < rail.size(); i++) areas.add(new Rect2i(railX(), railY(i, rail.size()), 16, 16));
        if (pickerVisible()) {
            areas.add(new Rect2i(pickerX(), pickerY(), picker.width(), SdvColorPicker.HEIGHT));
            if (previewVariant() != null) {
                areas.add(new Rect2i(leftPos + previewX() - PREVIEW_SCALE, pickerY() - 5, PREVIEW_SCALE * 2, PREVIEW_SCALE * 2));
            }
        }
        return areas;
    }
}
