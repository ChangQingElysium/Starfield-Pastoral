package com.stardew.craft.client.hud;

import com.stardew.craft.Config;
import com.stardew.craft.item.ModItems;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import com.stardew.craft.port.net.neoforged.fml.common.EventBusSubscriber;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.client.event.RenderGuiEvent;

@EventBusSubscriber(modid = "stardewcraft", value = Dist.CLIENT)
public final class QiGemDisplay {
    public static final ResourceLocation CURSORS2 = new ResourceLocation("stardewcraft:textures/gui/mouse_cursors2.png");
    public static final ResourceLocation ICON = new ResourceLocation("stardewcraft:textures/item/qi_gem_pickup.png");
    public static ItemStack icon() { return ModItems.QI_GEM.get().getDefaultInstance(); }
    private static final MoneyDial DIAL = new MoneyDial(3, false);
    private static int value;
    private static long opened, until;

    private QiGemDisplay() {}

    public static void changed(int before, int after) {
        long now = Util.getMillis();
        if (now >= until || value != before) {
            DIAL.reset(before);
            opened = now;
        }
        value = after;
        if (Minecraft.getInstance().screen instanceof com.stardew.craft.client.gui.ShopScreen shop) shop.syncQiGems(after);
        until = now + 5500;
    }

    public static void drawShop(GuiGraphics graphics, float scale, int balance) {
        long now = Util.getMillis();
        if (now >= until) {
            DIAL.reset(balance);
            opened = now;
        }
        value = balance;
        until = Math.max(until, now + 500);
        draw(graphics, 4, scale, now);
    }

    @SubscribeEvent public static void hud(RenderGuiEvent.Post event) {
        var mc = Minecraft.getInstance();
        long now = Util.getMillis();
        if (mc.screen != null || mc.player == null || mc.options.hideGui || now >= until) return;
        draw(event.getGuiGraphics(), WalnutHud.occupiesCorner() ? 56 : 4,
                StardewHudLayout.visualScaleFactor(Config.HudElement.MAIN), now);
    }

    private static void draw(GuiGraphics graphics, int left, float scale, long now) {
        float slide = Mth.clamp(Math.min(now - opened, until - now) / 500F, 0, 1);
        WalnutHud.drawCounter(graphics, left, slide, scale, icon(), DIAL, now - opened < 250 ? DIAL.getCurrentValue() : value);
    }

    @SubscribeEvent public static void logout(ClientPlayerNetworkEvent.LoggingOut event) { until = 0; }
}
