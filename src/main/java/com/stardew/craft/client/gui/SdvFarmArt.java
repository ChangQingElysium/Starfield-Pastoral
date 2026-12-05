package com.stardew.craft.client.gui;

import com.mojang.blaze3d.systems.RenderSystem;
import com.stardew.craft.client.font.StardewFonts;
import com.stardew.craft.client.gui.common.CommonGuiTextures;
import com.stardew.craft.client.gui.overnight.StardewGuiUtil;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

import java.util.Locale;

/**
 * Original Stardew menu pieces for the farm-animal and building screens.
 * Canvas units: one unit is one source sprite pixel (original screen pixels / 4);
 * every sprite is drawn at an integer scale.
 */
public final class SdvFarmArt {
    /** Game1.textColor (86,22,12) and Game1.textShadowDarkerColor (221,148,84). */
    public static final int TEXT = 0xFF56160C, SHADOW = 0xFFDD9454, MUTED = 0xFF7C4A2C, RED = 0xFFC8231B,
            GREEN = 0xFF2E7D1E, LIGHT = 0xFFFFFFFF;

    private static final ResourceLocation CURSORS = StardewGuiUtil.CURSORS;
    private static final ResourceLocation CURSORS2 = StardewGuiUtil.CURSORS2;
    private static final ResourceLocation CURSORS16 = StardewGuiUtil.CURSORS_1_6;
    private static final ResourceLocation TEXT_BOX =
            ResourceLocation.fromNamespaceAndPath("stardewcraft", "textures/gui/textbox_frame.png");

    /** A Cursors-family region and the size it occupies on the canvas. */
    public record Sprite(ResourceLocation texture, int textureWidth, int textureHeight,
                         int u, int v, int w, int h, int drawWidth, int drawHeight) {
        public void draw(GuiGraphics g, int x, int y) {
            g.blit(texture, x, y, drawWidth, drawHeight, u, v, w, h, textureWidth, textureHeight);
        }

        public void draw(GuiGraphics g, int x, int y, float r, float gr, float b, float a) {
            RenderSystem.enableBlend();
            RenderSystem.defaultBlendFunc();
            g.setColor(r, gr, b, a);
            draw(g, x, y);
            g.setColor(1, 1, 1, 1);
        }
    }

    private static Sprite cursors(int u, int v, int w, int h) {
        return new Sprite(CURSORS, StardewGuiUtil.CURSORS_WIDTH, StardewGuiUtil.CURSORS_HEIGHT, u, v, w, h, w, h);
    }

    /** 64×64 tiles of Cursors that IClickableMenu draws at scale 1 (16 canvas units). */
    private static Sprite cursorsTile(int index) {
        int u = index * 64 % StardewGuiUtil.CURSORS_WIDTH, v = index * 64 / StardewGuiUtil.CURSORS_WIDTH * 64;
        return new Sprite(CURSORS, StardewGuiUtil.CURSORS_WIDTH, StardewGuiUtil.CURSORS_HEIGHT, u, v, 64, 64, 16, 16);
    }

    public static final Sprite OK = cursorsTile(46), CANCEL = cursorsTile(47),
            SELL = cursors(0, 384, 16, 16), MOVE_HOME = cursors(16, 384, 16, 16),
            POND_EMPTY = cursors(32, 384, 16, 16), POND_NETTING = cursors(48, 384, 16, 16),
            REPRO_ON = cursors(128, 393, 9, 9), REPRO_OFF = cursors(137, 393, 9, 9),
            BUILD = cursors(366, 373, 16, 16), DEMOLISH = cursors(348, 372, 17, 17),
            MOVE_BUILDING = cursors(257, 284, 16, 16), UPGRADE = cursors(402, 328, 9, 13),
            BACK = cursors(352, 495, 12, 11), FORWARD = cursors(365, 495, 12, 11),
            UP = cursors(421, 459, 11, 12), DOWN = cursors(421, 472, 11, 12),
            RANDOM = cursors(381, 361, 10, 10), CLOSE = cursors(337, 494, 12, 12), CLOCK = cursors(410, 501, 9, 9),
            HEART_FULL = cursors(211, 428, 7, 6), HEART_EMPTY = cursors(218, 428, 7, 6),
            HEART_HALF = cursors(211, 428, 4, 6), REQUEST_ARROW = cursors(412, 495, 5, 4),
            CHECKBOX_ON = cursors(236, 425, 9, 9), CHECKBOX_OFF = cursors(227, 425, 9, 9),
            APPEARANCE = new Sprite(CURSORS2, StardewGuiUtil.CURSORS2_WIDTH, StardewGuiUtil.CURSORS2_HEIGHT,
                    96, 208, 16, 16, 16, 16),
            COIN = new Sprite(CURSORS16, StardewGuiUtil.CURSORS_1_6_WIDTH, StardewGuiUtil.CURSORS_1_6_HEIGHT,
                    241, 303, 14, 13, 14, 13);

