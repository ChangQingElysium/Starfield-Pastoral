package com.stardew.craft.client.gui.common;

import com.stardew.craft.client.font.StardewFonts;
import com.stardew.craft.client.gui.StardewCollectivePauseScreen;
import com.stardew.craft.network.payload.SleepConfirmChoicePayload;
import com.stardew.craft.sound.ModSounds;
import net.minecraft.Util;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvent;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import com.stardew.craft.port.net.neoforged.neoforge.network.PacketDistributor;

import java.util.ArrayList;
import java.util.List;

@OnlyIn(Dist.CLIENT)
@SuppressWarnings("null")
public class StardewConfirmDialogScreen extends Screen implements StardewCollectivePauseScreen, StardewGuiContentSize, com.stardew.craft.port.PortScreen {
    private final StardewQuestionDialogSpec spec;
    private final boolean dialogueContinuation;
    private StardewRenderMapping mapping;

    private int selected = -1;
    private int lastMouseX = Integer.MIN_VALUE;
    private int lastMouseY = Integer.MIN_VALUE;
    private boolean resolved;
    private int boxX;
    private int boxDrawY;
    private int boxWidth;
    private int boxHeight;
    private int questionHeight;
    private final List<WrappedResponse> wrappedResponses = new ArrayList<>();
    private boolean transitioning = true;
    private boolean transitioningBigger = true;
    private long transitionElapsedMs;
    private net.minecraft.resources.ResourceLocation illustration;
    private int illustrationWidth, illustrationHeight;
    private java.util.function.BiPredicate<Integer,Integer> illustrationChoice;
    public void confirmOnIllustration(java.util.function.BiPredicate<Integer,Integer> hit) {
        illustrationChoice = hit;
    }

    public void withIllustration(net.minecraft.resources.ResourceLocation texture, int width, int height) {
        illustration=texture;
        illustrationWidth=width;
        illustrationHeight=height;
    }

    private boolean typeQuestion;
    private long questionMs;
    private int visibleChars;

    public StardewConfirmDialogScreen withTypedQuestion() {
        typeQuestion = true;
        return this;
    }

    private boolean revealingQuestion() {
        return typeQuestion && visibleChars < getCurrentString().length();
    }

    private boolean finishQuestion() {
        if (!revealingQuestion()) return false;
        visibleChars = getCurrentString().length();
        playUiSound(ModSounds.DIALOGUE_CHARACTER_CLOSE.get(), 1.0f, 1.0f);
        return true;
    }
    private int transitionX;
    private int transitionY;
    private int transitionWidth;
    private int transitionHeight;
    private int pendingAnswerIndex = -1;
    private long lastUpdateMs;
    private long lastRenderMs;
    private boolean openingSoundPlayed;
    private int safetyTimer = 750;

    private record WrappedResponse(Component original, List<net.minecraft.util.FormattedCharSequence> lines, int lineHeight) {
    }

    private StardewConfirmDialogScreen(StardewQuestionDialogSpec spec, boolean dialogueContinuation) {
        super(spec.question());
        this.spec = spec;
        this.dialogueContinuation = dialogueContinuation;
        this.selected = spec.defaultSelectedIndex();
    }

    public static StardewConfirmDialogScreen createQuestionDialog(StardewQuestionDialogSpec spec) {
        return new StardewConfirmDialogScreen(spec, false);
    }

    /** Continues an NPC dialogue question without replaying DialogueBox's opening cue. */
    static StardewConfirmDialogScreen createDialogueContinuation(StardewQuestionDialogSpec spec) {
        return new StardewConfirmDialogScreen(spec, true);
    }

    public static StardewConfirmDialogScreen createSleepConfirm(int currentMinute, boolean tent) {
        return createQuestionDialog(
            StardewQuestionDialogSpec.of(
                Component.translatable(tent ? "stardewcraft.tent.sleep" : "stardewcraft.sleep.confirm.message"),
                List.of(
                    Component.translatable("stardewcraft.sleep.confirm.yes"),
                    Component.translatable("stardewcraft.sleep.confirm.no")
                ),
                index -> {
                    if (index == 0) {
                        com.stardew.craft.cutscene.runtime.EventScreenFade.startFadeToBlack(12);
                    }
                    PacketDistributor.sendToServer(new SleepConfirmChoicePayload(index == 0, currentMinute));
                    // 确认后关闭对话框；服务端会调用 startSleeping → 客户端自动弹出原版 InBedChatScreen
                },

                -1
            )
        );
    }

    private void playUiSound(SoundEvent sound, float volume, float pitch) {
        if (this.minecraft != null) {
            this.minecraft.getSoundManager().play(SimpleSoundInstance.forUI(sound, volume, pitch));
        }
    }

