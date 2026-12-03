package com.stardew.craft.integration.jei;

import com.stardew.craft.client.gui.common.CommonGuiTextures;
import com.stardew.craft.client.gui.common.sdv.SdvHoverText;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;

/** Small JEI-only helpers. Frames, slots and arrows come from real shared GUI textures. */
@SuppressWarnings("null")
public final class JeiDrawHelper {
    public static final int TEXT_TITLE = 0xFF5B3A1F;
    public static final int TEXT_BODY = 0xFF6B5244;
    public static final int TEXT_GOLD = 0xFFB8860B;
    public static final int TEXT_MUTED = 0xFF9E8E7E;

    private JeiDrawHelper() {
    }

    /**
     * Item slot for a JEI page: MenuTiles tile 10, the inventory slot of every original menu, at its 16-unit
     * art size. Callers keep the old 18px slot origin (one unit up-left of the item).
     */
    public static void slot(GuiGraphics graphics, int x18, int y18, float ignoredScale) {
        SdvHoverText.menuTile(graphics, x18 + 1, y18 + 1, 10, 1.0F);
    }

    /** Price with the Cursors shop coin (193, 373, 9, 10) at one unit per pixel. */
    public static int drawGoldAmount(GuiGraphics graphics, Font font, int x, int y, int amount) {
        CommonGuiTextures.drawShopCoin(graphics, x, y - 1, 1.0F);
        String text = amount + "g";
        graphics.drawString(font, text, x + 11, y, TEXT_GOLD, false);
        return 11 + font.width(text);
    }

    public static String formatTime(int minutes) {
        String day = Component.translatable("stardewcraft.jei.time.day_unit").getString();
        String hour = Component.translatable("stardewcraft.jei.time.hour_unit").getString();
        String minute = Component.translatable("stardewcraft.jei.time.minute_unit").getString();
        if (minutes >= 1440) {
            int days = minutes / 1440;
            int remainingHours = (minutes % 1440) / 60;
            return remainingHours > 0 ? days + day + " " + remainingHours + hour : days + day;
        }
        if (minutes >= 60) {
            int hours = minutes / 60;
            int remainingMinutes = minutes % 60;
            return remainingMinutes > 0
                    ? hours + hour + " " + remainingMinutes + minute
                    : hours + hour;
        }
        return minutes + minute;
    }
}