    private SdvFarmArt() {}

    public static Font font() {
        return StardewFonts.small();
    }

    public static int lineHeight() {
        return StardewFonts.lineHeight(font());
    }

    // ── Frames ──────────────────────────────────────────────────────────────

    /** Game1.drawDialogueBox(drawOnlyBox) with the visual frame exactly at (x, y, w, h). */
    public static void dialogueBox(GuiGraphics g, int x, int y, int w, int h) {
        StardewGuiUtil.drawDialogueBoxFrame(g, x, y, w, h);
    }

    /** Game1.DrawBox: content rectangle; the frame straddles its edges by 8 units. */
    public static void box(GuiGraphics g, int x, int y, int w, int h) {
        CommonGuiTextures.drawMenuTile(g, x, y, w, h, 9);
        dialogueEdges(g, x - 8, y - 8, w + 16, h + 16);
    }

    private static void dialogueEdges(GuiGraphics g, int x, int y, int w, int h) {
        CommonGuiTextures.drawMenuTile(g, x, y, 16, 16, 0);
        CommonGuiTextures.drawMenuTile(g, x + w - 16, y, 16, 16, 3);
        CommonGuiTextures.drawMenuTile(g, x + w - 16, y + h - 16, 16, 16, 15);
        CommonGuiTextures.drawMenuTile(g, x, y + h - 16, 16, 16, 12);
        CommonGuiTextures.drawMenuTile(g, x + 16, y, Math.max(0, w - 32), 16, 2);
        CommonGuiTextures.drawMenuTile(g, x + 16, y + h - 16, Math.max(0, w - 32), 16, 14);
        // Overlap the straight section of each corner so fractional viewport rounding
        // cannot expose the world between the two separately drawn tiles.
        CommonGuiTextures.drawMenuTile(g, x, y + 15, 16, Math.max(0, h - 30), 8);
        CommonGuiTextures.drawMenuTile(g, x + w - 16, y + 15, 16, Math.max(0, h - 30), 11);
    }

    /** IClickableMenu.drawTextureBox with the default menuTexture (0,256,60,60) and its shadow. */
    public static void textureBox(GuiGraphics g, int x, int y, int w, int h) {
        StardewGuiUtil.drawTextureBox(g, x, y, w, h);
    }

    /** Cursors (384,373,18,18): the item / tooltip frame. */
    public static void itemBox(GuiGraphics g, int x, int y, int w, int h, boolean shadow) {
        CommonGuiTextures.drawTextureBox(g, x, y, w, h, 1, shadow);
    }

    /** Cursors (432,439,9,9): OptionsButton frame. */
    public static void buttonBox(GuiGraphics g, int x, int y, int w, int h, float tint) {
        StardewGuiUtil.drawTextureBoxTint(g, CURSORS, StardewGuiUtil.CURSORS_WIDTH, StardewGuiUtil.CURSORS_HEIGHT,
                432, 439, 9, 9, x, y, w, h, 1, false, tint, tint, tint, 1, 0);
    }

    /** Cursors (375,357,3,3): question-answer / option highlight. */
    public static void highlight(GuiGraphics g, int x, int y, int w, int h) {
        CommonGuiTextures.drawOptionHighlightBox(g, x, y, w, h, 1);
    }

    /** IClickableMenu.drawHorizontalPartition(small) */
    public static void partition(GuiGraphics g, int x, int y, int w) {
        StardewGuiUtil.drawHorizontalPartitionSmall(g, x, y, w, 0.25F);
    }

    /** LooseSprites/textBox, 48 px high → 12 units. */
    public static void textBox(GuiGraphics g, int x, int y, int w) {
        int edge = 4, h = 12;
        g.blit(TEXT_BOX, x, y, edge, h, 0, 0, 16, 48, 192, 48);
        g.blit(TEXT_BOX, x + edge, y, Math.max(0, w - edge * 2), h, 16, 0, 4, 48, 192, 48);
        g.blit(TEXT_BOX, x + w - edge, y, edge, h, 176, 0, 16, 48, 192, 48);
    }

    // ── Text ────────────────────────────────────────────────────────────────

    /** Utility.drawTextWithShadow at scale 1. */
    public static void text(GuiGraphics g, Component text, int x, int y, int color) {
        Font f = font();
        if (color == TEXT || color == MUTED) {
            g.drawString(f, text, x - 1, y + 1, SHADOW, false);
            g.drawString(f, text, x - 1, y, SHADOW, false);
            g.drawString(f, text, x, y + 1, SHADOW, false);
        }
        g.drawString(f, text, x, y, color, false);
    }

