package com.stardew.craft.client.gui.common.sdv;

import com.stardew.craft.client.gui.common.StardewGuiContentSize;
import com.stardew.craft.sound.ModSounds;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;

import java.util.List;
import java.util.function.IntSupplier;

/**
 * Code port of StardewValley.Menus.NumberSelectionMenu (coordinates are the original's divided by four):
 * dialogue box, dialogueFont message, textured number TextBox between the Cursors (352,495)/(365,495) arrows,
 * OK (tile 46) and cancel (tile 47), and the price that turns red when it exceeds the player's money.
 * <p>Additions kept from our screens: wrapped multi-line messages, a box that grows for long numbers, held-arrow
 * acceleration for the mouse (the original's gamepad hold rule), and a {@link #canSubmit} gate.</p>
 */
public abstract class SdvNumberSelectionScreen extends Screen implements com.stardew.craft.port.PortScreen, StardewGuiContentSize {
    private static final int BORDER = 10, TOP_CLEAR = 24, SIDE_CLEAR = 4;
    private static final int MAX_MESSAGE_WIDTH = 300;
    private final Component message;
    protected final int price, minValue, maxValue;
    private final IntSupplier money;
    private String draft;
    private SdvTextBox box;
    private List<FormattedCharSequence> lines = List.of();
    private int menuX, menuY, menuW, menuH;
    private int leftX, rightX, arrowY, okX, okY, cancelX;
    private int held, heldTicks;
    private int priceShake;

    protected SdvNumberSelectionScreen(Component message, int price, int minValue, int maxValue, int defaultNumber,
                                       IntSupplier money) {
        super(message);
        this.message = message == null ? Component.empty() : message;
        this.price = price;
        this.minValue = minValue;
        this.maxValue = Math.max(minValue, maxValue);
        this.money = money;
        this.draft = Integer.toString(defaultNumber);
    }

    /** behaviorOnNumberSelect. */
    protected abstract void select(int number);

    /** Extra rule on top of the original's range check (e.g. transfers must be positive). */
    protected boolean canSubmit(int number) { return true; }

    /** LoadGameMenu.cs.11020 "{0}g". */
    protected Component priceText(int total) {
        return Component.translatable("stardewcraft.leaderboard.value.money", total);
    }

    private static Font dialogue() { return SdvUi.dialogue(); }

    private int digits() { return Integer.toString(maxValue).length(); }

    private int boxWidth() {
        // TextBox width is the 192 px texture; grow only when the configured digit count cannot fit.
        return Math.max(48, SdvUi.small().width("0".repeat(digits())) + 10);
    }

    private int widestPrice() {
        return price == -1 ? 0 : dialogue().width(priceText((int) Math.min(Integer.MAX_VALUE, (long) price * maxValue)));
    }

    @Override
    protected void init() {
        Font font = dialogue();
        lines = font.split(message, MAX_MESSAGE_WIDTH);
        int msgW = 0;
        for (FormattedCharSequence line : lines) msgW = Math.max(msgW, font.width(line));
        int msgH = lines.size() * SdvUi.line(font);
        int boxW = boxWidth();
        // menuWidth = max(message, 600) + borderWidth * 2; widened when the price would run under OK/cancel.
        int controls = SIDE_CLEAR + 16 + boxW + 12 + (price == -1 ? 0 : 8 + widestPrice()) + 8 + 32 + SIDE_CLEAR;
        menuW = Math.max(Math.max(msgW, 150), controls) + BORDER * 2;
        menuH = msgH + BORDER * 2 + 40;
        menuX = width / 2 - menuW / 2;
        menuY = height / 2 - menuH / 2;
        // The original centres the row (yPositionOnScreen + borderWidth + height / 2), which only clears a
        // one-line message; place it under the measured message instead (message starts TOP_CLEAR + BORDER / 2
        // down). With menuH = msgH + 60 the row lands level with the OK/cancel tiles.
        arrowY = menuY + TOP_CLEAR + BORDER / 2 + msgH + 4;
        leftX = menuX + BORDER;
        box = new SdvTextBox(SdvTextBox.Style.TEXTURED, menuX + BORDER + 14, arrowY, boxW, Component.empty());
        box.setMaxLength(digits());
        box.setFilter(s -> s.chars().allMatch(Character::isDigit));
        box.setValue(draft);
        box.setResponder(s -> draft = s);
        addRenderableWidget(box);
        setInitialFocus(box);
        rightX = menuX + BORDER + 16 + boxW;
        okX = menuX + menuW - BORDER - SIDE_CLEAR - 32;
        cancelX = menuX + menuW - BORDER - SIDE_CLEAR - 16;
        okY = menuY + menuH - BORDER - TOP_CLEAR + 5;
    }

