package com.stardew.craft.client.gui;

import com.stardew.craft.Config;
import com.stardew.craft.client.font.StardewFonts;
import com.stardew.craft.client.gui.common.ReadingTextLayout;
import com.stardew.craft.client.gui.common.StardewGuiContentSize;
import com.stardew.craft.client.gui.common.sdv.SdvOption;
import com.stardew.craft.client.gui.common.sdv.SdvOptionsButton;
import com.stardew.craft.client.gui.common.sdv.SdvOptionsPlusMinus;
import com.stardew.craft.client.gui.common.sdv.SdvUi;
import com.stardew.craft.sound.ModSounds;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;

import java.util.ArrayList;
import java.util.List;

/**
 * Reading size preference in the GameMenu frame using original Options widgets: an OptionsPlusMinus with the
 * same 75–200 % percentages the original Zoom Level uses, an OptionsButton to reset, and a texture-box preview in
 * the selected language. The value is local and saved immediately; the page itself is exempt from the zoom so
 * the controls never move while changing it.
 */
public final class ReadingTextSettingsScreen extends Screen implements StardewGuiContentSize, com.stardew.craft.port.PortScreen {
    /** Same frame as the settings page; geometry is mirrored by the reading-zoom compatibility test. */
    public static final int MENU_W = 220, MENU_H = 195, CONTENT_INSET = 12, DESCRIPTION_TOP = 46,
            CONTROLS_GAP = 4, CONTROLS_H = 18, PREVIEW_GAP = 4, BOTTOM_INSET = 12;
    private final Screen parent;
    private int x, y, controlsY, previewY, previewBottom, previewScroll, previewHeight;
    private List<FormattedCharSequence> description = List.of();
    private SdvOptionsPlusMinus size;
    private SdvOptionsButton reset;
    private final SdvOption header;

    public ReadingTextSettingsScreen(Screen parent) {
        super(Component.translatable("config.stardewcraft.client.reading_text_scale"));
        this.parent = parent;
        this.header = SdvOption.header(title);
    }

    private static int steps() {
        return (ReadingTextLayout.MAX_PERCENT - ReadingTextLayout.MIN_PERCENT) / ReadingTextLayout.STEP_PERCENT + 1;
    }

    @Override
    protected void init() {
        x = width / 2 - MENU_W / 2;
        y = height / 2 - MENU_H / 2;
        Font small = SdvUi.small();
        description = small.split(Component.translatable("stardewcraft.settings.reading.description"),
                MENU_W - CONTENT_INSET * 2);
        controlsY = y + DESCRIPTION_TOP + description.size() * SdvUi.line(small) + CONTROLS_GAP;
        previewY = controlsY + CONTROLS_H + PREVIEW_GAP;
        previewBottom = y + MENU_H - BOTTOM_INSET;
        List<Component> percents = new ArrayList<>();
        for (int i = 0; i < steps(); i++) {
            percents.add(Component.literal((ReadingTextLayout.MIN_PERCENT + i * ReadingTextLayout.STEP_PERCENT) + "%"));
        }
        size = new SdvOptionsPlusMinus(Component.empty(), percents,
                () -> (percent() - ReadingTextLayout.MIN_PERCENT) / ReadingTextLayout.STEP_PERCENT,
                i -> setPercent(ReadingTextLayout.MIN_PERCENT + i * ReadingTextLayout.STEP_PERCENT))
                .buttonTooltips(Component.translatable("stardewcraft.settings.reading.smaller"),
                        Component.translatable("stardewcraft.settings.reading.larger"));
        reset = new SdvOptionsButton(Component.translatable("controls.reset"),
                () -> setPercent(ReadingTextLayout.DEFAULT_PERCENT));
        reset.fitWidth(x + MENU_W - resetSlotX());
    }

    private int controlSlotX() { return x + CONTENT_INSET - 8; }
    private int resetSlotX() { return controlSlotX() + size.boundsX() + size.boundsWidth() + 8; }
    private int resetSlotY() { return controlsY; }

    private int percent() { return Config.CLIENT.READING_TEXT_SCALE_PERCENT.get(); }

    private void setPercent(int value) {
        int next = com.stardew.craft.port.PortJava.clamp(value, ReadingTextLayout.MIN_PERCENT, ReadingTextLayout.MAX_PERCENT);
        if (next == percent()) return;
        Config.CLIENT.READING_TEXT_SCALE_PERCENT.set(next);
        Config.CLIENT_SPEC.save();
        previewScroll = 0;
    }

    // upperRightCloseButton (x + width - 36, y - 8) with Cursors (337,494,12,12).
    private int closeX() { return x + MENU_W - 9; }
    private int closeY() { return y + 14; } // no tabs here: sit on the visible frame top (y + 16)

