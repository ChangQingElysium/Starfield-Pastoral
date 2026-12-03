package com.stardew.craft.client.tooltip;

import com.stardew.craft.StardewCraft;
import com.stardew.craft.client.TooltipConstants;
import com.stardew.craft.client.font.StardewFonts;
import com.stardew.craft.client.gui.common.CommonGuiTextures;
import com.stardew.craft.client.gui.common.sdv.SdvHoverText;
import com.stardew.craft.client.gui.common.sdv.SdvUi;
import com.stardew.craft.api.v1.item.StardewItemDataApi;
import com.stardew.craft.mixin.ClientTextTooltipAccessor;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.tooltip.ClientTextTooltip;
import net.minecraft.client.gui.screens.inventory.tooltip.ClientTooltipComponent;
import net.minecraft.client.gui.screens.inventory.tooltip.ClientTooltipPositioner;
import net.minecraft.client.gui.screens.inventory.tooltip.DefaultTooltipPositioner;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.item.ItemStack;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderTooltipEvent;
import org.joml.Vector2ic;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Every tooltip that reaches the native pipeline (ours, vanilla, JEI and other mods) is drawn as
 * IClickableMenu.drawHoverText / drawToolTip: menu-texture box, dialogue-font title in its own title box with the
 * (44,300) divider, the category in its category colour, then the small-font body, the Cursors energy / health /
 * buff icon rows, and attachment slots. Content is untouched; only the box, layout and inks change.
 * Runs late and never when another handler already took over the tooltip.
 */
@EventBusSubscriber(modid = StardewCraft.MODID, value = Dist.CLIENT)
public final class SdvTooltipEvents {
    /** Object.GetCategoryColor for the categories that exist in the original. */
    private static final Map<String, Integer> CATEGORY_COLORS = Map.ofEntries(
            Map.entry("stardewcraft.type.seed", 0xA52A2A),
            Map.entry("stardewcraft.type.crop_seed", 0xA52A2A),
            Map.entry("stardewcraft.type.resource", 0x406672),
            Map.entry("stardewcraft.type.mineral", 0x6E005A),
            Map.entry("stardewcraft.type.artifact", 0x6E005A),
            Map.entry("stardewcraft.type.artifact_quality", 0x6E005A),
            Map.entry("stardewcraft.type.artisan_goods", 0x009B6F),
            Map.entry("stardewcraft.type.artisan_animal_quality", 0x009B6F),
            Map.entry("stardewcraft.type.animal_product", 0xFF0064),
            Map.entry("stardewcraft.type.cooking", 0xDC3C00),
            Map.entry("stardewcraft.type.festival_food", 0xDC3C00),
            Map.entry("stardewcraft.type.fruit", 0xFF1493),
            Map.entry("stardewcraft.type.crop", 0x008000),
            Map.entry("stardewcraft.type.forage", 0x0A8232),
            Map.entry("stardewcraft.type.fish", 0x00008B),
            Map.entry("stardewcraft.type.legendary_fish", 0x00008B),
            Map.entry("stardewcraft.type.fertilizer", 0x708090),
            Map.entry("stardewcraft.type.trash", 0x696969),
            Map.entry("stardewcraft.type.monster_loot", 0x320A46),
            Map.entry("stardewcraft.type.craftable", 0x943D28),
            Map.entry("stardewcraft.type.natural_flower", 0xDB36D3));
    /** Cursors (10 + k * 10, 428): BuffEffects legacy attribute order. */
    private static final Map<Integer, Integer> BUFF_ICON = Map.ofEntries(
            Map.entry(0xE014, 0), Map.entry(0xE011, 1), Map.entry(0xE016, 2), Map.entry(0xE012, 4),
            Map.entry(0xE015, 5), Map.entry(0xE010, 7), Map.entry(0xE019, 8), Map.entry(0xE013, 9),
            Map.entry(0xE018, 10), Map.entry(0xE017, 11));
    private static final int ICON_ROW = 11;
    private static final int MOUSE_OFFSET = 8;

    private SdvTooltipEvents() { }

    /**
     * The Stardew hover box is only for our own content: items from this mod (anywhere), or any
     * tooltip shown inside one of our own screens. Vanilla and other mods' items in vanilla or
     * other mods' screens keep Minecraft's tooltip untouched.
     */
    static boolean ownsTooltip(ItemStack stack) {
        if (!stack.isEmpty()) {
            var key = net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(stack.getItem());
            if (StardewCraft.MODID.equals(key.getNamespace())) return true;
        }
        var screen = net.minecraft.client.Minecraft.getInstance().screen;
        return screen != null && (com.stardew.craft.client.gui.common.StardewGuiViewport.supports(screen)
                || screen.getClass().getName().startsWith("com.stardew.craft."));
    }

