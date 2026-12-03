package com.stardew.craft.client.gui.festival;

import com.stardew.craft.client.font.StardewFonts;

import com.stardew.craft.client.gui.common.StardewGuiViewport;

import com.stardew.craft.client.gui.common.CommonGuiTextures;
import com.stardew.craft.network.payload.FairWheelWagerPayload;
import com.stardew.craft.sound.ModSounds;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvent;
import com.stardew.craft.port.net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.NotNull;

import java.util.List;

public class FairWheelGameScreen extends Screen implements com.stardew.craft.client.gui.StardewRealtimeScreen, com.stardew.craft.port.PortScreen {
    private static final int QUESTION_W = 1200;
    private static final int QUESTION_H = 360;
    private static final int NUMBER_W = 900;
    private static final int NUMBER_H = 352;
    private static final int NO_TOKEN_H = 220;
    private static final int BORDER = 64;
    private static final int SIDE_SPACE = 16;

    private final int starTokens;
    private int wager;
    private boolean colorChosen;
    private boolean choseGreen;

    private float guiScale = 1.0F;
    private float s4 = 4.0F;
    private int questionX;
    private int questionY;
    private int questionW;
    private int questionH;
    private Rect orangeButton = Rect.ZERO;
    private Rect greenButton = Rect.ZERO;
    private Rect questionCancelButton = Rect.ZERO;
    private int numberX;
    private int numberY;
    private int numberW;
    private int numberH;
    private Rect leftButton = Rect.ZERO;
    private Rect rightButton = Rect.ZERO;
    private Rect numberBox = Rect.ZERO;
    private Rect okButton = Rect.ZERO;
    private Rect cancelButton = Rect.ZERO;
    private int noTokenX;
    private int noTokenY;
    private int noTokenW;
    private int noTokenH;
    private Rect noTokenOkButton = Rect.ZERO;
    private com.stardew.craft.port.PortEditBox wagerInput;

    public FairWheelGameScreen(int starTokens) {
        super(Component.translatable("stardewcraft.fair.wheel.title"));
        this.starTokens = Math.max(0, starTokens);
    }

    @Override
    protected void init() {
        guiScale = (float) StardewGuiViewport.REFERENCE_SCALE;
        s4 = 4.0F / guiScale;
        computeLayout();
        wagerInput = new com.stardew.craft.port.PortEditBox(com.stardew.craft.client.font.StardewFonts.small(),
            numberBox.x() + ui(16),
            numberBox.y() + (numberBox.height() - StardewFonts.lineHeight(StardewFonts.small())) / 2,
            Math.max(12, numberBox.width() - ui(32)),
            StardewFonts.lineHeight(StardewFonts.small()),
            Component.translatable("stardewcraft.fair.wheel.wager"));
        wagerInput.setBordered(false);
        wagerInput.setTextShadow(false);
        wagerInput.setTextColor(0xFF3F2A13);
        wagerInput.setTextColorUneditable(0xFF3F2A13);
        wagerInput.setMaxLength(Math.max(1, String.valueOf(Math.max(1, starTokens)).length()));
        wagerInput.setFilter(value -> value.isEmpty() || value.chars().allMatch(Character::isDigit));
        wagerInput.setValue("0");
        wagerInput.visible = false;
        addWidget(wagerInput);
    }

    private void computeLayout() {
        int sdvViewW = Math.round(width * guiScale);
        int sdvViewH = Math.round(height * guiScale);

        int questionSdvX = sdvViewW / 2 - QUESTION_W / 2;
        int questionSdvY = sdvViewH / 2 - QUESTION_H / 2;
        questionX = ui(questionSdvX);
        questionY = ui(questionSdvY);
        questionW = ui(QUESTION_W);
        questionH = ui(QUESTION_H);
        orangeButton = rect(questionSdvX + 120, questionSdvY + 208, 240, 56);
        greenButton = rect(questionSdvX + 420, questionSdvY + 208, 240, 56);
        questionCancelButton = rect(questionSdvX + 720, questionSdvY + 208, 360, 56);

        int numberSdvX = sdvViewW / 2 - NUMBER_W / 2;
        int numberSdvY = sdvViewH / 2 - NUMBER_H / 2;
        numberX = ui(numberSdvX);
        numberY = ui(numberSdvY);
        numberW = ui(NUMBER_W);
        numberH = ui(NUMBER_H);
        leftButton = rect(numberSdvX + BORDER, numberSdvY + BORDER + NUMBER_H / 2, 48, 44);
        numberBox = rect(numberSdvX + BORDER + 56, numberSdvY + BORDER + NUMBER_H / 2 - 2, 192, 52);
        rightButton = rect(numberSdvX + BORDER + 64 + 192, numberSdvY + BORDER + NUMBER_H / 2, 48, 44);
        okButton = rect(numberSdvX + NUMBER_W - BORDER - SIDE_SPACE - 128, numberSdvY + NUMBER_H - BORDER - SIDE_SPACE + 21, 64, 64);
        cancelButton = rect(numberSdvX + NUMBER_W - BORDER - SIDE_SPACE - 64, numberSdvY + NUMBER_H - BORDER - SIDE_SPACE + 21, 64, 64);

        int noTokenSdvX = sdvViewW / 2 - QUESTION_W / 2;
        int noTokenSdvY = sdvViewH / 2 - NO_TOKEN_H / 2;
        noTokenX = ui(noTokenSdvX);
        noTokenY = ui(noTokenSdvY);
        noTokenW = ui(QUESTION_W);
        noTokenH = ui(NO_TOKEN_H);
        noTokenOkButton = rect(noTokenSdvX + QUESTION_W / 2 - 120, noTokenSdvY + 132, 240, 56);
    }

