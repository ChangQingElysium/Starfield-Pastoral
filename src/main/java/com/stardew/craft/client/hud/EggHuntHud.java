package com.stardew.craft.client.hud;

import com.stardew.craft.client.font.StardewFonts;
import com.stardew.craft.network.payload.EggHuntHudPayload;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.PlayerFaceRenderer;
import net.minecraft.network.chat.Component;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import com.stardew.craft.port.net.neoforged.fml.common.EventBusSubscriber;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.client.event.RenderGuiEvent;

@EventBusSubscriber(modid = "stardewcraft", value = Dist.CLIENT)
public final class EggHuntHud {
    private static EggHuntHudPayload state = EggHuntHudPayload.HIDDEN;
    private EggHuntHud() {}

    public static void update(EggHuntHudPayload next) { state = next; }
    static void clear() { state = EggHuntHudPayload.HIDDEN; }

    @SubscribeEvent public static void logout(ClientPlayerNetworkEvent.LoggingOut event) { clear(); }

    @SubscribeEvent public static void render(RenderGuiEvent.Post event) {
        var mc = Minecraft.getInstance();
        if (state.scores().isEmpty() || mc.player == null || mc.getConnection() == null || mc.options.hideGui) return;
        var graphics = event.getGuiGraphics();
        var font = StardewFonts.dialogue();
        int eggs = state.scores().stream().filter(row -> row.player().equals(mc.player.getUUID()))
            .findFirst().map(EggHuntHudPayload.Entry::eggs).orElse(0);
        var time = Component.translatable("message.stardewcraft.festival.egg.time", state.seconds()).getString();
        var count = Component.translatable("message.stardewcraft.festival.egg.eggs", eggs).getString();
        int rowHeight = Math.max(16, StardewFonts.lineHeight(font) + 2);
        int width = Math.max(56, Math.max(font.width(time), font.width(count)) + 16);
        graphics.fill(8, 8, 8 + width, 16 + 2 * rowHeight, 0x80000000);
        label(graphics, font, time, 16, 16, 0xFFFFFF00);
        label(graphics, font, count, 16, 16 + rowHeight, 0xFFFFC0CB);
        if (state.scores().size() < 2) return;
        int y = graphics.guiHeight() - 20, x = 8;
        for (var row : state.scores()) {
            if (y < 20 + 2 * rowHeight) { x += 40; y = graphics.guiHeight() - 20; }
            var info = mc.getConnection().getPlayerInfo(row.player());
            if (info != null) PlayerFaceRenderer.draw(graphics, com.stardew.craft.port.net.minecraft.client.resources.PlayerSkin.of(info).texture(), x, y, 12);
            label(graphics, font, Integer.toString(row.eggs()), x + 15, y, 0xFFFFFFFF);
            y -= 14;
        }
    }

    private static void label(GuiGraphics graphics, Font font, String text, int x, int y, int color) {
        graphics.drawString(font, text, x - 1, y, 0xFF000000, false);
        graphics.drawString(font, text, x + 1, y, 0xFF000000, false);
        graphics.drawString(font, text, x, y - 1, 0xFF000000, false);
        graphics.drawString(font, text, x, y + 1, 0xFF000000, false);
        graphics.drawString(font, text, x, y, color, false);
    }
}