    @SubscribeEvent(priority = EventPriority.LOW)
    public static void render(RenderTooltipEvent.Pre event) {
        if (event.getComponents().isEmpty()) return;
        if (!ownsTooltip(event.getItemStack())) return;   // vanilla / other mods keep their own tooltip
        draw(event.getGraphics(), event.getItemStack(), event.getComponents(), event.getFont(), event.getX(),
                event.getY(), event.getScreenWidth(), event.getScreenHeight(), event.getTooltipPositioner());
        event.setCanceled(true);
    }

    private sealed interface Row permits TextRow, ImageRow, Gap { }

    private record TextRow(FormattedCharSequence text, int iconU, int iconV, boolean money) implements Row { }

    private record ImageRow(ClientTooltipComponent component, Font font) implements Row { }

    private record Gap(int height, boolean divider) implements Row { }

    public static void draw(GuiGraphics g, ItemStack stack, List<ClientTooltipComponent> components, Font eventFont,
                            int mouseX, int mouseY, int screenW, int screenH, ClientTooltipPositioner positioner) {
        Font body = StardewFonts.small(), heading = StardewFonts.dialogue();
        int line = StardewFonts.lineHeight(body), titleLine = StardewFonts.lineHeight(heading);
        int available = Math.max(40, screenW - 8 - SdvHoverText.PAD * 2 - 1);

        List<FormattedCharSequence> title = List.of();
        FormattedCharSequence category = null;
        int categoryColor = SdvHoverText.TEXT;
        int start = 0;
        if (!stack.isEmpty() && components.getFirst() instanceof ClientTextTooltip first) {
            title = wrap(heading, text(first), available);
            start = 1;
        }
        String typeKey = stack.isEmpty() ? "" : StardewItemDataApi.getTypeKey(stack);
        String prefix = I18n.get("stardewcraft.tooltip.type_prefix");
        String categoryText = typeKey.isBlank() ? null : prefix + I18n.get(typeKey);

        List<Row> rows = new ArrayList<>();
        for (int index = start; index < components.size(); index++) {
            ClientTooltipComponent component = components.get(index);
            if (!(component instanceof ClientTextTooltip textTooltip)) {
                Font font = component.getClass().getName().startsWith("com.stardew.craft.") ? body : eventFont;
                rows.add(new ImageRow(component, font));
                continue;
            }
            FormattedCharSequence text = text(textTooltip);
            String plain = SdvHoverText.plain(text);
            if (category == null && categoryText != null && plain.equals(categoryText)) {
                category = SdvHoverText.skip(text, prefix.codePointCount(0, prefix.length()));
                Integer known = CATEGORY_COLORS.get(typeKey);
                categoryColor = known != null ? 0xFF000000 | known : SdvHoverText.TEXT;
                category = known != null ? SdvHoverText.solid(category, categoryColor) : SdvHoverText.paper(category);
                continue;
            }
            if (plain.equals(I18n.get("stardewcraft.tooltip.after_eaten"))) rows.add(new Gap(3, true));
            int first = plain.isEmpty() ? -1 : plain.codePointAt(0);
            if (first == 0xE002 || first == 0xE003 || first == 0xE004 || BUFF_ICON.containsKey(first)) {
                int u = first == 0xE003 ? 0 : first == 0xE004 ? 140 : first == 0xE002 ? 0
                        : 10 + BUFF_ICON.get(first) * 10;
                int v = first == 0xE003 ? 438 : 428;
                int skip = 1;
                while (skip < plain.codePointCount(0, plain.length())
                        && plain.codePointAt(plain.offsetByCodePoints(0, skip)) == ' ') skip++;
                rows.add(new TextRow(SdvHoverText.skip(text, skip), u, v, false));
                continue;
            }
            for (FormattedCharSequence wrapped : wrap(body, text, available)) {
                boolean money = SdvHoverText.plain(wrapped).contains(TooltipConstants.ICON_MONEY);
                rows.add(new TextRow(wrapped, -1, -1, money));
            }
        }

        int contentW = SdvHoverText.width(heading, title);
        if (category != null) contentW = Math.max(contentW, body.width(category));
        int bodyH = 0;
        for (Row row : rows) {
            contentW = Math.max(contentW, width(row, body));
            bodyH += height(row, line);
        }
        int boxW = contentW + SdvHoverText.PAD * 2 + 1;
        int titleBoxH = title.isEmpty() ? 0 : title.size() * titleLine + 8 + (category != null ? line : 0) - 1;
        int top;
        if (!title.isEmpty()) top = titleBoxH + 2;
        else if (category != null) top = SdvHoverText.TEXT_TOP + line + 2;
        else top = SdvHoverText.TEXT_TOP;
        int boxH = Math.max(15, top + bodyH + SdvHoverText.PAD - 1);

        int x, y;
        if (positioner instanceof DefaultTooltipPositioner) {
            x = mouseX + MOUSE_OFFSET;
            y = mouseY + MOUSE_OFFSET;
            if (x + boxW > screenW) { x = screenW - boxW; y += 4; }
            if (y + boxH > screenH) { x = Math.min(x + 4, screenW - boxW); y = screenH - boxH; }
        } else {
            Vector2ic placed = positioner.positionTooltip(screenW, screenH, mouseX, mouseY, boxW, boxH);
            x = placed.x();
            y = placed.y();
        }
        x = Math.max(0, x);
        y = Math.max(0, y);

        g.pose().pushPose();
        g.pose().translate(0, 0, 400);
        SdvHoverText.box(g, x, y, boxW, boxH, true, 1);
        if (!title.isEmpty()) {
            SdvHoverText.box(g, x, y, boxW, titleBoxH, false, 1);
            SdvHoverText.divider(g, x + 3, y + titleBoxH, boxW - 7, 1);
            int ty = y + SdvHoverText.TEXT_TOP;
            for (FormattedCharSequence titleLineText : title) {
                SdvHoverText.title(g, heading, titleLineText, x + SdvHoverText.PAD, ty, 1);
                ty += titleLine;
            }
            if (category != null) SdvHoverText.inked(g, body, category, x + SdvHoverText.PAD, ty - 1, categoryColor, 1);
        } else if (category != null) {
            SdvHoverText.inked(g, body, category, x + SdvHoverText.PAD, y + SdvHoverText.TEXT_TOP, categoryColor, 1);
        }

        int cursor = y + top;
        int left = x + SdvHoverText.PAD;
        List<int[]> images = new ArrayList<>();
        for (int index = 0; index < rows.size(); index++) {
            Row row = rows.get(index);
            switch (row) {
                case Gap gap -> {
                    if (gap.divider()) {
                        SdvHoverText.divider(g, x + 3, cursor + gap.height() / 2, boxW - 7, 0.8F);
                    }
                }
                case TextRow textRow when textRow.iconU() >= 0 -> {
                    SdvUi.cursors(g, left + 1, cursor, textRow.iconU(), textRow.iconV(), 10, 10);
                    SdvHoverText.text(g, body, textRow.text(), left + 13, cursor + (10 - line) / 2 + 1, 1);
                }
                case TextRow textRow when textRow.money() -> drawMoney(g, body, textRow.text(), left, cursor);
                case TextRow textRow -> SdvHoverText.text(g, body, textRow.text(), left, cursor, 1);
                case ImageRow image -> {
                    image.component().renderText(image.font(), left, cursor, g.pose().last().pose(), g.bufferSource());
                    images.add(new int[] {index, cursor});
                }
            }
            cursor += height(row, line);
        }
        g.flush();
        for (int[] image : images) {
            ImageRow row = (ImageRow) rows.get(image[0]);
            row.component().renderImage(row.font(), left, image[1], g);
        }
        g.pose().popPose();
    }

