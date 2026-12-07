package com.stardew.craft.client.gui.archive;

import com.mojang.blaze3d.platform.Lighting;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.stardew.craft.StardewCraft;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Property;
import net.minecraftforge.client.model.data.ModelData;

import java.util.List;
import java.util.Locale;

/** Component kit of the approved archive style (v4): page, plaque, card, slot, well, chip, check, bar, text. */
public final class ArchiveKit {
    public static final int CARD_TITLE = 17;

    public final GuiGraphics g;
    public final ArchiveTheme theme;
    public final Font font;
    /** Lowest y anything has been drawn to on this page so far (cards, text, slots); sizes the scroll area. */
    public int bottom;

    /** Gap between stacked cards. */
    public static final int GAP = 4;

    /** An item drawn on the page, in content coordinates, for hover tooltips and R/U clicks. */
    public record Hot(int x, int y, int size, ItemStack stack) {}

    public final List<Hot> hots = new java.util.ArrayList<>();

    /** A clickable control drawn on the page (content coordinates), e.g. the spoiler eye. */
    public record Button(int x, int y, int w, int h, String id) {}

    public final List<Button> buttons = new java.util.ArrayList<>();
    /** Card heights measured last frame (by draw order) and this frame; cards size themselves to their content. */
    private final java.util.Map<Integer, Integer> memo;
    public final java.util.Map<Integer, Integer> measured = new java.util.HashMap<>();
    private final java.util.ArrayDeque<int[]> open = new java.util.ArrayDeque<>();
    private int cardIndex;

    public ArchiveKit(GuiGraphics graphics, ArchiveTheme theme) {
        this(graphics, theme, new java.util.HashMap<>());
    }

    public ArchiveKit(GuiGraphics graphics, ArchiveTheme theme, java.util.Map<Integer, Integer> memo) {
        this.g = graphics;
        this.theme = theme;
        this.memo = memo;
        // Minecraft's own pixel font, as in the v5 frame: its glyphs land on whole screen pixels at every GUI scale
        // (user's call, 2026-12-06, after the Stardew fonts blurred when sized to the frame).
        this.font = net.minecraft.client.Minecraft.getInstance().font;
        this.textScale = 1f;
        this.textLift = 0f;
        this.lineRatio = 1f;
    }

    /**
     * Opens a card whose height follows its content: draws it at last frame's measured height and returns the y of
     * its first content row. Pair with {@link #close(int)}.
     */
    public int open(int x, int y, int w, ResourceLocation icon, int iconW, int iconH, Component label, Component right) {
        return open(x, y, w, icon, iconW, iconH, label, right, null);
    }

    /** As {@link #open}, with the spoiler eye at the right end of the title row (on = everything shown). */
    public int open(int x, int y, int w, ResourceLocation icon, int iconW, int iconH, Component label, Component right, Boolean spoilerEye) {
        int index = cardIndex++;
        open.push(new int[]{index, y});
        return card(x, y, w, memo.getOrDefault(index, CARD_TITLE + 12), icon, iconW, iconH, label, right, spoilerEye);
    }

    /** Closes the innermost open card at contentBottom (the y after its last row); returns the next card's y. */
    public int close(int contentBottom) {
        int[] c = open.pop();
        int h = Math.max(CARD_TITLE + 4, contentBottom - c[1]);
        measured.put(c[0], h);
        bottom = Math.max(bottom, c[1] + h + 1);
        return c[1] + h + 1 + GAP;
    }

    /** Width of the label column for these labels. */
    public int labelColumn(List<Component> labels) {
        int w = 0;
        for (Component label : labels) if (label != null) w = Math.max(w, width(label));
        return w + 8;
    }

    /**
     * v5 rows(): banded label / value rows inside a card of width w at x; values wrap onto as many lines as they need.
     * Returns the y after the rows.
     */
    public int rows(int x, int y, int w, List<Component[]> rows) {
        List<Component> labels = new java.util.ArrayList<>();
        for (Component[] row : rows) labels.add(row[0]);
        int lab = labelColumn(labels);
        int vx = x + 4 + lab, vw = x + w - 4 - vx;
        for (int i = 0; i < rows.size(); i++) {
            Component[] row = rows.get(i);
            int lines = row[1] == null ? 1 : Math.max(1, split(row[1], vw).size());
            int h = 12 + Math.round(10 * lineRatio) * (lines - 1);
            if (i % 2 == 1) g.fill(x + 1, y - 2, x + w - 1, y + h - 3, theme.colour("strip"));
            if (row[0] != null) text(row[0], x + 4, y, theme.sub());
            if (row[1] != null) wrap(row[1], vx, y, vw, theme.txt(), lines, 10);
            y += h;
        }
        return y;
    }

