package com.stardew.craft.client.gui;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;

/**
 * AnimalQueryMenu body (384×512 px → 96×128 units, widened by 4/3 because text is drawn at
 * scale 1): portrait, floating name text box, dialogue box with age, hearts, care status and
 * the mood message; action buttons stand in a column right of the box.
 */
public final class SdvAnimalQueryPanel {
    public static final int WIDTH = 128, BOX_TOP = 46, MIN_HEIGHT = 126;

    private SdvAnimalQueryPanel() {}

    public record Content(CompoundTag portrait, int friendship, Component age, Component status, Component mood,
                          Component extra) {
        public Content(CompoundTag portrait, int friendship, Component age, Component status, Component mood) {
            this(portrait, friendship, age, status, mood, null);
        }
    }

    public static Component careStatus(boolean fed, Component pet) {
        var food = SdvFarmMenuScreen.ui(fed ? "fed" : "hungry");
        var combined = food.copy().append(" · ").append(pet);
        return SdvFarmArt.font().width(combined) <= WIDTH - 24 ? combined : food.copy().append("\n").append(pet);
    }

    public static int height(Content content) {
        int moodEnd = 83 + SdvFarmMenuScreen.wrappedHeight(content.status(), WIDTH - 24)
                + SdvFarmMenuScreen.wrappedHeight(content.mood(), WIDTH - 24);
        if (content.extra() != null) moodEnd += 3 + SdvFarmMenuScreen.wrappedHeight(content.extra(), WIDTH - 24);
        return Math.max(MIN_HEIGHT, moodEnd + 10);
    }

    public static int nameFieldX(int x) {
        return x + WIDTH / 2 - 40;
    }

    public static int nameFieldY(int y) {
        return y + 30;
    }

    /** Right-hand button column, measured from the box bottom like the original. */
    public static int columnX(int x) {
        return x + WIDTH + 1;
    }

    public static int moveY(int bottom) {
        return bottom - 74;
    }

    public static int sellY(int bottom) {
        return bottom - 58;
    }

    public static int reproY(int bottom) {
        return bottom - 40;
    }

    public static int okY(int bottom) {
        return bottom - 26;
    }

    public static void paint(GuiGraphics g, Content content, int x, int y, int h) {
        SdvFarmArt.portrait(g, content.portrait(), x + WIDTH / 2 - 24, y - 2, 48, 30, 1);
        SdvFarmArt.dialogueBox(g, x, y + BOX_TOP, WIDTH, h - BOX_TOP);
        var font = SdvFarmArt.font();
        SdvFarmArt.text(g, SdvFarmArt.ellipsize(content.age(), WIDTH - 24), x + 12, y + 58, SdvFarmArt.TEXT);
        SdvFarmArt.hearts(g, x + 24, y + 71, content.friendship());
        int ty = drawLines(g, content.status(), x, y + 80);
        ty = drawLines(g, content.mood(), x, ty + 3);
        if (content.extra() == null) return;
        ty += 3;
        for (var line : font.split(content.extra(), WIDTH - 24)) {
            g.drawString(font, line, x + 12, ty, SdvFarmArt.MUTED, false);
            ty += SdvFarmArt.lineHeight();
        }
    }

    private static int drawLines(GuiGraphics g, Component text, int x, int ty) {
        var font = SdvFarmArt.font();
        for (var line : font.split(text, WIDTH - 24)) {
            g.drawString(font, line, x + 11, ty + 1, SdvFarmArt.SHADOW, false);
            g.drawString(font, line, x + 12, ty, SdvFarmArt.TEXT, false);
            ty += SdvFarmArt.lineHeight();
        }
        return ty;
    }

    /** AnimalQueryMenu sell confirmation: centred dialogue box, question, price, OK / cancel inside. */
    public static final int CONFIRM_WIDTH = 176;

    public static int confirmHeight(Component warning) {
        return 76 + SdvFarmMenuScreen.wrappedHeight(warning, CONFIRM_WIDTH - 28);
    }

    public static void paintConfirm(GuiGraphics g, Component question, Component warning, int price,
                                    int cx, int top, int height, int screenWidth, int screenHeight) {
        g.fill(0, 0, screenWidth, screenHeight, 0xBF000000);
        int x = cx - CONFIRM_WIDTH / 2;
        SdvFarmArt.dialogueBox(g, x, top, CONFIRM_WIDTH, height);
        var font = SdvFarmArt.font();
        Component q = SdvFarmArt.ellipsize(question, CONFIRM_WIDTH - 28);
        SdvFarmArt.text(g, q, cx - font.width(q) / 2, top + 12, SdvFarmArt.TEXT);
        int ty = top + 12 + SdvFarmArt.lineHeight() + 4;
        for (var line : font.split(warning, CONFIRM_WIDTH - 28)) {
            g.drawString(font, line, cx - font.width(line) / 2, ty, SdvFarmArt.MUTED, false);
            ty += SdvFarmArt.lineHeight();
        }
        int mw = 17 + font.width(String.format(java.util.Locale.ROOT, "%,dg", price));
        SdvFarmArt.money(g, price, cx - mw / 2, ty + 3, SdvFarmArt.TEXT);
    }

    /** OK / cancel positions inside the confirmation box. */
    public static int confirmButtonsY(int top, int height) {
        return top + height - 26;
    }
}