    /** "Price: <coin> 120 G": the original money row draws the coin sprite after the number. */
    private static void drawMoney(GuiGraphics g, Font font, FormattedCharSequence text, int x, int y) {
        String plain = SdvHoverText.plain(text);
        int icon = plain.codePointCount(0, plain.indexOf(TooltipConstants.ICON_MONEY));
        FormattedCharSequence before = limit(text, icon);
        FormattedCharSequence after = SdvHoverText.skip(text, icon + 1);
        SdvHoverText.text(g, font, before, x, y, 1);
        int coinX = x + font.width(before);
        CommonGuiTextures.drawShopCoin(g, coinX, y + (StardewFonts.lineHeight(font) - 10) / 2, 1);
        SdvHoverText.text(g, font, after, coinX + 9, y, 1);
    }

    private static FormattedCharSequence limit(FormattedCharSequence line, int count) {
        return sink -> {
            int[] seen = {0};
            return line.accept((index, style, codePoint) -> seen[0]++ >= count || sink.accept(index, style, codePoint));
        };
    }

    private static int width(Row row, Font body) {
        return switch (row) {
            case Gap gap -> 0;
            case TextRow text when text.iconU() >= 0 -> 13 + body.width(text.text());
            case TextRow text when text.money() -> body.width(text.text()) + 1;
            case TextRow text -> body.width(text.text());
            case ImageRow image -> image.component().getWidth(image.font());
        };
    }

    private static int height(Row row, int line) {
        return switch (row) {
            case Gap gap -> gap.height();
            case TextRow text when text.iconU() >= 0 -> Math.max(ICON_ROW, line + 1);
            case TextRow text -> line;
            case ImageRow image -> image.component().getHeight();
        };
    }

    private static FormattedCharSequence text(ClientTextTooltip tooltip) {
        return ((ClientTextTooltipAccessor) tooltip).stardewcraft$text();
    }

    private static List<FormattedCharSequence> wrap(Font font, FormattedCharSequence text, int width) {
        if (font.width(text) <= width) return List.of(text);
        List<FormattedCharSequence> lines = font.split(SdvHoverText.component(text), width);
        return lines.isEmpty() ? List.of(text) : lines;
    }
}
