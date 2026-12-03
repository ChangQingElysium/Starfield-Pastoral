package com.stardew.craft.client.hud;

import com.stardew.craft.Config;
import com.stardew.craft.StardewCraft;
import com.stardew.craft.item.ModItems;
import net.minecraft.client.Minecraft;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import com.stardew.craft.port.net.neoforged.fml.common.EventBusSubscriber;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.client.event.RenderGuiEvent;

@EventBusSubscriber(modid = StardewCraft.MODID, value = Dist.CLIENT)
public final class SquidFestHud {
    private static final MoneyDial DIAL = new MoneyDial(3, false);
    private static int score = -1;
    private SquidFestHud() {}

    public static void update(int value) {
        score = value;
        DIAL.reset(Math.max(0, value));
    }

    @SubscribeEvent public static void logout(ClientPlayerNetworkEvent.LoggingOut event) { update(-1); }

    @SubscribeEvent public static void draw(RenderGuiEvent.Post event) {
        var mc = Minecraft.getInstance();
        if (score < 0 || mc.player == null || mc.options.hideGui || mc.screen != null) return;
        WalnutHud.drawCounter(event.getGuiGraphics(), 4, 1, StardewHudLayout.visualScaleFactor(Config.HudElement.MAIN),
                ModItems.SQUID.toStack(), DIAL, score);
    }
}
