package com.stardew.craft.client;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.stardew.craft.StardewCraft;
import com.stardew.craft.client.gui.common.StardewObjectDialogueScreen;
import com.stardew.craft.network.payload.CinemaReadingAdvancePayload;
import com.stardew.craft.network.payload.CinemaReadingPayload;
import com.stardew.craft.client.font.StardewFonts;
import com.stardew.craft.client.gui.common.StardewGuiViewport;
import com.stardew.craft.sound.ModSounds;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.network.chat.Component;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import com.stardew.craft.port.net.neoforged.fml.common.EventBusSubscriber;
import net.minecraftforge.fml.loading.FMLPaths;
import com.stardew.craft.port.net.neoforged.neoforge.client.event.ClientTickEvent;
import net.minecraftforge.client.event.RenderGuiEvent;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import com.stardew.craft.port.net.neoforged.neoforge.network.PacketDistributor;

import java.io.IOException;
import java.nio.file.Files;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@EventBusSubscriber(modid = StardewCraft.MODID, value = Dist.CLIENT)
public final class CinemaNarration {
    private static final Map<String, JsonObject> tables = new HashMap<>();
    private static CinemaReadingPayload pending;
    private static ClientLevel level;
    private static net.minecraft.client.gui.screens.Screen screen;
    private static boolean reportedMissing;
    private static String title;
    private static int visibleChars;
    private static long titleElapsed, lastTick;

    private CinemaNarration() {}

    public static void receive(CinemaReadingPayload page) {
        if (pending != null && pending.page().equals(page.page())) return;
        clear();
        level = Minecraft.getInstance().level;
        pending = page;
    }

    public static void clear() {
        var client = Minecraft.getInstance();
        if (screen != null && client.screen == screen) client.setScreen(null);
        screen = null;
        pending = null;
        level = null;
        title = null;
        visibleChars = 0;
        titleElapsed = 0;
        lastTick = 0;
    }

    @SubscribeEvent public static void tick(ClientTickEvent.Post event) {
        if (pending == null) return;
        var client = Minecraft.getInstance();
        if (client.level == null || client.level != level || client.player == null) {
            clear();
            return;
        }
        if (client.screen != null) {
            lastTick = 0;
            return;
        }
        if (title != null) {
            advanceTitle(client);
            return;
        }
        var page = pending;
        var text = page.guest() == null ? resolve(client.options.languageCode, page.text()) : guestPage(client, page);
        if (text == null) {
            if (!reportedMissing) {
                client.player.displayClientMessage(Component.translatable(page.guest() == null ? "stardewcraft.cinema.narration.missing" : "stardewcraft.cinema.dialogue.missing"), false);
                reportedMissing = true;
            }
            finish(page);
            return;
        }
        if (page.color() >= 0) {
            title = text.getString();
            lastTick = Util.getMillis();
            return;
        }
        if (page.guest() != null && page.guest().portrait()) {
            screen = new com.stardew.craft.client.gui.common.StardewNpcDialogueScreen(
                    page.guest().npc(), text.getString(), page.guest().friendship()).withAfterClose(() -> finish(page));
        } else screen = new StardewObjectDialogueScreen(List.of(text)).withAfterClose(() -> finish(page));
        client.setScreen(screen);
    }

    private static Component guestPage(Minecraft client, CinemaReadingPayload page) {
        var guest = page.guest();
        String locale = client.options.languageCode;
        if (guest.general()) {
            var template = resolve("characters", locale, page.text());
            if (template == null) return null;
            String line = template.getString().replace("{0}", NpcDisplayNames.translated(guest.npc()));
            if (!guest.snack().isEmpty()) {
                line = line.replace("{1}", com.stardew.craft.communitycenter.CinemaMenu.name(guest.snack(), guest.snack()).getString());
            }
            return Component.literal(line);
        }
        String line = guestText(locale, page.text(), guest.title());
        if (line == null) return null;
        String name = ClientPlayerDataCache.getPlayerDisplayName(client.player.getGameProfile().getName());
        line = com.stardew.craft.network.payload.OpenNpcDialogueScreenPayload.resolvePlayerDialogueText(line, name);
        if (guest.garble()) line = com.stardew.craft.shop.DwarfService.convertToDwarvish(line);
        return Component.literal(line);
    }