    @Override
    public void renderBackground(@NotNull GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
    }

    @Override
    public void render(@NotNull GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        graphics.fill(0, 0, width, height, 0x80000000);

        if (starTokens <= 0) {
            drawNoTokens(graphics, mouseX, mouseY);
        } else if (!colorChosen) {
            drawColorChoice(graphics, mouseX, mouseY);
        } else {
            drawWagerChoice(graphics, mouseX, mouseY);
        }

        super.render(graphics, mouseX, mouseY, partialTick);
    }

    private void drawColorChoice(GuiGraphics graphics, int mouseX, int mouseY) {
        CommonGuiTextures.drawTextureBox(graphics, questionX, questionY, questionW, questionH, s4, true);
        drawWrapped(graphics, I18n.get("stardewcraft.fair.wheel.question"),
            questionX + ui(64), questionY + ui(64), questionW - ui(128),
            orangeButton.y() - ui(8) - (questionY + ui(64)), 0xFF3F2A13);
        drawButton(graphics, orangeButton, I18n.get("stardewcraft.fair.wheel.orange"), mouseX, mouseY);
        drawButton(graphics, greenButton, I18n.get("stardewcraft.fair.wheel.green"), mouseX, mouseY);
        drawButton(graphics, questionCancelButton, I18n.get("stardewcraft.fair.wheel.leave"), mouseX, mouseY);
    }

    private void drawWagerChoice(GuiGraphics graphics, int mouseX, int mouseY) {
        CommonGuiTextures.drawTextureBox(graphics, numberX, numberY, numberW, numberH, s4, true);
        drawWrapped(graphics, I18n.get("stardewcraft.fair.wheel.wager"),
            numberX + ui(BORDER), numberY + ui(48), numberW - ui(BORDER * 2), ui(132 - 48), 0xFF3F2A13);
        // NumberSelectionMenu.cs:276/283: Game1.dialogueFont.
        String tokenText = I18n.get("stardewcraft.fair.wheel.tokens", starTokens);
        net.minecraft.client.gui.Font tokenFont = StardewFonts.dialogue();
        graphics.drawString(tokenFont, tokenText, numberX + numberW / 2 - tokenFont.width(tokenText) / 2,
            numberY + ui(132), 0xFF5B3418, false);

        CommonGuiTextures.drawBackArrow(graphics, leftButton.x(), leftButton.y(), s4);
        CommonGuiTextures.drawEntryBox(graphics, numberBox.x(), numberBox.y(), numberBox.width(), numberBox.height(), s4, false);
        if (wagerInput != null) {
            int centeredTextX = numberBox.x() + numberBox.width() / 2
                - StardewFonts.small().width(wagerInput.getValue()) / 2;
            wagerInput.setX(centeredTextX);
            wagerInput.setWidth(Math.max(12, numberBox.x() + numberBox.width() - ui(8) - centeredTextX));
            wagerInput.visible = true;
            wagerInput.active = true;
            wagerInput.render(graphics, mouseX, mouseY, 0.0F);
        }
        CommonGuiTextures.drawForwardArrow(graphics, rightButton.x(), rightButton.y(), s4);

        CommonGuiTextures.drawOkCheckSmall(graphics, okButton.x(), okButton.y(), s4);
        CommonGuiTextures.drawLargeCancelButton(graphics, cancelButton.x(), cancelButton.y(), 1.0F / guiScale);
    }

    private void drawNoTokens(GuiGraphics graphics, int mouseX, int mouseY) {
        CommonGuiTextures.drawTextureBox(graphics, noTokenX, noTokenY, noTokenW, noTokenH, s4, true);
        drawWrapped(graphics, I18n.get("stardewcraft.fair.wheel.no_tokens"),
            noTokenX + ui(64), noTokenY + ui(64), noTokenW - ui(128),
            noTokenOkButton.y() - ui(8) - (noTokenY + ui(64)), 0xFF3F2A13);
        drawButton(graphics, noTokenOkButton, I18n.get("stardewcraft.fair.wheel.ok"), mouseX, mouseY);
    }

