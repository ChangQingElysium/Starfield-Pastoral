package com.stardew.craft.client.tooltip;

import com.stardew.craft.client.font.StardewFonts;
import com.stardew.craft.client.gui.common.CommonGuiTextures;
import com.stardew.craft.client.gui.common.sdv.SdvHoverText;
import com.stardew.craft.book.BookDefinition;
import com.stardew.craft.book.BookDefinition.BookKind;
import com.stardew.craft.player.SkillType;
import com.stardew.craft.tooltip.BookTooltipComponent;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.tooltip.ClientTooltipComponent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.network.chat.TextColor;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;

/**
 * Book body inside the SDV hover box (the box draws the title): category line in the original book colour
 * (85, 47, 27), the description, our reading-effect lines under a divider, and the price row with the coin sprite.
 */
public final class BookClientTooltipComponent implements ClientTooltipComponent {
    private static final int CONTENT_WIDTH = 150;
    private static final int BOOK_CATEGORY = 0xFF552F1B;
    private static final int MUTED_INK = 0xFF696969;
    private static final int INK = SdvHoverText.TEXT;

    private final ItemStack stack;
    private final BookDefinition definition;
    private final long catalogueValue;

    public BookClientTooltipComponent(BookTooltipComponent component) {
        this.stack = component.stack();
        this.definition = component.definition();
        this.catalogueValue = PriceCatalogueTooltip.stackValue(stack);
    }

    private static Font font() {
        return StardewFonts.small();
    }

    private static int line() {
        return StardewFonts.lineHeight(font());
    }

    @Override
    public int getHeight() {
        Font font = font();
        int height = line() * 2 + 2 + Math.max(1, descriptionLines(font).size()) * line();
        List<FormattedCharSequence> effects = effectLines(font);
        if (!effects.isEmpty()) height += 4 + effects.size() * line();
        if (catalogueValue > 0) height += 4 + Math.max(line(), 10);
        return height + 1;
    }

    @Override
    public int getWidth(@SuppressWarnings("null") Font font) {
        Font body = font();
        return Math.max(CONTENT_WIDTH, Math.max(body.width(kindLabel()), body.width(bookplate())));
    }

    @Override
    public void renderImage(@SuppressWarnings("null") Font ignored, int x, int y,
                            @SuppressWarnings("null") GuiGraphics graphics) {
        Font font = font();
        int line = line();
        SdvHoverText.inked(graphics, font, kindLabel().getVisualOrderText(), x, y, BOOK_CATEGORY, 1);
        y += line;
        SdvHoverText.text(graphics, font, bookplate().getVisualOrderText(), x, y, MUTED_INK, 1);
        y += line + 2;
        for (FormattedCharSequence text : descriptionLines(font)) {
            SdvHoverText.text(graphics, font, text, x, y, 1);
            y += line;
        }
        List<FormattedCharSequence> effects = effectLines(font);
        if (!effects.isEmpty()) {
            SdvHoverText.divider(graphics, x - 1, y + 1, getWidth(font) + 2, 0.8F);
            y += 4;
            for (FormattedCharSequence text : effects) {
                SdvHoverText.text(graphics, font, text, x, y, 1);
                y += line;
            }
        }
        if (catalogueValue > 0) {
            SdvHoverText.divider(graphics, x - 1, y + 1, getWidth(font) + 2, 0.5F);
            y += 4;
            Component price = Component.literal(Long.toString(catalogueValue));
            SdvHoverText.text(graphics, font, price.getVisualOrderText(), x, y, 1);
            CommonGuiTextures.drawShopCoin(graphics, x + font.width(price) + 3, y + (line - 10) / 2, 1);
        }
    }

    private static Component bookplate() {
        return Component.translatable("stardewcraft.book.tooltip.bookplate");
    }

    private List<FormattedCharSequence> descriptionLines(Font font) {
        Component description = Component.translatable(stack.getDescriptionId() + ".desc");
        return font.split(description, CONTENT_WIDTH);
    }

    private Component kindLabel() {
        String key = switch (definition.kind()) {
            case SKILL -> "stardewcraft.book.tooltip.kind.skill";
            case PURPLE -> "stardewcraft.book.tooltip.kind.special";
            case POWER -> "stardewcraft.book.tooltip.kind.power";
            case ANIMAL_CATALOGUE -> "stardewcraft.book.tooltip.kind.special";
            case QUEEN_OF_SAUCE -> "stardewcraft.book.tooltip.kind.cookbook";
        };
        return Component.translatable(key);
    }

    private List<FormattedCharSequence> effectLines(Font font) {
        List<FormattedCharSequence> wrapped = new ArrayList<>();
        for (Component line : rawEffectLines()) {
            wrapped.addAll(font.split(line, CONTENT_WIDTH));
        }
        return wrapped;
    }

    private List<Component> rawEffectLines() {
        List<Component> lines = new ArrayList<>();
        if (definition.kind() == BookKind.SKILL && definition.skill() != null) {
            lines.add(Component.translatable("stardewcraft.book.tooltip.effect.skill_xp", skillName(definition.skill()))
                    .withStyle(Style.EMPTY.withColor(TextColor.fromRgb(INK & 0xFFFFFF))));
        } else if (definition.kind() == BookKind.PURPLE) {
            lines.add(Component.translatable("stardewcraft.book.tooltip.effect.all_skill_xp")
                    .withStyle(Style.EMPTY.withColor(TextColor.fromRgb(INK & 0xFFFFFF))));
        } else if (definition.kind() == BookKind.QUEEN_OF_SAUCE) {
            lines.add(Component.translatable("stardewcraft.book.tooltip.effect.queen")
                    .withStyle(Style.EMPTY.withColor(TextColor.fromRgb(INK & 0xFFFFFF))));
        } else if (definition.wellReadPower()) {
            lines.add(Component.translatable("stardewcraft.book.tooltip.effect.permanent")
                    .withStyle(Style.EMPTY.withColor(TextColor.fromRgb(INK & 0xFFFFFF))));
        }

        if (definition.repeatSkill() != null) {
            lines.add(Component.translatable("stardewcraft.book.tooltip.effect.repeat_skill", skillName(definition.repeatSkill()))
                    .withStyle(Style.EMPTY.withColor(TextColor.fromRgb(MUTED_INK & 0xFFFFFF))));
        } else if (definition.repeatAllSkills()) {
            lines.add(Component.translatable("stardewcraft.book.tooltip.effect.repeat_all")
                    .withStyle(Style.EMPTY.withColor(TextColor.fromRgb(MUTED_INK & 0xFFFFFF))));
        }
        return lines;
    }

    private Component skillName(SkillType skill) {
        return Component.translatable("stardewcraft.skill." + skill.getName());
    }
}
