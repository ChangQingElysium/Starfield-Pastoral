package com.stardew.craft.client.weapon.glow;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.util.HashMap;
import java.util.Map;
import javax.annotation.Nullable;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceLocation;

/**
 * The blood moon's hand-drawn pixel art, read from {@code effect_art/blood_moon.json}. The sources are the scripts in
 * 建模试作/_Claude建模工作区/作品/黑暗剑血月/原画 (moon, corona, sigil, scythe), where every shape is set by hand.
 */
final class BloodMoonArt {
    private static final ResourceLocation FILE = ResourceLocation.fromNamespaceAndPath("stardewcraft", "effect_art/blood_moon.json");

    /** A grid sprite: its painted pixels, by grid position and palette letter. */
    static final class Sprite {
        final int w, h;
        final int[] x, y;
        final char[] ch;

        Sprite(int w, int h, int[] x, int[] y, char[] ch) {
            this.w = w;
            this.h = h;
            this.x = x;
            this.y = y;
            this.ch = ch;
        }
    }

    /**
     * The ground sigil, seen from above with the caster's front up: each pixel's centre (x right, y up, in pixels from the
     * middle), its square's turn (cos, sin), its element's angle clockwise from the front (0..1 of a turn), its radius in
     * pixels, its part letter and the moon seal it belongs to (1..8, 0 for none).
     */
    static final class Sigil {
        final float[] x, y, ca, sa, turn, radius;
        final char[] part;
        final byte[] seal;
        final float outer;

        Sigil(int n, float outer) {
            x = new float[n];
            y = new float[n];
            ca = new float[n];
            sa = new float[n];
            turn = new float[n];
            radius = new float[n];
            part = new char[n];
            seal = new byte[n];
            this.outer = outer;
        }
    }

    /** The scythe crescent: radius and arc position in pixels (+ leads), and palette letter. */
    static final class Scythe {
        final float[] r, s;
        final char[] ch;

        Scythe(int n) {
            r = new float[n];
            s = new float[n];
            ch = new char[n];
        }
    }

    static final Map<Character, Integer> PAL = new HashMap<>();
    static Sprite moon, eclipse, corona, coronaThin, diamond;
    static Sigil sigil;
    static Scythe scythe;
    private static boolean tried, ok;

    private BloodMoonArt() {
    }

    static int rgb(char c) {
        Integer v = PAL.get(c);
        return v == null ? 0xFF00FF : v;
    }

    /** True once the art is loaded. */
    static boolean ready() {
        if (tried) return ok;
        tried = true;
        try {
            var res = Minecraft.getInstance().getResourceManager().getResource(FILE);
            if (res.isEmpty()) return false;
            try (var reader = res.get().openAsReader()) {
                JsonObject root = JsonParser.parseReader(reader).getAsJsonObject();
                for (var e : root.getAsJsonObject("palette").entrySet()) PAL.put(e.getKey().charAt(0), e.getValue().getAsInt());
                moon = grid(root.getAsJsonArray("moon"));
                eclipse = grid(root.getAsJsonArray("eclipse"));
                corona = grid(root.getAsJsonArray("corona"));
                coronaThin = grid(root.getAsJsonArray("corona_thin"));
                diamond = grid(root.getAsJsonArray("diamond"));
                sigil = sigil(root.getAsJsonArray("sigil"), root.get("sigil_radius").getAsFloat());
                scythe = scythe(root.getAsJsonArray("scythe"));
                ok = true;
            }
        } catch (Exception ignored) {
            ok = false;
        }
        return ok;
    }

    @Nullable
    private static Sprite grid(JsonArray rows) {
        int h = rows.size(), w = rows.get(0).getAsString().length(), n = 0;
        for (JsonElement r : rows) for (char c : r.getAsString().toCharArray()) if (c != '.') n++;
        int[] xs = new int[n], ys = new int[n];
        char[] cs = new char[n];
        int k = 0;
        for (int y = 0; y < h; y++) {
            String row = rows.get(y).getAsString();
            for (int x = 0; x < row.length(); x++) {
                char c = row.charAt(x);
                if (c == '.') continue;
                xs[k] = x;
                ys[k] = y;
                cs[k++] = c;
            }
        }
        return new Sprite(w, h, xs, ys, cs);
    }

    private static Sigil sigil(JsonArray px, float outer) {
        Sigil g = new Sigil(px.size(), outer);
        for (int i = 0; i < px.size(); i++) {
            JsonArray e = px.get(i).getAsJsonArray();
            double r = e.get(0).getAsDouble(), a = e.get(1).getAsDouble(), du = e.get(2).getAsDouble(), dv = e.get(3).getAsDouble();
            String code = e.get(4).getAsString();
            double sa = Math.sin(a), ca = Math.cos(a);
            // outward (sin a, cos a), clockwise tangent (cos a, -sin a)
            g.x[i] = (float) (sa * (r + dv) + ca * du);
            g.y[i] = (float) (ca * (r + dv) - sa * du);
            g.ca[i] = (float) ca;
            g.sa[i] = (float) sa;
            double tu = a / (Math.PI * 2);
            g.turn[i] = (float) (tu - Math.floor(tu));
            g.radius[i] = (float) Math.hypot(g.x[i], g.y[i]);
            g.part[i] = code.charAt(0);
            g.seal[i] = (byte) (code.length() > 1 ? code.charAt(1) - '0' : 0);
        }
        return g;
    }

    private static Scythe scythe(JsonArray px) {
        Scythe g = new Scythe(px.size());
        for (int i = 0; i < px.size(); i++) {
            JsonArray e = px.get(i).getAsJsonArray();
            g.r[i] = e.get(0).getAsFloat();
            g.s[i] = e.get(1).getAsFloat();
            g.ch[i] = e.get(2).getAsString().charAt(0);
        }
        return g;
    }
}