    /** Dialogue text at native size; smallFont when the dialogueFont block would not fit {@code maxHeight}. */
    private void drawWrapped(GuiGraphics graphics, String text, int x, int y, int maxWidth, int maxHeight, int color) {
        net.minecraft.client.gui.Font textFont = StardewFonts.dialogue();
        List<net.minecraft.util.FormattedCharSequence> lines = textFont.split(Component.literal(text), maxWidth);
        int step = StardewFonts.lineHeight(textFont) + ui(12);
        if (lines.size() * step - ui(12) > maxHeight) {
            textFont = StardewFonts.small();
            lines = textFont.split(Component.literal(text), maxWidth);
            step = StardewFonts.lineHeight(textFont) + 1;
        }
        int lineY = y;
        for (net.minecraft.util.FormattedCharSequence line : lines) {
            graphics.drawString(textFont, line, x, lineY, color, false);
            lineY += step;
        }
    }

    private void drawButton(GuiGraphics graphics, Rect rect, String text, int mouseX, int mouseY) {
        CommonGuiTextures.drawTextureBoxNoShadow(graphics, rect.x(), rect.y(), rect.width(), rect.height(), s4);
        int color = rect.contains(mouseX, mouseY) ? 0xFF8B4F1B : 0xFF3F2A13;
        Component label = Component.literal(text);
        net.minecraft.client.gui.Font labelFont = com.stardew.craft.client.gui.common.sdv.SdvUi.fitting(
            label, rect.width() - ui(16), StardewFonts.dialogue(), StardewFonts.small());
        Component shown = com.stardew.craft.client.gui.common.GuiText.ellipsize(labelFont, label, rect.width() - ui(16));
        graphics.drawString(labelFont, shown, rect.x() + rect.width() / 2 - labelFont.width(shown) / 2,
            rect.y() + (rect.height() - StardewFonts.lineHeight(labelFont)) / 2, color, false);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button != 0) {
            return super.mouseClicked(mouseX, mouseY, button);
        }
        int mx = (int) mouseX;
        int my = (int) mouseY;

        if (starTokens <= 0) {
            if (noTokenOkButton.contains(mx, my)) {
                onClose();
                return true;
            }
            return true;
        }

        if (!colorChosen) {
            if (questionCancelButton.contains(mx, my)) {
                onClose();
                return true;
            }
            if (orangeButton.contains(mx, my)) {
                chooseColor(false);
                return true;
            }
            if (greenButton.contains(mx, my)) {
                chooseColor(true);
                return true;
            }
            return true;
        }

        if (cancelButton.contains(mx, my)) {
            onClose();
            return true;
        }
        if (leftButton.contains(mx, my)) {
            setWager(Math.max(1, inputWager() - 1));
            play(ModSounds.SMALL_SELECT.get(), 1.0F, 1.0F);
            return true;
        }
        if (rightButton.contains(mx, my)) {
            setWager(Math.min(starTokens, inputWager() + 1));
            play(ModSounds.SMALL_SELECT.get(), 1.0F, 1.0F);
            return true;
        }
        if (numberBox.contains(mx, my) && wagerInput != null) {
            setFocused(wagerInput);
            wagerInput.setFocused(true);
            return wagerInput.mouseClicked(mouseX, mouseY, button);
        }
        if (okButton.contains(mx, my)) {
            startSpin();
            return true;
        }
        return true;
    }

    private void chooseColor(boolean green) {
        colorChosen = true;
        choseGreen = green;
        setWager(Math.min(1, starTokens));
        play(ModSounds.SMALL_SELECT.get(), 1.0F, 1.0F);
    }

    private void startSpin() {
        wager = inputWager();
        if (wager <= 0 || wager > starTokens) {
            return;
        }
        PacketDistributor.sendToServer(new FairWheelWagerPayload(wager, choseGreen));
        onClose();
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (keyCode == 257 || keyCode == 335) {
            if (colorChosen && inputWager() > 0 && starTokens > 0) {
                startSpin();
                return true;
            }
        }
        if (wagerInput != null && wagerInput.visible
                && wagerInput.keyPressed(keyCode, scanCode, modifiers)) {
            return true;
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    @Override
    public boolean charTyped(char codePoint, int modifiers) {
        return wagerInput != null && wagerInput.visible && wagerInput.charTyped(codePoint, modifiers)
            || super.charTyped(codePoint, modifiers);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    private int ui(int sdvPx) {
        return Math.round(sdvPx / guiScale);
    }

    private int inputWager() {
        if (wagerInput == null || wagerInput.getValue().isBlank()) {
            return 0;
        }
        try {
            return Math.max(0, Math.min(starTokens, Integer.parseInt(wagerInput.getValue())));
        } catch (NumberFormatException ignored) {
            return 0;
        }
    }

    private void setWager(int value) {
        wager = Math.max(0, Math.min(starTokens, value));
        if (wagerInput != null) {
            wagerInput.setValue(String.valueOf(wager));
        }
    }

    private Rect rect(int sdvX, int sdvY, int sdvW, int sdvH) {
        return new Rect(ui(sdvX), ui(sdvY), ui(sdvW), ui(sdvH));
    }

    private void play(SoundEvent sound, float volume, float pitch) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player != null) {
            mc.player.playSound(sound, volume, pitch);
        }
    }

    private record Rect(int x, int y, int width, int height) {
        private static final Rect ZERO = new Rect(0, 0, 0, 0);

        boolean contains(int px, int py) {
            return px >= x && px < x + width && py >= y && py < y + height;
        }
    }
}
