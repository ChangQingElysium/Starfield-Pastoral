package com.stardew.craft.communitycenter.cutscene;

import com.mojang.blaze3d.systems.RenderSystem;
import com.stardew.craft.client.ClientPlayerDataCache;
import com.stardew.craft.client.font.StardewFonts;
import com.stardew.craft.client.gui.common.StardewGuiViewport;
import com.stardew.craft.communitycenter.network.BundleClientData;
import com.stardew.craft.sound.ModSounds;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundSource;

/** CommunityCenter.drawAboveAlwaysFrontLayer, using the eight original 100 ms frames. */
final class RoomMessage {
    private static final ResourceLocation JUNIMO = ResourceLocation.fromNamespaceAndPath(
            "stardewcraft", "textures/gui/community_junimo.png");
    private static Wind wind;

    private RoomMessage() {}

    static void start() {
        stop();
        wind = new Wind();
        Minecraft.getInstance().getSoundManager().play(wind);
    }

    static void stop() {
        if (wind != null) Minecraft.getInstance().getSoundManager().stop(wind);
        wind = null;
    }

    private static final class Wind extends AbstractTickableSoundInstance {
        private int age;

        Wind() {
            super(ModSounds.COMMUNITY_WIND.get(), SoundSource.NEUTRAL, SoundInstance.createUnseededRandom());
            relative = true;
            attenuation = Attenuation.NONE;
            looping = true;
            volume = .01f;
            pitch = .65f;
        }

        @Override public void tick() {
            if (wind != this || Minecraft.getInstance().level == null) {
                stop();
                return;
            }
            float glow = Math.min(1, ++age / (float) AreaRestoreCutscene.GLOW_RISE);
            volume = .01f + .65f * glow;
            pitch = .65f + .55f * glow;
        }
    }

    static void render(GuiGraphics g, int ticks) {
        var player = Minecraft.getInstance().player;
        if (ticks <= 0 || player == null) return;
        int count = 0;
        for (int area = 0; area < 6; area++) if (BundleClientData.INSTANCE.isAreaComplete(area)) count++;
        if (count == 0) return;
        String name = ClientPlayerDataCache.getPlayerDisplayName(player.getGameProfile().getName());
        Component line = Component.literal("\"").append(Component.translatable(
                "stardewcraft.cc.room_message." + count, name)).append("\"");
        float opacity = Math.min(1, ticks * .024f);
        float pixel = StardewGuiViewport.renderScale();
        float zoom = StardewFonts.readingScale();
        var font = StardewFonts.dialogue();
        int width = Math.max(1, Math.min(640, Math.round(g.guiWidth() * pixel - 32)));
        int wrap = Math.max(1, (int)(width / (4 * zoom)));
        // Some localizations have no space before the farmer's name. Move
        // the whole name onto the next line if the normal wrap would split it.
        if (count == 6 && !name.isEmpty() && font.width(name) <= wrap
                && font.getSplitter().splitLines(line, wrap, net.minecraft.network.chat.Style.EMPTY)
                        .stream().noneMatch(part -> part.getString().contains(name))) {
            line = Component.literal("\"").append(Component.translatable(
                    "stardewcraft.cc.room_message.6", "\n" + name)).append("\"");
        }
        var lines = font.split(line, wrap);
        int lineHeight = StardewFonts.lineHeight(font);
        float y = Math.min(g.guiHeight() * pixel * 2 / 3, g.guiHeight() * pixel - 16 - lines.size() * lineHeight * 4 * zoom);
        g.pose().pushPose();
        g.pose().scale(1 / pixel, 1 / pixel, 1);
        g.pose().translate(Math.round(g.guiWidth() * pixel / 2), Math.round(y), 0);
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        g.setColor(0, 1, 0, opacity);
        g.blit(JUNIMO, -64, -112, 64, 64, (ticks / 2 % 8) * 16, 0, 16, 16, 128, 128);
        g.flush();
        g.setColor(1, 1, 1, 1);
        g.pose().translate(-width / 2f, 0, 0);
        g.pose().scale(4 * zoom, 4 * zoom, 1);
        int color = (Math.round(153 * opacity) << 24) | 0x381c09;
        for (int i = 0; i < lines.size(); i++) g.drawString(font, lines.get(i), 0, i * lineHeight, color, false);
        g.pose().popPose();
        RenderSystem.disableBlend();
    }
}