    private void playOpeningSound() {
        playUiSound(ModSounds.BREATHIN.get(), 1.0f, 1.0f);
    }

    private void playHoverSound() {
        playUiSound(ModSounds.COWBOY_GUNSHOT.get(), 1.0f, 1.0f);
    }

    private void playDecisionSound() {
        playUiSound(ModSounds.SMALL_SELECT.get(), 1.0f, 1.0f);
        playUiSound(ModSounds.BREATHOUT.get(), 1.0f, 1.0f);
    }

    private float guiScale() {
        return (float) StardewGuiViewport.REFERENCE_SCALE;
    }

    private int px(int stardewPixels) {
        return (mapping == null) ? Math.round(stardewPixels / guiScale()) : mapping.ui(stardewPixels);
    }

    private int measureWrappedHeight(List<net.minecraft.util.FormattedCharSequence> lines) {
        int lineCount = Math.max(1, lines.size());
        return lineCount * scaledLineHeight();
    }

    private String getCurrentString() {
        return spec.question().getString();
    }

    private boolean isQuestionBlank() {
        return getCurrentString().isBlank();
    }

    private int getQuestionWrapWidth() {
        return Math.max(1, boxWidth - px(16));
    }

    private int unscaledWrapWidth(int guiWidth) {
        return Math.max(1, Math.round(guiWidth / textScale()));
    }

    private List<net.minecraft.util.FormattedCharSequence> wrap(Component text, int guiWidth) {
        return dialogueTextFont().split(text, unscaledWrapWidth(guiWidth));
    }

    private void recomputeLayout() {
        mapping = new StardewRenderMapping(this.width, this.height, guiScale());
        boxWidth = px(spec.dialogWidth());
        int questionWrapWidth = getQuestionWrapWidth();
        questionHeight = isQuestionBlank() ? 0 : measureWrappedHeight(wrap(spec.question(), questionWrapWidth));

        wrappedResponses.clear();
        int totalHeight = questionHeight;
        for (Component response : spec.responses()) {
            List<net.minecraft.util.FormattedCharSequence> lines = wrap(response, boxWidth);
            int responseHeight = measureWrappedHeight(lines);
            wrappedResponses.add(new WrappedResponse(response, lines, responseHeight));
            totalHeight += responseHeight + px(16);
        }
        totalHeight += px(40);
        boxHeight = totalHeight;

        boxX = mapping.centerX(boxWidth);
        boxDrawY = mapping.bottomY(boxHeight, spec.dialogBottomMargin());
    }

    @Override public int minimumCanvasWidth() { return boxWidth + px(128); }
    @Override public int minimumCanvasHeight() { return boxHeight + px(spec.dialogBottomMargin() + 80 + (illustrationChoice == null ? 0 : illustrationHeight * 4)); }

    private int optionStartY() {
        if (isQuestionBlank()) {
            return boxDrawY + px(12);
        }
        return boxDrawY + questionHeight + px(48);
    }

    private int optionRowHeight(int index) {
        return wrappedResponses.get(index).lineHeight() + px(16);
    }

    private int optionAt(double mouseX, double mouseY) {
        int y = optionStartY();
        for (int i = 0; i < wrappedResponses.size(); i++) {
            int rowHeight = optionRowHeight(i);
            if (mouseX >= boxX + px(8) && mouseX <= boxX + boxWidth - px(8) && mouseY >= y - px(8) && mouseY < y + rowHeight - px(8)) {
                return i;
            }
            y += rowHeight;
        }
        return -1;
    }

    private void drawWrappedLeftAligned(GuiGraphics graphics, List<net.minecraft.util.FormattedCharSequence> lines, int x, int y, int color) {
        int drawY = y;
        Font textFont = dialogueTextFont();
        float scale = textScale();
        for (net.minecraft.util.FormattedCharSequence line : lines) {
            SdvFontAdapter.draw(
                    graphics, textFont, line, x, drawY, scale, color, SdvFontAdapter.Style.SPRITE_TEXT);
            drawY += scaledLineHeight();
        }
    }

