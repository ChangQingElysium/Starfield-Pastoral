package com.stardew.craft.client.weapon.glow;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.util.HashMap;
import java.util.Map;
import javax.annotation.Nullable;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceLocation;

/**
 * A file of hand-drawn pixel sprites under {@code effect_art/}: a palette of letters and named grids, '.' for
 * empty. The sources are the art scripts in 建模试作/_Claude建模工作区/作品/&lt;weapon&gt;/原画.
 */
public final class PixelArtFile {
    /** One sprite: its painted pixels' grid positions and colours. */
    public record Sprite(int w, int h, int[] x, int[] y, int[] rgb) {}

    private final ResourceLocation file;
    private final Map<String, Sprite> sprites = new HashMap<>();
    private boolean tried;

    public PixelArtFile(String name) {
        file = ResourceLocation.fromNamespaceAndPath("stardewcraft", "effect_art/" + name + ".json");
    }

    @Nullable
    public Sprite get(String name) {
        if (!tried) load();
        return sprites.get(name);
    }

    private void load() {
        tried = true;
        try {
            var res = Minecraft.getInstance().getResourceManager().getResource(file);
            if (res.isEmpty()) return;
            try (var reader = res.get().openAsReader()) {
                JsonObject root = JsonParser.parseReader(reader).getAsJsonObject();
                Map<Character, Integer> pal = new HashMap<>();
                for (var e : root.getAsJsonObject("palette").entrySet()) pal.put(e.getKey().charAt(0), e.getValue().getAsInt());
                for (var e : root.entrySet()) {
                    if (!e.getValue().isJsonArray()) continue;
                    JsonArray rows = e.getValue().getAsJsonArray();
                    int h = rows.size(), w = rows.get(0).getAsString().length(), n = 0;
                    for (var r : rows) for (char c : r.getAsString().toCharArray()) if (c != '.') n++;
                    int[] xs = new int[n], ys = new int[n], cs = new int[n];
                    int k = 0;
                    for (int y = 0; y < h; y++) {
                        String row = rows.get(y).getAsString();
                        for (int x = 0; x < row.length(); x++) {
                            char c = row.charAt(x);
                            if (c == '.') continue;
                            xs[k] = x;
                            ys[k] = y;
                            cs[k++] = pal.getOrDefault(c, 0xFF00FF);
                        }
                    }
                    sprites.put(e.getKey(), new Sprite(w, h, xs, ys, cs));
                }
            }
        } catch (Exception ignored) {
            sprites.clear();
        }
    }
}