    @Override public int minimumCanvasWidth() { return 480; }
    @Override public int minimumCanvasHeight() { return 270; }

    @Override public void renderBackground(GuiGraphics g, int mx, int my, float pt) { }

    @Override
    public void render(GuiGraphics g, int mx, int my, float pt) {
        SdvUi.fade(g, width, height, 0.4F);
        SdvUi.dialogueBox(g, x, y, MENU_W, MENU_H);
        SdvOption.Context context = new SdvOption.Context(x, MENU_W, height);
        header.draw(g, x + 4, y + 25, context);
        Font small = SdvUi.small();
        int textY = y + DESCRIPTION_TOP;
        for (FormattedCharSequence line : description) {
            g.drawString(small, line, x + CONTENT_INSET, textY, SdvUi.TEXT, false);
            textY += SdvUi.line(small);
        }
        reset.greyedOut = percent() == ReadingTextLayout.DEFAULT_PERCENT;
        size.draw(g, controlSlotX(), controlsY, context);
        reset.draw(g, resetSlotX(), resetSlotY(), context);
        drawPreview(g);
        SdvUi.cursors(g, closeX(), closeY(), 337, 494, 12, 12);
        super.render(g, mx, my, pt);
        Component tip = size.tooltipAt(mx - controlSlotX(), my - controlsY);
        if (tip != null) setTooltipForNextRenderPass(tip);
    }

    private void drawPreview(GuiGraphics g) {
        int px = x + CONTENT_INSET, pw = MENU_W - CONTENT_INSET * 2, ph = previewBottom - previewY;
        // IClickableMenu.drawTextureBox default source: Cursors (384,373,18,18).
        SdvUi.textureBox(g, 384, 373, 18, px, previewY, pw, ph, false, 1.0F);
        Font previewFont = StardewFonts.dialogue();
        // The preview shows the chosen reading zoom itself, so it is the one place text follows that factor.
        float textScale = StardewFonts.readingScale();
        int step = Math.max(1, (int) Math.ceil(StardewFonts.lineHeight(previewFont) * textScale));
        var lines = previewFont.split(Component.translatable("stardewcraft.settings.reading.preview"),
                Math.max(1, (int) ((pw - 16) / textScale)));
        previewHeight = lines.size() * step;
        int viewport = ph - 12;
        previewScroll = com.stardew.craft.port.PortJava.clamp(previewScroll, 0, Math.max(0, previewHeight - viewport));
        g.enableScissor(px + 6, previewY + 6, px + pw - 6, previewBottom - 6);
        g.pose().pushPose();
        g.pose().translate(px + 8, previewY + 6 - previewScroll, 0);
        g.pose().scale(textScale, textScale, 1);
        for (int i = 0; i < lines.size(); i++) {
            g.drawString(previewFont, lines.get(i), 0, Math.round(i * step / textScale), SdvUi.TEXT, false);
        }
        g.pose().popPose();
        g.disableScissor();
    }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        if (button == 0) {
            if (SdvUi.inside(mx, my, closeX(), closeY(), 12, 12)) {
                SdvUi.play(ModSounds.BIG_DESELECT.get());
                onClose();
                return true;
            }
            int lx = (int) Math.floor(mx) - controlSlotX(), ly = (int) Math.floor(my) - controlsY;
            if (size.contains(lx, ly)) {
                size.click(lx, ly);
                return true;
            }
            int rx = (int) Math.floor(mx) - resetSlotX(), ry = (int) Math.floor(my) - resetSlotY();
            if (reset.contains(rx, ry)) {
                reset.click(rx, ry);
                return true;
            }
        }
        return super.mouseClicked(mx, my, button);
    }

    @Override
    public boolean keyPressed(int key, int scan, int modifiers) {
        if (key == 262 || key == 263) return size.key(key);
        if (key == 268 || key == 269) {
            setPercent(key == 268 ? ReadingTextLayout.MIN_PERCENT : ReadingTextLayout.MAX_PERCENT);
            return true;
        }
        return super.keyPressed(key, scan, modifiers);
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double dy) {
        double dx = 0.0D; // PORT(1.20.1): no horizontal scroll before 1.20.2
        if (SdvUi.inside(mx, my, x + CONTENT_INSET, previewY, MENU_W - CONTENT_INSET * 2, previewBottom - previewY)) {
            previewScroll = com.stardew.craft.port.PortJava.clamp(previewScroll - (int) (dy * 16), 0,
                    Math.max(0, previewHeight - (previewBottom - previewY - 12)));
            return true;
        }
        return super.mouseScrolled(mx, my, dy);
    }

    @Override public void onClose() { minecraft.setScreen(parent); }
    @Override public boolean isPauseScreen() { return true; }
}