    public static Component ellipsize(Component text, int maxWidth) {
        Font f = font();
        String full = text.getString();
        if (f.width(full) <= maxWidth) return text;
        return Component.literal(f.plainSubstrByWidth(full, Math.max(0, maxWidth - f.width("…"))) + "…");
    }

    /** SpriteText.drawStringWithScrollBackground: left cap, stretched middle, right cap. */
    public static int scrollTitle(GuiGraphics g, Component title, int x, int y, int maxWidth) {
        Font f = font();
        Component shown = StardewFonts.bannerTitle(ellipsize(title, Math.max(8, maxWidth - 24)));
        int tw = f.width(shown);
        CommonGuiTextures.drawScrollBanner(g, x + 12, y, tw, 1);
        g.drawString(f, shown, x + 12, y + 5, 0xFFFFFFFF, false);
        return tw + 24;
    }

    public static int scrollTitleWidth(Component title, int maxWidth) {
        Font f = font();
        return f.width(StardewFonts.bannerTitle(ellipsize(title, Math.max(8, maxWidth - 24)))) + 24;
    }

    public static void scrollTitleCentered(GuiGraphics g, Component title, int centerX, int y, int maxWidth) {
        scrollTitle(g, title, centerX - scrollTitleWidth(title, maxWidth) / 2, y, maxWidth);
    }

    // ── Values ──────────────────────────────────────────────────────────────

    /** AnimalQueryMenu / AnimalPage: five hearts, 195 points each, with the 4-px half heart. */
    public static void hearts(GuiGraphics g, int x, int y, int friendship) {
        int love = Mth.clamp(friendship, 0, 1000);
        int half = love % 200 >= 100 ? love / 200 : -1;
        for (int i = 0; i < 5; i++) {
            (love <= (i + 1) * 195 ? HEART_EMPTY : HEART_FULL).draw(g, x + i * 8, y);
            if (half == i) HEART_HALF.draw(g, x + i * 8, y);
        }
    }

    /** Coin from Cursors_1_6 followed by the comma-grouped amount. */
    public static int money(GuiGraphics g, int amount, int x, int y, int color) {
        COIN.draw(g, x, y);
        Component value = Component.literal(String.format(Locale.ROOT, "%,dg", amount));
        text(g, value, x + 17, y + 2, color);
        return 17 + font().width(value);
    }

    /** DayTimeMoneyBox.drawMoneyBox: the 65×17 box with the maroon MoneyDial digits. */
    public static void moneyBox(GuiGraphics g, int x, int y, int money) {
        CommonGuiTextures.drawMoneyBox(g, x, y, 1);
        int value = Math.max(0, money);
        int[] digits = new int[8];
        for (int i = 7; i >= 0; i--) {
            digits[i] = value % 10;
            value /= 10;
        }
        boolean significant = false;
        for (int i = 0; i < 8; i++) {
            if (digits[i] > 0 || i == 7) significant = true;
            if (significant)
                CommonGuiTextures.drawMoneyDigitTint(g, x + 10 + i * 6, y + 6, digits[i], 1, 0.502f, 0f, 0f, 1f);
        }
    }

    // ── Sprites ─────────────────────────────────────────────────────────────

    public static boolean exists(ResourceLocation texture) {
        return texture != null && Minecraft.getInstance().getResourceManager().getResource(texture).isPresent();
    }

    /** Largest whole-number scale that fits (at least 1); larger art is clipped by the caller's box. */
    public static int integerScale(int sw, int sh, int boxW, int boxH) {
        if (sw <= 0 || sh <= 0) return 1;
        return Math.max(1, Math.min(boxW / sw, boxH / sh));
    }

    /** Draws a full texture centred in a box at an integer scale; clipped to the box. */
    public static void image(GuiGraphics g, ResourceLocation texture, int tw, int th,
                             int x, int y, int w, int h, int maxScale, boolean silhouette) {
        if (!exists(texture) || tw <= 0 || th <= 0) return;
        int s = Math.min(Math.max(1, maxScale), integerScale(tw, th, w, h));
        int dx = x + (w - tw * s) / 2, dy = y + (h - th * s) / 2;
        boolean clip = tw * s > w || th * s > h;
        if (clip) g.enableScissor(x, y, x + w, y + h);
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        if (silhouette) g.setColor(0, 0, 0, 0.4F);
        g.blit(texture, dx, dy, tw * s, th * s, 0, 0, tw, th, tw, th);
        g.setColor(1, 1, 1, 1);
        if (clip) g.disableScissor();
    }

