package com.stardew.craft.client.gui.archive;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.stardew.craft.StardewCraft;
import com.stardew.craft.client.model.terrain.TerrainSeasonTextures;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.ResourceManagerReloadListener;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterClientReloadListenersEvent;

import java.io.Reader;
import java.util.HashMap;
import java.util.Map;

/**
 * Seasonal colours and sprites for the archive pages. Colours come from {@code stardewcraft:jei/archive_theme.json}
 * and sprites from {@code gui/sprites/jei/seasonal/<season>/}, so resource packs can restyle both.
 */
@EventBusSubscriber(modid = StardewCraft.MODID, bus = EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class ArchiveTheme {
    public static final String[] SEASONS = {"spring", "summer", "fall", "winter"};
    private static final ResourceLocation THEME = ResourceLocation.fromNamespaceAndPath(StardewCraft.MODID, "jei/archive_theme.json");
    private static final Map<String, Integer> FALLBACK = Map.ofEntries(
            Map.entry("txt", 0xFF3B2216), Map.entry("sub", 0xFF7D5232), Map.entry("hint", 0xFFA88660),
            Map.entry("gold", 0xFF8C4A00), Map.entry("acc", 0xFFC8682E), Map.entry("accHi", 0xFFF0A24E),
            Map.entry("ok", 0xFF3F7A1C), Map.entry("bad", 0xFFA8323C), Map.entry("strip", 0xFFECD09A),
            Map.entry("rule", 0xFFD9B47C), Map.entry("band", 0xFFCCA069), Map.entry("paper", 0xFFF7E6BF),
            Map.entry("lo", 0xFF97613E), Map.entry("o", 0xFF482F24));
    @SuppressWarnings("unchecked")
    private static volatile Map<String, Integer>[] colours = null;

    public final int season;

    private ArchiveTheme(int season) {
        this.season = season;
    }

    public static ArchiveTheme current() {
        int set;
        try {
            set = Minecraft.getInstance().level == null ? 2 : TerrainSeasonTextures.currentTextureSet();
        } catch (RuntimeException e) {
            set = 2;
        }
        return new ArchiveTheme(Math.floorMod(set, 4));
    }

    public ResourceLocation sprite(String name) {
        return ResourceLocation.fromNamespaceAndPath(StardewCraft.MODID, "jei/seasonal/" + SEASONS[season] + "/" + name);
    }

    public int colour(String key) {
        Map<String, Integer>[] table = colours;
        if (table == null) {
            table = load(Minecraft.getInstance().getResourceManager());
            colours = table;
        }
        Integer value = table[season].get(key);
        return value != null ? value : FALLBACK.getOrDefault(key, 0xFF000000);
    }

    public int txt() { return colour("txt"); }
    public int sub() { return colour("sub"); }
    public int hint() { return colour("hint"); }
    public int gold() { return colour("gold"); }

    @SuppressWarnings("unchecked")
    private static Map<String, Integer>[] load(ResourceManager resources) {
        Map<String, Integer>[] table = new Map[4];
        for (int i = 0; i < 4; i++) table[i] = new HashMap<>(FALLBACK);
        try {
            var resource = resources.getResource(THEME);
            if (resource.isPresent()) {
                try (Reader reader = resource.get().openAsReader()) {
                    JsonObject seasons = JsonParser.parseReader(reader).getAsJsonObject().getAsJsonObject("seasons");
                    for (int i = 0; i < 4; i++) {
                        if (seasons == null || !seasons.has(SEASONS[i])) continue;
                        for (var entry : seasons.getAsJsonObject(SEASONS[i]).entrySet()) {
                            String hex = entry.getValue().getAsString().replace("#", "");
                            int rgb = (int) Long.parseLong(hex, 16);
                            table[i].put(entry.getKey(), hex.length() <= 6 ? 0xFF000000 | rgb : rgb);
                        }
                    }
                }
            }
        } catch (Exception e) {
            StardewCraft.LOGGER.warn("Archive theme {} could not be read; using built-in colours", THEME, e);
        }
        return table;
    }

    @SubscribeEvent
    public static void register(RegisterClientReloadListenersEvent event) {
        event.registerReloadListener((ResourceManagerReloadListener) resources -> colours = null);
    }
}