    // Code-level port of Stardew DialogueBox.drawBox for question dialogues.
    private void drawQuestionBoxFrame(GuiGraphics graphics, int xPos, int yPos, int frameWidth, int frameHeight) {
        CommonGuiTextures.drawDialogueQuestionFill(graphics, xPos, yPos, frameWidth, frameHeight);

        CommonGuiTextures.drawDialogueQuestionTop(graphics, xPos, yPos - px(20), frameWidth, px(24));
        CommonGuiTextures.drawDialogueQuestionBottom(graphics, xPos + px(12), yPos + frameHeight, Math.max(0, frameWidth - px(20)), px(32));
        CommonGuiTextures.drawDialogueQuestionLeft(graphics, xPos - px(32), yPos + px(24), px(32), Math.max(0, frameHeight - px(28)));
        CommonGuiTextures.drawDialogueQuestionRight(graphics, xPos + frameWidth, yPos, px(28), frameHeight);

        float s4 = mapping.s4();
        CommonGuiTextures.drawDialogueQuestionCornerTl(graphics, xPos - px(44), yPos - px(28), s4);
        CommonGuiTextures.drawDialogueQuestionCornerTr(graphics, xPos + frameWidth - px(8), yPos - px(28), s4);
        CommonGuiTextures.drawDialogueQuestionCornerBr(graphics, xPos + frameWidth - px(8), yPos + frameHeight - px(8), s4);
        CommonGuiTextures.drawDialogueQuestionCornerBl(graphics, xPos - px(44), yPos + frameHeight - px(4), s4);
    }

    @Override
    protected void init() {
        super.init();
        recomputeLayout();
        lastUpdateMs = Util.getMillis();
        lastRenderMs = Util.getMillis();
        if (dialogueContinuation) {
            transitioning = false;
            openingSoundPlayed = true;
            safetyTimer = 0;
        } else {
            safetyTimer = 750;
        }
    }

    private void updateTransition(long elapsedMs) {
        if (!transitioning) {
            return;
        }

        transitionElapsedMs += elapsedMs;
        // DialogueBox.update grows by six source pixels of total width per millisecond.
        double openFraction = Math.min(1, transitionElapsedMs * 6.0 / (Math.max(1, boxWidth) * guiScale()));
        double size = transitioningBigger ? openFraction : 1 - openFraction;
        transitionWidth = (int) Math.round(boxWidth * size);
        transitionHeight = (int) Math.round(boxHeight * size);
        transitionX = boxX + (boxWidth - transitionWidth) / 2;
        transitionY = boxDrawY + (boxHeight - transitionHeight) / 2;
        if (transitioningBigger && !openingSoundPlayed && transitionWidth > 0) {
            openingSoundPlayed = true;
            playOpeningSound();
        }
        if (openFraction < 1) return;
        transitioning = false;
        if (!transitioningBigger) {
            if (this.minecraft != null && this.minecraft.screen == this) this.minecraft.setScreen(null);
            if (!resolved && pendingAnswerIndex >= 0) {
                resolved = true;
                spec.onAnswer().accept(pendingAnswerIndex);
            }
        }
    }

    @Override
    public void tick() {
        recomputeLayout();
        long now = Util.getMillis();
        long elapsed = Math.max(0L, now - lastUpdateMs);
        lastUpdateMs = now;

        if (safetyTimer > 0) {
            safetyTimer -= (int) elapsed;
        }

    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        recomputeLayout();
        long now = Util.getMillis();
        long renderElapsed = Math.max(0L, now - lastRenderMs);
        lastRenderMs = now;
        if (!transitioning && revealingQuestion()) {
            questionMs += renderElapsed;
            int count = Math.min(getCurrentString().length(), (int)(Math.max(0, questionMs - 60) / 30));
            if (count > visibleChars) {
                visibleChars = count;
                playUiSound(revealingQuestion() ? ModSounds.DIALOGUE_CHARACTER.get()
                        : ModSounds.DIALOGUE_CHARACTER_CLOSE.get(), 1.0f, 1.0f);
            }
        }
        updateTransition(renderElapsed);

        if (transitioning) {
            if (transitionWidth > 0 && transitionHeight > 0) {
                drawQuestionBoxFrame(graphics, transitionX, transitionY, transitionWidth, transitionHeight);
            }
            return;
        }

        if (!revealingQuestion() && (mouseX != lastMouseX || mouseY != lastMouseY)) {
            lastMouseX = mouseX;
            lastMouseY = mouseY;
            int hoverIndex = optionAt(mouseX, mouseY);
            if (hoverIndex >= 0 && hoverIndex != selected) {
                playHoverSound();
                selected = hoverIndex;
            }
        }

        drawQuestionBoxFrame(graphics, boxX, boxDrawY, boxWidth, boxHeight);
        float s4 = mapping.s4();
        CommonGuiTextures.drawQuestionExclamation16(graphics, boxX + boxWidth - px(72), boxDrawY - px(88), s4);
        int arrowFrame = (int) ((System.currentTimeMillis() % 900L) / 150L);
        CommonGuiTextures.drawQuestionArrow16(graphics, boxX + boxWidth - px(52), boxDrawY - px(72), arrowFrame, s4);

        if (illustration != null) {
            int w=px(illustrationWidth*4), h=px(illustrationHeight*4);
            graphics.blit(illustration,boxX+(boxWidth-w)/2,boxDrawY-h-px(28),w,h,
                    0,0,illustrationWidth,illustrationHeight,illustrationWidth,illustrationHeight);
        }
        int textX = boxX + px(8);
        if (!isQuestionBlank()) {
            List<net.minecraft.util.FormattedCharSequence> questionLines = wrap(revealingQuestion() ? Component.literal(getCurrentString().substring(0, visibleChars)) : spec.question(), getQuestionWrapWidth());
            drawWrappedLeftAligned(graphics, questionLines, textX, boxDrawY + px(12), 0xFFFFFFFF);
        }

        if (revealingQuestion()) return;
        int responseY = optionStartY();
        for (int i = 0; i < wrappedResponses.size(); i++) {
            WrappedResponse response = wrappedResponses.get(i);
            if (i == selected) {
                CommonGuiTextures.drawOptionHighlightBox(
                    graphics,
                    boxX + px(4),
                    responseY - px(8),
                    boxWidth - px(8),
                    response.lineHeight() + px(16),
                    s4);
            }

            float alpha = (selected == i) ? 1.0f : 0.6f;
            graphics.setColor(alpha, alpha, alpha, 1.0f);
            drawWrappedLeftAligned(graphics, response.lines(), textX, responseY, 0xFFFFFFFF);
            graphics.setColor(1.0f, 1.0f, 1.0f, 1.0f);
            responseY += response.lineHeight() + px(16);
        }
    }