    /** PurchaseAnimalsMenu shop icon (32×16) for a catalog row. */
    public static void shopIcon(GuiGraphics g, CompoundTag row, int x, int y, int w, int h, boolean locked) {
        var display = com.stardew.craft.api.v1.agriculture.StardewAnimalPurchaseDisplays.display(row.getString("Species"));
        ResourceLocation texture = display == null ? ResourceLocation.tryParse(row.getString("Texture")) : display.texture();
        int tw = display == null ? row.getInt("TextureWidth") : display.textureWidth();
        int th = display == null ? row.getInt("TextureHeight") : display.textureHeight();
        if (!exists(texture) || tw <= 0 || th <= 0) {
            texture = ResourceLocation.parse("stardewcraft:textures/gui/animal_query/icon_white_chicken.png");
            tw = th = 32;
        }
        image(g, texture, tw, th, x, y, w, h, 1, locked);
    }

    /** AnimalPage portrait (32×28 or 16×16); falls back to the shop icon. */
    public static void portrait(GuiGraphics g, CompoundTag row, int x, int y, int w, int h, int maxScale) {
        String species = row.getString("Species");
        int colon = species.indexOf(':');
        String path = colon >= 0 ? species.substring(colon + 1) : species;
        if (path.equals("white_cow")) path = "cow";
        boolean baby = row.getBoolean("Baby") && !path.equals("dinosaur");
        boolean compact = path.contains("chicken") || path.equals("duck") || path.equals("rabbit") || path.equals("dinosaur");
        ResourceLocation sprite = ResourceLocation.tryParse(
                "stardewcraft:textures/gui/common/animal_page_sprite_" + path + (baby ? "_baby" : "") + ".png");
        if (exists(sprite)) image(g, sprite, compact ? 16 : 32, compact ? 16 : 28, x, y, w, h, maxScale, false);
        else shopIcon(g, row, x, y, w, h, false);
    }

    /** Building art at an integer scale, clipped to the viewer. */
    public static boolean building(GuiGraphics g, String id, int x, int y, int w, int h) {
        ResourceLocation key = ResourceLocation.tryParse(id);
        if (key == null) return false;
        String path = key.getPath();
        int tier = 1, split = path.lastIndexOf("_upgrade_");
        if (split >= 0) {
            try {
                tier = Integer.parseInt(path.substring(split + 9));
                path = path.substring(0, split);
            } catch (NumberFormatException ignored) {
            }
        }
        var binding = com.stardew.craft.api.v1.building.StardewBuildingFamilies.find(
                ResourceLocation.fromNamespaceAndPath(key.getNamespace(), path));
        var display = binding.isEmpty() ? null : binding.get().displays().get(tier);
        if (display != null) {
            image(g, display.texture(), display.width(), display.height(), x, y, w, h, 1, false);
            return true;
        }
        if (!key.getNamespace().equals("stardewcraft")) return false;
        String name = key.getPath();
        int bw, bh, tw, th;
        if (name.startsWith("coop")) { bw = 96; bh = 112; tw = 96; th = 128; }
        else if (name.startsWith("barn")) { bw = 112; bh = 112; tw = 112; th = 128; }
        else if (name.equals("silo")) { bw = 48; bh = 128; tw = 48; th = 128; }
        else if (name.equals("fish_pond")) { bw = 80; bh = 112; tw = 160; th = 176; }
        else return false;
        ResourceLocation texture = ResourceLocation.fromNamespaceAndPath("stardewcraft", "textures/gui/robin_buildings/" + name + ".png");
        if (!exists(texture)) return false;
        int dx = x + (w - bw) / 2, dy = y + (h - bh) / 2;
        g.enableScissor(x, y, x + w, y + h);
        g.pose().pushPose();
        g.pose().translate(dx, dy, 0);
        if (name.equals("fish_pond")) {
            // FishPond.drawInMenu: tinted water, rim, ripple and the raised net are separate layers.
            g.pose().translate(0, 32, 0);
            g.setColor(60 / 255f, 126 / 255f, 150 / 255f, 1);
            g.blit(texture, 0, 0, 0, 80, 80, 80, tw, th);
            g.setColor(1, 1, 1, 1);
            g.blit(texture, 0, 0, 0, 0, 80, 80, tw, th);
            g.blit(texture, 16, 12, 16, 160, 48, 7, tw, th);
            g.blit(texture, 0, -32, 80, 0, 80, 48, tw, th);
        } else {
            g.blit(texture, 0, 0, 0, 0, bw, bh, tw, th);
            if (name.startsWith("coop")) g.blit(texture, 32, 96, 0, 112, 16, 16, tw, th);
            if (name.startsWith("barn")) {
                int doorX = name.equals("barn") ? 48 : 64;
                g.blit(texture, doorX, 84, 0, 112, 32, 12, tw, th);
                g.blit(texture, doorX, 96, 0, 112, 32, 16, tw, th);
            }
        }
        g.pose().popPose();
        g.disableScissor();
        return true;
    }

    public static String buildingArtId(ResourceLocation family, int tier) {
        return family + (tier > 1 ? "_upgrade_" + tier : "");
    }
}
