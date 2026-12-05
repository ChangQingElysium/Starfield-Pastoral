package com.stardew.craft.client.texture;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.serialization.Codec;
import com.stardew.craft.StardewCraft;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.SpriteContents;
import net.minecraft.client.renderer.texture.atlas.SpriteSource;
import net.minecraft.client.renderer.texture.atlas.SpriteSourceType;
import net.minecraft.client.resources.metadata.animation.FrameSize;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.client.resources.metadata.animation.AnimationMetadataSection;
import net.minecraft.util.FastColor;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.InputStream;

/** Bind the original Back layer artwork, including the locale-specific Joja floor lettering. */
public final class CinemaFloorTiles implements SpriteSource {
    public static final ResourceLocation ID = new ResourceLocation("stardewcraft", "cinema_floor_tiles");
    public static final SpriteSourceType TYPE = new SpriteSourceType(Codec.unit(new CinemaFloorTiles()));
    private static final int[] RUNNER = {136, 137, 138, 139, 152, 153, 168, 169};

    @Override
    public void run(ResourceManager resources, Output output) {
        String language = Minecraft.getInstance().options.languageCode;
        String suffix = language.startsWith("en_") ? "" : language.startsWith("ru_") ? "_ru" : "_international";
        bind(resources, output, "community", "community");
        bind(resources, output, "joja", "joja" + suffix);
    }

    private static void bind(ResourceManager resources, Output output, String route, String filename) {
        var source = new ResourceLocation("stardewcraft", "textures/cinema_maps/" + filename + ".png");
        try (InputStream in = resources.open(source)) {
            BufferedImage sheet = ImageIO.read(in);
            if (sheet == null || sheet.getWidth() != 176 || sheet.getHeight() != 64) {
                throw new IOException("Expected eleven by four cinema floor tiles");
            }
            for (int tile : RUNNER) add(output, route, sheet, tile);
            for (int row = 0; row < 4; row++) {
                for (int column = 0; column < 7; column++) add(output, route, sheet, 129 + row * 16 + column);
            }
        } catch (IOException ex) {
            StardewCraft.LOGGER.warn("Could not load cinema floor material {}", filename, ex);
        }
    }

    private static ResourceLocation sprite(String route, int tile) {
        return new ResourceLocation("stardewcraft", "cinema/foyer_tiles/" + route + "/" + tile);
    }

    private static void add(Output output, String route, BufferedImage sheet, int tile) {
        var id = sprite(route, tile);
        output.add(id, () -> {
            var image = new NativeImage(16, 16, false);
            for (int y = 0; y < 16; y++) {
                for (int x = 0; x < 16; x++) {
                    int argb = sheet.getRGB((tile % 16 - 1) * 16 + x, (tile / 16 - 8) * 16 + y);
                    image.setPixelRGBA(x, y, FastColor.ABGR32.color(FastColor.ARGB32.alpha(argb), FastColor.ARGB32.blue(argb), FastColor.ARGB32.green(argb), FastColor.ARGB32.red(argb)));
                }
            }
            return new SpriteContents(id, new FrameSize(16, 16), image, AnimationMetadataSection.EMPTY);
        });
    }

    @Override
    public SpriteSourceType type() {
        return TYPE;
    }
}
