package com.stardew.craft.client.gui;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;

import java.util.List;

/**
 * DialogueBox question layout (Game1 question dialogue): one dialogue box near the bottom of the
 * screen, the wrapped question, then one answer per row; the hovered answer gets the
 * (375,357,3,3) highlight. An optional item / sprite slot sits left of the question.
 */
public final class SdvQuestionPanel {
    public static final int WIDTH = 300, PAD = 14, ANSWER_INDENT = 20, ANSWER_GAP = 4;

    private SdvQuestionPanel() {}

    public static int questionWidth(boolean icon) {
        return WIDTH - PAD * 2 - (icon ? 40 : 0);
    }

    public static int answerHeight(Component answer) {
        return SdvFarmMenuScreen.wrappedHeight(answer, WIDTH - ANSWER_INDENT * 2 - 8) + 4;
    }

    public static int questionHeight(List<Component> question, boolean icon) {
        int height = 0;
        for (var line : question) height += SdvFarmMenuScreen.wrappedHeight(line, questionWidth(icon)) + 2;
        return Math.max(icon ? 34 : 0, height);
    }

    public static int height(List<Component> question, List<Component> answers, boolean icon) {
        int height = PAD + questionHeight(question, icon) + 8;
        for (var answer : answers) height += answerHeight(answer) + ANSWER_GAP;
        return height + PAD - ANSWER_GAP;
    }

    /** Y of the n-th answer row. */
    public static int answerY(List<Component> question, List<Component> answers, boolean icon, int y, int index) {
        int ay = y + PAD + questionHeight(question, icon) + 8;
        for (int i = 0; i < index; i++) ay += answerHeight(answers.get(i)) + ANSWER_GAP;
        return ay;
    }

    /** Box and question lines; colours per line (null → text colour). */
    public static void paint(GuiGraphics g, List<Component> question, List<Integer> colors, boolean icon, int x, int y, int h) {
        SdvFarmArt.dialogueBox(g, x, y, WIDTH, h);
        if (icon) SdvFarmArt.itemBox(g, x + PAD - 2, y + PAD - 2, 36, 36, false);
        var font = SdvFarmArt.font();
        int tx = x + PAD + (icon ? 40 : 0), ty = y + PAD;
        for (int i = 0; i < question.size(); i++) {
            int color = colors == null || i >= colors.size() || colors.get(i) == null ? SdvFarmArt.TEXT : colors.get(i);
            for (var line : font.split(question.get(i), questionWidth(icon))) {
                if (color == SdvFarmArt.TEXT) g.drawString(font, line, tx - 1, ty + 1, SdvFarmArt.SHADOW, false);
                g.drawString(font, line, tx, ty, color, false);
                ty += SdvFarmArt.lineHeight();
            }
            ty += 2;
        }
    }

    /** One answer row: highlight when hovered / focused, wrapped text. */
    public static void paintAnswer(GuiGraphics g, Component answer, int x, int y, int w, int h, boolean hovered, boolean active) {
        if (hovered && active) SdvFarmArt.highlight(g, x, y, w, h);
        var font = SdvFarmArt.font();
        int ty = y + 2;
        for (var line : font.split(answer, w - 8)) {
            g.drawString(font, line, x + 4, ty, active ? SdvFarmArt.TEXT : SdvFarmArt.MUTED, false);
            ty += SdvFarmArt.lineHeight();
        }
    }
}
