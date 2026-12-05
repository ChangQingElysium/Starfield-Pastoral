package com.stardew.craft.client.gui.common.sdv;

import com.stardew.craft.client.gui.common.StardewGuiContentSize;
import com.stardew.craft.sound.ModSounds;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;

import java.util.List;
import java.util.function.Predicate;
import java.util.function.Supplier;

/**
 * Code port of StardewValley.Menus.NamingMenu, and of its TitleTextInputMenu subclass when {@link #titleInput}
 * is set (wider box, paste button, no dice). Coordinates are the original's divided by four.
 * <p>Our additions kept on top of the original: a validation predicate gating OK/Enter, ESC to back out,
 * an optional hint line, and a draft that survives window re-initialisation.</p>
 */
public abstract class SdvNamingScreen extends Screen implements com.stardew.craft.port.PortScreen, StardewGuiContentSize {
    private final Screen parent;
    private final Supplier<String> random;
    private final boolean titleInput;
    private final int maxLength;
    private final Component hint;
    private String draft;
    private int cursor = -1;
    private SdvTextBox textBox;
    private int okX, okY, randomX, randomY, pasteX, pasteY;

    protected SdvNamingScreen(Screen parent, Component title, String initial, Supplier<String> random,
                              boolean titleInput, int maxLength, Component hint) {
        super(title);
        this.parent = parent;
        this.random = titleInput ? null : random;
        this.titleInput = titleInput;
        this.maxLength = maxLength;
        this.hint = hint;
        // NamingMenu: textBox.Text = defaultName ?? Dialogue.randomName(); generated once, not per init().
        this.draft = initial != null ? initial : this.random != null ? this.random.get() : "";
    }

    /** Called with the stripped name once OK or Enter accepts it. */
    protected abstract void done(String name);

    protected boolean accepts(String text) { return !text.isBlank(); }

    protected Component hint() { return hint; }
    protected void draftChanged() {}
    protected final void editing(boolean enabled) {
        textBox.setEditable(enabled);
        if (enabled) setFocused(textBox);
    }
    protected boolean submitting() { return false; }

    protected final Screen parent() { return parent; }

    public final String draft() { return draft; }

    @Override
    protected void init() {
        int cx = width / 2, cy = height / 2;
        // textBox.X = W/2 - 192, Y = H/2, Width 256; TitleTextInputMenu: Width 512, X -= 128.
        int boxW = titleInput ? 128 : 64;
        int boxX = cx - 48 - (titleInput ? 32 : 0);
        textBox = new SdvTextBox(SdvTextBox.Style.DIALOGUE, boxX, cy, boxW, 48, getTitle());
        textBox.setMaxLength(maxLength);
        textBox.setValue(draft);
        textBox.setCursorPosition(cursor < 0 ? draft.length() : Math.min(cursor, draft.length()));
        textBox.setHighlightPos(textBox.getCursorPosition());
        textBox.setEditable(!submitting());
        textBox.setResponder(value -> {
            draft = value;
            draftChanged();
        });
        addRenderableWidget(textBox);
        setInitialFocus(textBox);
        // doneNamingButton: (textBox.X + Width + 36, H/2 - 8); TitleTextInputMenu shifts it 128 px right.
        okX = cx + 25 + (titleInput ? 32 : 0);
        okY = cy - 2;
        // randomButton: (textBox.X + Width + 104, H/2 + 4), 10x10 at zoom 4.
        randomX = cx + 42;
        randomY = cy + 1;
        // pasteButton: (textBox.X + Width + 100, H/2 - 8), 16x16 at zoom 4.
        pasteX = boxX + boxW + 25;
        pasteY = cy - 2;
    }

    @Override
    public void tick() {
        if (textBox != null) cursor = textBox.getCursorPosition();
    }

    @Override public int minimumCanvasWidth() { return 480; }
    @Override public int minimumCanvasHeight() { return 270; }

    private boolean acceptable() {
        return draft.strip().length() >= 1 && accepts(draft);
    }

    @Override
    public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float partialTick) { }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        SdvUi.fade(g, width, height, 0.75F);
        int cx = width / 2, cy = height / 2;
        SdvUi.scrollTitle(g, getTitle(), cx, cy - 32, width - 32);
        super.render(g, mouseX, mouseY, partialTick);
        SdvUi.tile(g, okX, okY, SdvUi.TILE_OK, !submitting() && acceptable() ? 1.0F : 0.5F);
        if (random != null) SdvUi.cursors(g, randomX, randomY, 381, 361, 10, 10);
        if (titleInput) SdvUi.cursors(g, pasteX, pasteY, 274, 284, 16, 16);
        Component hint = hint();
        if (hint != null && !hint.getString().isBlank()) {
            var font = SdvUi.small();
            List<FormattedCharSequence> lines = font.split(hint, Math.min(width - 32, 200));
            int y = textBox.frameY() + textBox.frameHeight() + 6;
            for (FormattedCharSequence line : lines) {
                g.drawString(font, line, cx - font.width(line) / 2, y, 0xFFFFFFFF, false);
                y += SdvUi.line(font) + 1;
            }
        }
        if (random != null && SdvUi.inside(mouseX, mouseY, randomX, randomY, 16, 16)) {
            setTooltipForNextRenderPass(com.stardew.craft.client.gui.FarmFolioScreen.ui("random_name"));
        }
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (submitting()) return true;
        if (button == 0) {
            if (SdvUi.inside(mouseX, mouseY, okX, okY, 16, 16)) {
                submit();
                return true;
            }
            if (random != null && SdvUi.inside(mouseX, mouseY, randomX, randomY, 16, 16)) {
                textBox.setValue(random.get());
                setFocused(textBox);
                SdvUi.play(ModSounds.DRUMKIT6.get());
                return true;
            }
            if (titleInput && SdvUi.inside(mouseX, mouseY, pasteX, pasteY, 16, 16)) {
                String pasted = Minecraft.getInstance().keyboardHandler.getClipboard();
                if (pasted != null && !pasted.isEmpty()) {
                    textBox.setValue(pasted.replaceAll("[\\r\\n\\t]", " "));
                    SdvUi.play(ModSounds.DRUMKIT6.get());
                } else {
                    SdvUi.play(ModSounds.CANCEL.get());
                }
                setFocused(textBox);
                return true;
            }
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (keyCode == 257 || keyCode == 335) {
            submit();
            return true;
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    private void submit() {
        if (submitting()) return;
        if (!acceptable()) {
            SdvUi.play(ModSounds.CANCEL.get());
            return;
        }
        SdvUi.play(ModSounds.SMALL_SELECT.get());
        done(draft.strip());
    }

    @Override
    public void onClose() {
        if (minecraft != null) minecraft.setScreen(parent);
    }

    @Override
    public boolean isPauseScreen() { return false; }
}