    /** A tag to lay out with {@link #chips}. */
    public record Chip(Component label, ResourceLocation icon, int iconW, int iconH) {
        public Chip(Component label) { this(label, null, 0, 0); }
    }

    public int chipWidth(Chip chip) {
        return width(chip.label()) + 5 + (chip.icon() == null ? 0 : chip.iconW() + 1);
    }

    /** Flows chips from x to maxX, wrapping to new 14-high lines; returns the y below the last line. */
    public int chips(int x, int y, int maxX, List<Chip> chips, int colour) {
        int cx = x;
        for (Chip chip : chips) {
            int w = chipWidth(chip);
            if (cx > x && cx + w > maxX) {
                cx = x;
                y += 14;
            }
            chip(cx, y, chip.label(), chip.icon(), chip.iconW(), chip.iconH(), colour, false);
            cx += w + 2;
        }
        return chips.isEmpty() ? y : y + 12;
    }

    /** Height {@link #chips} would take. */
    public int chipsHeight(int x, int maxX, List<Chip> chips) {
        if (chips.isEmpty()) return 0;
        int cx = x, lines = 1;
        for (Chip chip : chips) {
            int w = chipWidth(chip);
            if (cx > x && cx + w > maxX) {
                cx = x;
                lines++;
            }
            cx += w + 2;
        }
        return 12 + 14 * (lines - 1);
    }

    /** An item without a frame, cycling through the choices once a second. */
    public void itemCycle(List<ItemStack> stacks, int x, int y) {
        if (stacks.isEmpty()) return;
        item(stacks.get((int) ((System.currentTimeMillis() / 1000L) % stacks.size())), x, y, 1f);
    }

    /** Banding for row i of height h starting at text line y. */
    public void band(int x, int y, int w, int row, int h) {
        if (row % 2 == 1) g.fill(x + 1, y - 2, x + w - 1, y + h - 3, theme.colour("strip"));
    }

    /** A framed slot with an item (cycling through the choices once a second) and its count. */
    public void slotItems(List<ItemStack> stacks, int x, int y) {
        slot(x, y, 18);
        if (stacks.isEmpty()) return;
        ItemStack stack = stacks.get((int) ((System.currentTimeMillis() / 1000L) % stacks.size()));
        item(stack, x + 1, y + 1, 1f);
    }

    public static ResourceLocation gui(String path) {
        return new ResourceLocation(StardewCraft.MODID, "textures/gui/" + path);
    }