    private static void advanceTitle(Minecraft client) {
        long now = Util.getMillis();
        if (lastTick != 0) titleElapsed += now - lastTick;
        lastTick = now;
        int length = title.codePointCount(0, title.length());
        int visible = (int)Math.min(length, titleElapsed / 80);
        if (visible > visibleChars) {
            visibleChars = visible;
            client.getSoundManager().play(SimpleSoundInstance.forUI(ModSounds.DIALOGUE_CHARACTER.get(), 1f));
        }
        if (titleElapsed >= length * 80L + 2500) finish(pending);
    }

    @SubscribeEvent public static void drawTitle(RenderGuiEvent.Post event) {
        if (title == null || visibleChars == 0 || Minecraft.getInstance().screen != null) return;
        var g = event.getGuiGraphics();
        var font = StardewFonts.spriteTextColored();
        float scale = Math.min(4f * StardewFonts.readingScale() / StardewGuiViewport.renderScale(),
                (g.guiWidth() - 16f) / Math.max(1, font.width(title)));
        String drawn = title.substring(0, title.offsetByCodePoints(0, visibleChars));
        g.pose().pushPose();
        g.pose().translate(g.guiWidth() * .5f, g.guiHeight() * .80f, 0);
        g.pose().scale(scale, scale, 1);
        g.drawString(font, drawn, -font.width(title) / 2, -StardewFonts.lineHeight(font), 0xff000000 | pending.color(), true);
        g.pose().popPose();
    }

    @SubscribeEvent public static void logout(ClientPlayerNetworkEvent.LoggingOut event) {
        clear();
        tables.clear();
        reportedMissing = false;
    }

    private static void finish(CinemaReadingPayload page) {
        if (pending != page) return;
        clear();
        PacketDistributor.sendToServer(new CinemaReadingAdvancePayload(page.page()));
    }

    // A film pack may supply its own ordinary translation keys; the original lines ship in the
    // language files, and a local screening may still bind a separately installed table by locale.
    private static Component resolve(String locale, String key) {
        if ("MovieTheater_CurrentlyShowing".equals(key)) {
            var local = resolve("characters", locale, key);
            return local != null ? local : Component.translatable("stardewcraft.cinema.screening_busy");
        }
        return resolve("readings", locale, key);
    }

    public static String guestText(String locale, String key, String titleKey) {
        var line = resolve("reactions", locale, key);
        if (line == null) return null;
        String value = line.getString();
        // Some installed translations of Evelyn's classic-film line use {2} for the
        // same quoted movie title that the base table calls {0}.
        if (key.equals("Evelyn_love_AfterMovie")) value = value.replace("{2}", "{0}");
        if (value.contains("{0}")) {
            var name = resolve(locale, titleKey);
            if (name == null) return null;
            value = value.replace("{0}", name.getString());
        }
        return value.replace("{1}", "@");
    }

    private static Component resolve(String sheet, String locale, String key) {
        if (I18n.exists(key)) return Component.translatable(key);
        // The original lines ship in the language files (assets-src/cinema/ship_movie_text.py).
        // Read them raw: they carry the original {0} slots and may contain a literal %.
        String shipped = "stardewcraft.cinema.text." + sheet + "." + key;
        if (I18n.exists(shipped)) return Component.literal(net.minecraft.locale.Language.getInstance().getOrDefault(shipped));
        var text = tables.computeIfAbsent(sheet + "/" + locale, ignored -> loadTable(sheet, locale)).get(key);
        return text != null && text.isJsonPrimitive() ? Component.literal(text.getAsString()) : null;
    }

    private static JsonObject loadTable(String sheet, String locale) {
        if (!locale.matches("[a-z0-9_-]+")) return new JsonObject();
        var file = FMLPaths.CONFIGDIR.get().resolve("stardewcraft/cinema").resolve(sheet).resolve(locale + ".json");
        if (Files.isRegularFile(file)) {
            try (var input = Files.newBufferedReader(file)) {
                return JsonParser.parseReader(input).getAsJsonObject();
            } catch (IOException | RuntimeException e) {
                StardewCraft.LOGGER.warn("Cannot read cinema dialogue table {}", file, e);
            }
        }
        return new JsonObject();
    }
}
