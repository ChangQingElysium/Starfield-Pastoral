package com.stardew.craft.client.cutscene;

import com.mojang.blaze3d.platform.NativeImage;
import com.stardew.craft.StardewCraft;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.AbstractTexture;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FastColor.ABGR32;

import java.io.IOException;

/** The pool's bathing clothes cover only the event double. Keep both layers of the player's head. */
public final class SceneBathingSkin {
    private static final ResourceLocation BATHING = ResourceLocation.fromNamespaceAndPath(StardewCraft.MODID, "scene/bathing_farmer");
    private static AbstractTexture source;
    private static boolean registered;
    private static boolean femaleCut;
    private static boolean slimArms;

    private SceneBathingSkin() {}

    public static ResourceLocation dress(ResourceLocation skin, boolean female, boolean slim) {
        var mc = Minecraft.getInstance();
        var manager = mc.getTextureManager();
        var base = manager.getTexture(skin);
        if (source == base && femaleCut == female && slimArms == slim) return registered ? BATHING : skin;
        clear();
        source = base;
        femaleCut = female;
        slimArms = slim;
        var pattern = ResourceLocation.fromNamespaceAndPath(StardewCraft.MODID,
                "textures/event/penny/bathing_farmer_" + (female ? "f" : "m") + ".png");
        try (var stream = mc.getResourceManager().open(pattern); var mask = NativeImage.read(stream)) {
            var image = ScenePlayerEyelids.copySkin(base);
            if (image == null) return skin;
            try {
                int scale = image.getWidth() / 64;
                int tone = image.getPixelRGBA(12 * scale, 15 * scale - 1); // lower cheek on the base face
                for (int y = 16 * scale; y < image.getHeight(); y++) {
                    for (int x = 0; x < image.getWidth(); x++) {
                        int u = x / scale;
                        int v = y / scale;
                        if (slim) u = wideArmU(u, v);
                        int ink = mask.getPixelRGBA(u, v);
                        int shade = ABGR32.red(ink);
                        if (ABGR32.alpha(ink) != 0 && shade == ABGR32.green(ink) && shade == ABGR32.blue(ink)) {
                            ink = ABGR32.color(255, tint(tone >> 16, shade), tint(tone >> 8, shade), tint(tone, shade));
                        }
                        image.setPixelRGBA(x, y, ink);
                    }
                }
                manager.register(BATHING, new DynamicTexture(image));
                registered = true;
            } finally {
                if (!registered) image.close();
            }
        } catch (IOException ex) {
            StardewCraft.LOGGER.warn("Could not load pool bathing clothes {}", pattern, ex);
        }
        return registered ? BATHING : skin;
    }

    private static int tint(int channel, int shade) { return Math.min(255, (channel & 255) * shade / 225); }

    private static int wideArmU(int x, int y) {
        int origin = y >= 48 && x >= 32 && x < 48 ? 32 : y < 32 && x >= 40 && x < 56 ? 40 : -1;
        if (origin < 0) return x;
        int local = x - origin;
        if (local < 7) return x;
        return Math.min(origin + 15, x + 1);
    }

    public static void clear() {
        if (registered) Minecraft.getInstance().getTextureManager().release(BATHING);
        registered = false;
        source = null;
    }
}