    public void sprite(String name, int x, int y, int w, int h) {
        var id = theme.sprite(name);
        var texture = new ResourceLocation(id.getNamespace(), "textures/gui/sprites/" + id.getPath() + ".png");
        var sprite = spriteLayout(name);
        if (sprite.left == 0 && sprite.top == 0 && sprite.right == 0 && sprite.bottom == 0) {
            g.blit(texture, x, y, w, h, 0, 0, sprite.width, sprite.height, sprite.width, sprite.height);
            return;
        }
        int left = Math.min(sprite.left, w / 2), right = Math.min(sprite.right, w / 2);
        int top = Math.min(sprite.top, h / 2), bottom = Math.min(sprite.bottom, h / 2);
        int[] dx = {x, x + left, x + w - right, x + w};
        int[] dy = {y, y + top, y + h - bottom, y + h};
        int[] sx = {0, sprite.left, sprite.width - sprite.right, sprite.width};
        int[] sy = {0, sprite.top, sprite.height - sprite.bottom, sprite.height};
        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 3; col++) {
                int sourceW = sx[col + 1] - sx[col], sourceH = sy[row + 1] - sy[row];
                int destW = dx[col + 1] - dx[col], destH = dy[row + 1] - dy[row];
                if (sourceW == 0 || sourceH == 0 || destW == 0 || destH == 0) continue;
                g.blit(texture, dx[col], dy[row], destW, destH, sx[col], sy[row],
                        sourceW, sourceH, sprite.width, sprite.height);
            }
        }
    }

    private record Sprite(int width, int height, int left, int top, int right, int bottom) {}

    private static Sprite spriteLayout(String name) {
        return switch (name) {
            case "arrow" -> new Sprite(8, 7, 0, 0, 0, 0);
            case "bar" -> new Sprite(8, 5, 1, 1, 1, 1);
            case "card" -> new Sprite(32, 32, 2, 14, 3, 3);
            case "check_off" -> new Sprite(10, 10, 0, 0, 0, 0);
            case "check_on" -> new Sprite(10, 10, 0, 0, 0, 0);
            case "chip" -> new Sprite(12, 12, 2, 2, 2, 2);
            case "chip_selected" -> new Sprite(12, 12, 2, 2, 2, 2);
            case "eye_closed" -> new Sprite(11, 9, 0, 0, 0, 0);
            case "eye_open" -> new Sprite(11, 9, 0, 0, 0, 0);
            case "head_unknown" -> new Sprite(11, 11, 0, 0, 0, 0);
            case "page" -> new Sprite(16, 16, 6, 6, 6, 6);
            case "plaque" -> new Sprite(32, 20, 3, 3, 3, 4);
            case "scroll_grip" -> new Sprite(3, 5, 0, 0, 0, 0);
            case "scroll_thumb" -> new Sprite(5, 12, 2, 3, 2, 3);
            case "scroll_track" -> new Sprite(5, 12, 2, 2, 2, 2);
            case "seal" -> new Sprite(18, 22, 0, 0, 0, 0);
            case "slot" -> new Sprite(18, 18, 3, 3, 3, 3);
            case "well" -> new Sprite(8, 8, 1, 1, 1, 1);
            case "well_paper" -> new Sprite(8, 8, 1, 1, 1, 1);
            default -> throw new IllegalArgumentException("Unknown archive sprite " + name);
        };
    }

    /** Blits a whole small texture at its own size or scaled into w×h. */
    public void icon(ResourceLocation texture, int x, int y, int texW, int texH, int w, int h) {
        g.blit(texture, x, y, w, h, 0, 0, texW, texH, texW, texH);
    }

    /** Blits the region (u, v, uw, vh) of a texture sheet scaled into w×h. */
    public void region(ResourceLocation texture, int x, int y, int w, int h, int u, int v, int uw, int vh, int texW, int texH) {
        g.blit(texture, x, y, w, h, u, v, uw, vh, texW, texH);
    }

    public void icon(ResourceLocation texture, int x, int y, int texW, int texH) {
        icon(texture, x, y, texW, texH, texW, texH);
    }

    public void page(int w, int h) {
        sprite("page", 0, 0, w, h);
    }

    public void plaque(int x, int y, int w, int h) {
        sprite("plaque", x, y, w, h);
    }

    /** v5 raised card: icon at native size in the 13-row title strip; returns y of the first content row. */
    public int card(int x, int y, int w, int h, ResourceLocation icon, int iconW, int iconH, Component label, Component right) {
        return card(x, y, w, h, icon, iconW, iconH, label, right, null);
    }

    public int card(int x, int y, int w, int h, ResourceLocation icon, int iconW, int iconH, Component label, Component right, Boolean spoilerEye) {
        sprite("card", x, y, w + 1, h + 1);
        if (spoilerEye != null) {
            sprite(spoilerEye ? "eye_open" : "eye_closed", x + w - 14, y + 2, 11, 9);
            buttons.add(new Button(x + w - 14, y + 2, 11, 9, "spoilers"));
            w -= 14;
        }
        bottom = Math.max(bottom, y + h + 1);
        int tx = x + 4;
        if (icon != null) {
            icon(icon, x + 3, y + 1 + (12 - iconH) / 2, iconW, iconH);
            tx = x + 6 + iconW;
        }
        int lw = text(label, tx, y + 3, theme.txt());
        if (right != null) {
            int room = x + w - 4 - (tx + lw + 6);
            if (room > 8) {
                if (width(right) <= room) rtext(right, x + w - 4, y + 3, theme.hint());
                else draw(ellipsised(right.getString(), 0, room), x + w - 4 - room, y + 3, theme.hint(), textScale);
            }
        }
        return y + CARD_TITLE;
    }

    /** Draws a texture at reduced alpha (unlit season tabs). */
    public void dimIcon(ResourceLocation texture, int x, int y, int texW, int texH, float alpha) {
        com.mojang.blaze3d.systems.RenderSystem.enableBlend();
        com.mojang.blaze3d.systems.RenderSystem.setShaderColor(1f, 1f, 1f, alpha);
        icon(texture, x, y, texW, texH);
        com.mojang.blaze3d.systems.RenderSystem.setShaderColor(1f, 1f, 1f, 1f);
    }

    public void seal(int x, int y) {
        sprite("seal", x, y, 18, 22);
    }

    public void slot(int x, int y, int size) {
        sprite("slot", x, y, size, size);
        bottom = Math.max(bottom, y + size);
    }

    public void well(int x, int y, int w, int h) {
        sprite("well", x, y, w, h);
    }

    public void wellPaper(int x, int y, int w, int h) {
        sprite("well_paper", x, y, w, h);
    }

    public void band(int x, int y, int w, int row) {
        if (row % 2 == 1) {
            g.fill(x + 1, y - 2, x + w - 1, y + 9, theme.colour("strip"));
        }
    }

    public void rule(int x, int y, int w) {
        g.fill(x, y, x + w, y + 1, theme.colour("rule"));
    }

    /** Small bevelled tag; returns its width. */
    public int chip(int x, int y, Component label, ResourceLocation icon, int iconW, int iconH, int colour, boolean selected) {
        int iw = icon == null ? 0 : iconW + 1;
        int w = width(label) + 5 + iw;
        sprite(selected ? "chip_selected" : "chip", x, y, w, 12);
        if (icon != null) {
            icon(icon, x + 3, y + (12 - iconH) / 2, iconW, iconH);
        }
        text(label, x + 3 + iw, y + 2, colour);
        return w;
    }

    public void check(int x, int y, boolean on) {
        sprite(on ? "check_on" : "check_off", x, y, 10, 10);
    }

    public void bar(int x, int y, int w, float fraction, int colour) {
        sprite("bar", x, y, w, 5);
        int fw = Math.round((w - 2) * Math.max(0f, Math.min(1f, fraction)));
        if (fw > 0) {
            g.fill(x + 1, y + 1, x + 1 + fw, y + 4, colour);
            g.fill(x + 1, y + 1, x + 1 + fw, y + 2, theme.colour("accHi"));
        }
    }

    public void unknownHead(int x, int y) {
        sprite("head_unknown", x, y, 11, 11);
        text(Component.literal("?"), x + 3, y + 1, theme.colour("paper"));
    }

    public void head(String npcId, int x, int y) {
        g.fill(x, y, x + 11, y + 11, theme.colour("o"));
        ResourceLocation texture = new ResourceLocation(StardewCraft.MODID,
                "textures/waypoint_icons/residents/stardew_" + npcId.toLowerCase(Locale.ROOT) + ".png");
        if (Minecraft.getInstance().getResourceManager().getResource(texture).isPresent()) {
            icon(texture, x + 1, y + 1, 9, 9);
        } else {
            g.fill(x + 1, y + 1, x + 10, y + 10, theme.colour("band"));
            text(Component.literal(npcId.substring(0, 1).toUpperCase(Locale.ROOT)), x + 3, y + 2, theme.colour("paper"));
        }
    }

    // ---- text ----------------------------------------------------------------------------------------

    /**
     * Body text size relative to the Stardew small font: the v5 frame sets 8-pixel glyphs on 12-pixel rows, the small
     * font's glyphs are three quarters of that. Every measure and draw goes through these helpers.
     */
    /** Pose scale of body text on the chosen font; names use twice this. */
    public final float textScale;
    /** How far text is raised so its glyphs sit where the v5 frame's 8-pixel glyphs sat. */
    private final float textLift;
    /** Wrapped-line pitch relative to the v5 frame's, grown when the chosen glyphs are a little taller than 8. */
    private final float lineRatio;

    public int width(Component text) {
        return (int) Math.ceil(font.width(text) * textScale);
    }

    public int width(String text) {
        return (int) Math.ceil(font.width(text) * textScale);
    }

    public int width(FormattedCharSequence text) {
        return (int) Math.ceil(font.width(text) * textScale);
    }

    public List<FormattedCharSequence> split(Component text, int width) {
        return font.split(text, Math.max(1, (int) (width / textScale)));
    }

    /** Lines of a 2x name at this width. */
    public List<FormattedCharSequence> bigSplit(Component text, int width) {
        List<FormattedCharSequence> lines = split(text, width / 2);
        if (lines.size() != 2) return lines;
        // Two lines: narrow the width until the break is as even as it can be, so no lone character wraps.
        for (int w = (width(text) + 1) / 2; w < width / 2; w++) {
            List<FormattedCharSequence> even = split(text, w);
            if (even.size() == 2) return even;
        }
        return lines;
    }

    private void draw(FormattedCharSequence line, float x, float y, int colour, float scale) {
        PoseStack pose = g.pose();
        pose.pushPose();
        pose.translate(x, y - textLift * (scale / textScale), 0);
        pose.scale(scale, scale, 1f);
        g.drawString(font, line, 0, 0, colour, false);
        pose.popPose();
    }

    private void draw(Component text, float x, float y, int colour) {
        draw(text.getVisualOrderText(), x, y, colour, textScale);
    }


    public int text(Component text, int x, int y, int colour) {
        draw(text, x, y, colour);
        bottom = Math.max(bottom, y + 11);
        return width(text);
    }

    public void rtext(Component text, int xRight, int y, int colour) {
        draw(text, xRight - width(text), y, colour);
    }

    public void ctext(Component text, int xCenter, int y, int colour) {
        draw(text, xCenter - width(text) / 2f, y, colour);
    }

    /** One already-split line at 2×, drawn once in a single colour (no offset shadow copy). */
    /** Line pitch of a 2x name. */
    public static final int BIG_LINE = 18;

    public void bigLine(FormattedCharSequence line, int x, int y, int colour) {
        PoseStack pose = g.pose();
        pose.pushPose();
        pose.translate(x, y, 0);
        pose.translate(0, -2f * textLift, 0);
        pose.scale(2f * textScale, 2f * textScale, 1f);
        g.drawString(font, line, 0, 0, colour, false);
        pose.popPose();
        bottom = Math.max(bottom, y + BIG_LINE);
    }

    /**
     * Colour for a name drawn on the paper: the name's own colour when it carries one (weapon rarity), the page's
     * text colour otherwise; white or unstyled names would vanish on the light plaque.
     */
    public int nameColour(Component name) {
        var colour = name.getStyle().getColor();
        if (colour == null || (colour.getValue() & 0xFFFFFF) == 0xFFFFFF) return theme.txt();
        return 0xFF000000 | colour.getValue();
    }

    /** Wraps to width, at most maxLines (last line ellipsised); returns the y after the block. */
    public int wrap(Component text, int x, int y, int width, int colour, int maxLines, int lineHeight) {
        List<FormattedCharSequence> lines = split(text, width);
        int count = Math.min(lines.size(), maxLines);
        for (int i = 0; i < count; i++) {
            FormattedCharSequence line = lines.get(i);
            if (i == count - 1 && lines.size() > count) {
                String plain = text.getString();
                line = ellipsised(plain, i, width);
            }
            draw(line, x, y, colour, textScale);
            y += Math.round(lineHeight * lineRatio);
        }
        bottom = Math.max(bottom, y);
        return y;
    }

    public int lineCount(Component text, int width) {
        return split(text, width).size();
    }

    public FormattedCharSequence ellipsised(String plain, int lineIndex, int width) {
        int raw = (int) (width / textScale);
        List<FormattedText> parts = font.getSplitter().splitLines(plain, raw, net.minecraft.network.chat.Style.EMPTY);
        String line = lineIndex < parts.size() ? parts.get(lineIndex).getString() : "";
        String clipped = font.plainSubstrByWidth(line, raw - font.width("…"));
        return Component.literal(clipped + "…").getVisualOrderText();
    }

    // ---- items and blocks ----------------------------------------------------------------------------

    public void item(ItemStack stack, int x, int y, float scale) {
        if (stack.isEmpty()) return;
        PoseStack pose = g.pose();
        pose.pushPose();
        pose.translate(x, y, 0);
        pose.scale(scale, scale, 1f);
        g.renderItem(stack, 0, 0);
        if (stack.getCount() > 1) g.renderItemDecorations(font, stack, 0, 0);
        pose.popPose();
        int size = Math.round(16 * scale);
        hots.add(new Hot(x, y, size, stack));
        bottom = Math.max(bottom, y + size);
    }

    /**
     * Renders a block state in the standard 3/4 GUI view with its upper cell (two-cell furniture
     * part=extension, crops half=upper). (x, y) is the centre of the bottom face; size is one cell in GUI units.
     */
    public void block(BlockState state, float x, float y, float size) {
        if (state == null || state.isAir()) return;
        var dispatcher = Minecraft.getInstance().getBlockRenderer();
        var buffers = g.bufferSource();
        PoseStack pose = g.pose();
        pose.pushPose();
        pose.translate(x, y, 150);
        pose.scale(size, -size, size);
        pose.mulPose(Axis.XP.rotationDegrees(30));
        pose.mulPose(Axis.YP.rotationDegrees(225));
        pose.translate(-0.5, 0, -0.5);
        Lighting.setupFor3DItems();
        dispatcher.renderSingleBlock(state, pose, buffers, LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, ModelData.EMPTY, null);
        BlockState upper = upperPart(state);
        if (upper != null) {
            pose.translate(0, 1, 0);
            dispatcher.renderSingleBlock(upper, pose, buffers, LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, ModelData.EMPTY, null);
        }
        g.flush();
        pose.popPose();
        Lighting.setupFor3DItems();
    }

    /**
     * Screen-space vertical extent of a block render at size 1 (y grows downward), measured from the model's real
     * quads, upper cell included: {top, bottom} relative to the origin passed to {@link #block}.
     */
    public static float[] blockBounds(BlockState state) {
        float[] out = {0f, 0f};
        if (state == null || state.isAir()) return out;
        boolean any = false;
        float top = Float.MAX_VALUE, bottom = -Float.MAX_VALUE;
        BlockState upper = upperPart(state);
        for (int cell = 0; cell < (upper == null ? 1 : 2); cell++) {
            BlockState s = cell == 0 ? state : upper;
            var model = Minecraft.getInstance().getBlockRenderer().getBlockModel(s);
            PoseStack pose = new PoseStack();
            pose.scale(1f, -1f, 1f);
            pose.mulPose(Axis.XP.rotationDegrees(30));
            pose.mulPose(Axis.YP.rotationDegrees(225));
            pose.translate(-0.5, cell, -0.5);
            var matrix = pose.last().pose();
            java.util.List<net.minecraft.client.renderer.block.model.BakedQuad> quads = new java.util.ArrayList<>();
            var random = net.minecraft.util.RandomSource.create(42L);
            for (net.minecraft.core.Direction dir : net.minecraft.core.Direction.values()) {
                quads.addAll(model.getQuads(s, dir, random, ModelData.EMPTY, null));
            }
            quads.addAll(model.getQuads(s, null, random, ModelData.EMPTY, null));
            for (var quad : quads) {
                int[] v = quad.getVertices();
                int stride = v.length / 4;
                for (int i = 0; i < 4; i++) {
                    org.joml.Vector3f p = matrix.transformPosition(new org.joml.Vector3f(
                            Float.intBitsToFloat(v[i * stride]), Float.intBitsToFloat(v[i * stride + 1]),
                            Float.intBitsToFloat(v[i * stride + 2])));
                    top = Math.min(top, p.y());
                    bottom = Math.max(bottom, p.y());
                    any = true;
                }
            }
        }
        if (any) {
            out[0] = top;
            out[1] = bottom;
        }
        return out;
    }

    /** The second cell of a two-cell block: part main→extension, half lower→upper. Null for one-cell blocks. */
    public static BlockState upperPart(BlockState state) {
        for (Property<?> property : state.getProperties()) {
            String name = property.getName();
            String value = String.valueOf(state.getValue(property)).toLowerCase(Locale.ROOT);
            if (name.equals("part") && value.equals("main")) return with(state, property, "extension");
            if (name.equals("half") && value.equals("lower")) return with(state, property, "upper");
        }
        return null;
    }

    private static <T extends Comparable<T>> BlockState with(BlockState state, Property<T> property, String value) {
        for (T candidate : property.getPossibleValues()) {
            if (property.getName(candidate).equalsIgnoreCase(value) || String.valueOf(candidate).equalsIgnoreCase(value)) {
                return state.setValue(property, candidate);
            }
        }
        return null;
    }
}
