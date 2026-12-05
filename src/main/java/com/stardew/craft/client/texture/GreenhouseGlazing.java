package com.stardew.craft.client.texture;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.serialization.Codec;
import com.stardew.craft.StardewCraft;
import com.stardew.craft.client.hud.StardewTimeHud;
import com.stardew.craft.core.ModDimensions;
import com.stardew.craft.weather.ClientWeatherCache;
import java.awt.image.BufferedImage;
import java.io.IOException;
import javax.imageio.ImageIO;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.SpriteContents;
import net.minecraft.client.renderer.texture.SpriteTicker;
import net.minecraft.client.renderer.texture.atlas.SpriteSource;
import net.minecraft.client.renderer.texture.atlas.SpriteSourceType;
import net.minecraft.client.resources.metadata.animation.FrameSize;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.client.resources.metadata.animation.AnimationMetadataSection;
import net.minecraft.util.FastColor;
import net.minecraft.util.Mth;

/** All farm interiors share the same sky. Change a single atlas sprite without rebuilding chunks. */
public final class GreenhouseGlazing implements SpriteSource {
    public static final ResourceLocation ID = new ResourceLocation("stardewcraft", "greenhouse_glazing");
    public static final SpriteSourceType TYPE = new SpriteSourceType(Codec.unit(new GreenhouseGlazing()));
    private static final ResourceLocation SPRITE = new ResourceLocation("stardewcraft", "greenhouse/glazing");

    @Override
    public SpriteSourceType type() { return TYPE; }

    @Override
    public void run(ResourceManager resources, Output output) {
        output.add(SPRITE, () -> {
            try {
                return new WindowContents(read(resources, "day"), read(resources, "dusk"), read(resources, "night"));
            } catch (IOException ex) {
                StardewCraft.LOGGER.error("Could not load greenhouse glazing", ex);
                return null;
            }
        });
    }

    private static BufferedImage read(ResourceManager resources, String name) throws IOException {
        var id = new ResourceLocation("stardewcraft", "textures/environment/greenhouse/" + name + ".png");
        try (var stream = resources.open(id)) {
            var image = ImageIO.read(stream);
            if (image == null || image.getWidth() != 1024 || image.getHeight() != 512)
                throw new IOException("Invalid greenhouse sheet " + id);
            return image;
        }
    }

    private static NativeImage mix(BufferedImage a, BufferedImage b, int step) {
        var out = new NativeImage(a.getWidth(), a.getHeight(), false);
        for (int y = 0; y < a.getHeight(); y++) for (int x = 0; x < a.getWidth(); x++) {
            int first = a.getRGB(x, y);
            int color = step == 0 ? first : FastColor.ARGB32.lerp(step / 4f, first, b.getRGB(x, y));
            out.setPixelRGBA(x, y, FastColor.ABGR32.color(FastColor.ARGB32.alpha(color), FastColor.ARGB32.blue(color), FastColor.ARGB32.green(color), FastColor.ARGB32.red(color)));
        }
        return out;
    }

    private static final class WindowContents extends SpriteContents {
        private final BufferedImage day, dusk, night;
        private final SpriteContents[] frames = new SpriteContents[10];
        private int mipLevel;

        WindowContents(BufferedImage day, BufferedImage dusk, BufferedImage night) {
            super(SPRITE, new FrameSize(day.getWidth(), day.getHeight()), mix(day, day, 0), AnimationMetadataSection.EMPTY);
            this.day = day;
            this.dusk = dusk;
            this.night = night;
        }

        @Override
        public void increaseMipLevel(int level) {
            super.increaseMipLevel(level);
            mipLevel = level;
        }

        private SpriteContents frame(int key) {
            if (key == 0) return this;
            if (frames[key] == null) {
                var a = key <= 4 || key == 9 ? day : dusk;
                var b = key <= 4 ? dusk : night;
                int blend = key == 9 ? 2 : key <= 4 ? key : key - 4;
                frames[key] = new SpriteContents(SPRITE, new FrameSize(width(), height()), mix(a, b, blend), AnimationMetadataSection.EMPTY);
                frames[key].increaseMipLevel(mipLevel);
            }
            return frames[key];
        }

        @Override
        public SpriteTicker createTicker() {
            return new SpriteTicker() {
                int previous = -1;
                @Override public void tickAndUpload(int x, int y) {
                    var mc = Minecraft.getInstance();
                    if (mc.level == null || mc.level.dimension() != ModDimensions.STARDEW_VALLEY) return;
                    var clock = StardewTimeHud.getClientTimeCache();
                    int season = clock.getCurrentSeason();
                    int sunset = (season == 3 ? 15 : season == 2 ? 17 : 18) * 60;
                    int time = clock.getCurrentTime();
                    int key = time < 360 ? 8 : Mth.clamp(Math.round((time - sunset) / 15f), 0, 8);
                    if (key < 5) {
                        String weather = ClientWeatherCache.getCurrentWeather(mc.level.dimension());
                        if (weather.equals("Rain") || weather.equals("Storm") || weather.equals("GreenRain")) key = 9;
                    }
                    if (key != previous) {
                        frame(key).uploadFirstFrame(x, y);
                        previous = key;
                    }
                }
                @Override public void close() {}
            };
        }

        @Override public void close() {
            for (var frame : frames) if (frame != null) frame.close();
            super.close();
        }
    }
}