    @Override public int minimumCanvasWidth() { return Math.max(480, MAX_MESSAGE_WIDTH + BORDER * 2 + 32); }
    @Override public int minimumCanvasHeight() { return 270; }

    /** update(): currentValue = int.TryParse(text) or 0. */
    protected final int value() {
        try {
            return draft.isEmpty() ? 0 : Integer.parseInt(draft);
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    private void setValue(int value) {
        box.setValue(Integer.toString(value));
    }

    private long total() { return (long) price * value(); }

    private boolean affordable(long total) { return money == null || total <= money.getAsInt(); }

    @Override
    public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float partialTick) { }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        SdvUi.fade(g, width, height, 0.5F);
        SdvUi.dialogueBox(g, menuX, menuY, menuW, menuH);
        Font font = dialogue();
        int y = menuY + TOP_CLEAR + BORDER / 2;
        for (FormattedCharSequence line : lines) {
            g.drawString(font, line, menuX + BORDER, y, SdvUi.TEXT, false);
            y += SdvUi.line(font);
        }
        boolean okLive = canSubmit(value()) && interactive();
        SdvUi.tile(g, okX, okY, SdvUi.TILE_OK, okLive ? 1.0F : 0.5F);
        SdvUi.tile(g, cancelX, okY, SdvUi.TILE_CANCEL, 1.0F);
        SdvUi.cursors(g, leftX, arrowY, 352, 495, 12, 11);
        SdvUi.cursors(g, rightX, arrowY, 365, 495, 12, 11);
        if (price != -1) {
            long total = total();
            int shake = priceShake > 0 ? (int) (System.nanoTime() / 50_000_000L % 3) - 1 : 0;
            g.drawString(font, priceText((int) Math.min(Integer.MAX_VALUE, total)), rightX + 12 + 8 + shake,
                    arrowY + shake, affordable(total) ? SdvUi.TEXT : SdvUi.RED, false);
        }
        super.render(g, mouseX, mouseY, partialTick);
    }

    /** Subclasses waiting on the server can freeze input. */
    protected boolean interactive() { return true; }

    private boolean canStepUp(int step) {
        long next = (long) value() + step;
        return next <= maxValue && (price == -1 || affordable((long) price * next));
    }

    private void step(int direction, int size, boolean sound) {
        int current = value();
        int next;
        if (direction < 0) {
            next = Math.max(minValue, current - size);
        } else {
            long cap = maxValue;
            if (price > 0 && money != null) cap = Math.min(cap, money.getAsInt() / price);
            next = (int) Math.min(cap, (long) current + size);
            if (next < current) next = current;
        }
        if (next != current) {
            setValue(next);
            if (sound) SdvUi.play(ModSounds.SMALL_SELECT.get());
        }
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button == 0 && interactive()) {
            if (SdvUi.inside(mouseX, mouseY, leftX, arrowY, 12, 11)) {
                step(-1, 1, true);
                held = -1;
                heldTicks = 0;
                return true;
            }
            if (SdvUi.inside(mouseX, mouseY, rightX, arrowY, 12, 11)) {
                if (canStepUp(1)) step(1, 1, true);
                else priceShake = 10;
                held = 1;
                heldTicks = 0;
                return true;
            }
            if (SdvUi.inside(mouseX, mouseY, okX, okY, 16, 16)) {
                confirm();
                return true;
            }
            if (SdvUi.inside(mouseX, mouseY, cancelX, okY, 16, 16)) {
                SdvUi.play(ModSounds.BIG_DESELECT.get());
                onClose();
                return true;
            }
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        if (button == 0) held = 0;
        return super.mouseReleased(mouseX, mouseY, button);
    }

    @Override
    public void tick() {
        if (priceShake > 0) priceShake--;
        if (held != 0) {
            heldTicks++;
            int ms = heldTicks * 50;
            // gamePadButtonHeld: after 300 ms, step by 10^((held - 300) / 3000) every update.
            if (ms > 300) step(held, (int) Math.pow(10, (ms - 300) / 3000), false);
        }
    }

    private void confirm() {
        int current = value();
        if (current > maxValue || current < minValue) {
            setValue(Math.max(minValue, Math.min(maxValue, current)));
        } else if (canSubmit(current)) {
            select(current);
        } else {
            SdvUi.play(ModSounds.CANCEL.get());
            return;
        }
        SdvUi.play(ModSounds.SMALL_SELECT.get());
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if ((keyCode == 257 || keyCode == 335) && interactive()) {
            confirm();
            return true;
        }
        if (keyCode == 265 || keyCode == 264) { // up/down step like the arrows
            if (interactive()) step(keyCode == 265 ? 1 : -1, 1, true);
            return true;
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    @Override
    public boolean isPauseScreen() { return false; }
}
