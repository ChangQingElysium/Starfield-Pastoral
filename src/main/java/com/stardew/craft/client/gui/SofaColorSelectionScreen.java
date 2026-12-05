package com.stardew.craft.client.gui;

import com.stardew.craft.block.utility.WoodenChestColorPalette;
import com.stardew.craft.client.gui.common.FurnitureModelPreview;
import com.stardew.craft.client.gui.common.SdvColorPicker;
import com.stardew.craft.client.gui.common.sdv.SdvUi;
import com.stardew.craft.entity.seat.CushionEntity;
import com.stardew.craft.network.payload.ApplySofaColorPayload;
import com.stardew.craft.sound.ModSounds;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import com.stardew.craft.port.net.neoforged.neoforge.network.PacketDistributor;
import org.lwjgl.glfw.GLFW;

/**
 * Furniture paintbrush host using the original DiscreteColorPicker strip ({@link SdvColorPicker}): light-grey
 * texture box, 7x7 swatches, "no colour" swatch and the black selection frame, over the ItemGrabMenu 50% fade.
 * DiscreteColorPicker shows the coloured item next to the strip; furniture keeps our 3D model preview, drawn
 * above the strip and following the hovered swatch. Clicking a swatch applies it at once and keeps the
 * picker open, like the chest picker; Esc, right-click or a click outside closes it.
 */
@OnlyIn(Dist.CLIENT)
public class SofaColorSelectionScreen extends Screen implements com.stardew.craft.port.PortScreen {
    /** FurnitureModelPreview fits the model into 52x43 units around its centre. */
    private static final int PREVIEW_HEIGHT = 44;
    private static final int PREVIEW_GAP = 4;

    private final BlockPos targetPos;
    private final int targetEntityId;
    private SdvColorPicker picker;
    private final boolean sofa;
    private int selected;
    private int keyboardIndex = SdvColorPicker.NONE;
    private boolean initialised;
    private FurnitureModelPreview preview;

    public SofaColorSelectionScreen(BlockPos targetPos, int currentColor) {
        this(targetPos, currentColor, -1, false);
    }

    public SofaColorSelectionScreen(BlockPos targetPos, int currentColor, int targetEntityId, boolean sofa) {
        super(Component.translatable("stardewcraft.furniture.color_picker"));
        this.targetPos = targetPos;
        this.sofa = sofa;
        this.picker = new SdvColorPicker(sofa);
        this.targetEntityId = targetEntityId;
        this.selected = WoodenChestColorPalette.sofaFinish(currentColor);
    }

    @Override protected void init() {
        loadPreview();
    }

    private void loadPreview() {
        if (preview != null || minecraft == null || minecraft.level == null) return;
        if (targetEntityId >= 0) {
            if (minecraft.level.getEntity(targetEntityId) instanceof CushionEntity cushion)
                preview = new FurnitureModelPreview(cushion.getRenderState());
            else if (minecraft.level.getEntity(targetEntityId) instanceof com.stardew.craft.entity.decor.CarpetEntity carpet)
                preview = new FurnitureModelPreview(carpet.getCarpetState());
        } else {
            var state = minecraft.level.getBlockState(targetPos);
            if (state.isAir() || sofa && !(state.getBlock() instanceof com.stardew.craft.block.utility.SofaBlock)) return;
            preview = new FurnitureModelPreview(state);
        }
        if (!initialised && preview != null) {
            if (preview.cushionStyle() != null) picker = new SdvColorPicker(false, preview.cushionStyle());
            selected = preview.initialColor(selected);
            initialised = true;
        }
    }

    private int stripX() { return (width - picker.width()) / 2; }
    private int stripY() { return (height - picker.height() + PREVIEW_HEIGHT + PREVIEW_GAP) / 2; }

    @Override public boolean isPauseScreen() { return false; }

    @Override public void tick() {
        if (minecraft == null || minecraft.player == null || minecraft.level == null) onClose();
        else loadPreview();
    }

    @Override public void renderBackground(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        SdvUi.fade(graphics, width, height, 0.5F);
    }

    @Override public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        renderBackground(graphics, mouseX, mouseY, partialTick);
        int x = stripX(), y = stripY();
        int hovered = picker.hovered(x, y, mouseX, mouseY);
        int shown = hovered != SdvColorPicker.NONE ? picker.colorAt(hovered)
                : keyboardIndex != SdvColorPicker.NONE ? picker.colorAt(keyboardIndex) : selected;
        if (preview != null) {
            preview.draw(graphics, width / 2, y - PREVIEW_GAP - PREVIEW_HEIGHT / 2, shown);
        }
        picker.render(graphics, x, y, selected);
        int tip = hovered != SdvColorPicker.NONE ? hovered : keyboardIndex;
        if (tip != SdvColorPicker.NONE) {
            graphics.renderTooltip(font, picker.label(tip), mouseX, mouseY);
        }
    }

    private void apply(int color) {
        if (color == selected) return;
        selected = color;
        PacketDistributor.sendToServer(new ApplySofaColorPayload(targetPos,
                color < 0 && (preview == null || !preview.hasAuthoredOriginal())
                        ? WoodenChestColorPalette.defaultColorIndex() : color, targetEntityId));
        SdvUi.play(ModSounds.SELECT.get());
    }

    @Override public boolean mouseClicked(double x, double y, int button) {
        int swatch = picker.hovered(stripX(), stripY(), x, y);
        if (button == 0 && swatch != SdvColorPicker.NONE) {
            keyboardIndex = SdvColorPicker.NONE;
            apply(picker.colorAt(swatch));
            return true;
        }
        if (button == 1 || !SdvUi.inside(x, y, stripX(), stripY(), picker.width(), picker.height())) {
            onClose();
        }
        return true;
    }

    @Override public boolean mouseScrolled(double x, double y, double vertical) {
        if (vertical != 0) step(vertical > 0 ? -1 : 1);
        return true;
    }

    private void step(int delta) {
        int current = keyboardIndex != SdvColorPicker.NONE ? keyboardIndex : indexOf(selected);
        keyboardIndex = Math.floorMod(current + delta, picker.count());
    }

    private int indexOf(int color) {
        for (int i = picker.count() - 1; i >= 0; i--) if (picker.colorAt(i) == color) return i;
        return 0;
    }

    @Override public boolean keyPressed(int key, int scan, int modifiers) {
        switch (key) {
            case GLFW.GLFW_KEY_LEFT -> step(-1);
            case GLFW.GLFW_KEY_UP -> step(-picker.rowStep());
            case GLFW.GLFW_KEY_RIGHT, GLFW.GLFW_KEY_TAB -> step(1);
            case GLFW.GLFW_KEY_DOWN -> step(picker.rowStep());
            case GLFW.GLFW_KEY_ENTER, GLFW.GLFW_KEY_KP_ENTER, GLFW.GLFW_KEY_SPACE -> {
                if (keyboardIndex != SdvColorPicker.NONE) apply(picker.colorAt(keyboardIndex));
            }
            default -> { return super.keyPressed(key, scan, modifiers); }
        }
        return true;
    }

    @Override public void onClose() {
        SdvUi.play(ModSounds.BIG_DESELECT.get());
        super.onClose();
    }
}