    private Font dialogueTextFont() {
        return StardewFonts.spriteText();
    }

    private String languageCode() {
        return this.minecraft == null
                ? "en_us"
                : this.minecraft.getLanguageManager().getSelected();
    }

    /**
     * DialogueBox draws with SpriteText. Integer-scale policy: the authored SpriteText is drawn at its native
     * size (pose scale 1, 4/3 of the source size); wrapping, pagination and box sizes all follow from this.
     */
    private float textScale() {
        return 1.0F;
    }

    private int scaledLineHeight() {
        return SdvFontAdapter.nativeLineStep(SdvFontAdapter.Style.SPRITE_TEXT);
    }

    private void submitDecision(int index) {
        if (resolved || transitioning || pendingAnswerIndex >= 0) {
            return;
        }
        pendingAnswerIndex = index;
        playDecisionSound();
        transitioning = true;
        transitioningBigger = false;
        transitionElapsedMs = 0;
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (transitioning || pendingAnswerIndex >= 0) {
            return true;
        }
        if (button == 0) {
            if (finishQuestion()) return true;
            if (safetyTimer > 0) {
                return true;
            }
            if (illustrationChoice != null) {
                int w = px(illustrationWidth * 4), h = px(illustrationHeight * 4);
                double x = mouseX - (boxX + (boxWidth - w) / 2), y = mouseY - (boxDrawY - h - px(28));
                if (x >= 0 && x < w && y >= 0 && y < h
                        && illustrationChoice.test((int)(x * illustrationWidth / w), (int)(y * illustrationHeight / h))) {
                    submitDecision(0);
                    return true;
                }
            }
            int hit = optionAt(mouseX, mouseY);
            if (hit >= 0) {
                submitDecision(hit);
                return true;
            }
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (transitioning || pendingAnswerIndex >= 0) {
            return true;
        }
        if (revealingQuestion()) {
            if (keyCode == 257 || keyCode == 32 || keyCode == 335 || keyCode == 89 || keyCode == 78 || keyCode == 256) finishQuestion();
            return true;
        }
        if (safetyTimer > 0) {
            return true;
        }
        if (keyCode == 265 || keyCode == 264 || keyCode == 263 || keyCode == 262) {
            int previous = selected;
            if (selected < 0) {
                selected = 0;
            } else {
                int delta = (keyCode == 265 || keyCode == 263) ? -1 : 1;
                selected = Math.floorMod(selected + delta, spec.responses().size());
            }
            if (selected != previous) {
                playUiSound(ModSounds.SHINY4.get(), 1.0f, 1.0f);
            }
            return true;
        }

        // Y hotkey mirrors vanilla createYesNoResponses behavior for the first response.
        if (keyCode == 89) {
            submitDecision(0);
            return true;
        }

        // Escape/N maps to the last response in vanilla yes-no dialogs.
        if (keyCode == 78 || keyCode == 256) {
            submitDecision(spec.responses().size() - 1);
            return true;
        }

        if (keyCode == 257 || keyCode == 32 || keyCode == 335) {
            submitDecision((selected >= 0) ? selected : 0);
            return true;
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
