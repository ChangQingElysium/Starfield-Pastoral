package com.stardew.craft.client.cutscene;

import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.platform.NativeImage;
import com.stardew.craft.StardewCraft;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.AbstractTexture;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FastColor.ABGR32;
import org.lwjgl.opengl.GL11;

/** Temporary copy of the farmer's current skin, with the base face closed underneath the hat layer. */
public final class ScenePlayerEyelids {
    private static final ResourceLocation CLOSED = ResourceLocation.fromNamespaceAndPath(StardewCraft.MODID, "scene/player_closed_eyes");
    private static AbstractTexture source;
    private static boolean registered;

    private ScenePlayerEyelids() {}

    public static ResourceLocation closed(ResourceLocation skin) {
        var manager = Minecraft.getInstance().getTextureManager();
        var texture = manager.getTexture(skin);
        if (texture == source) return registered ? CLOSED : skin;
        clear();
        source = texture;
        NativeImage image = copySkin(texture);
        if (image == null) return skin;
        try {
            if (!closeEyes(image)) return skin;
            manager.register(CLOSED, new DynamicTexture(image));
            registered = true;
            return CLOSED;
        } finally {
            if (!registered) image.close();
        }
    }

    static NativeImage copySkin(AbstractTexture texture) {
        int previous = GL11.glGetInteger(GL11.GL_TEXTURE_BINDING_2D);
        try {
            texture.bind();
            int width = GL11.glGetTexLevelParameteri(GL11.GL_TEXTURE_2D, 0, GL11.GL_TEXTURE_WIDTH);
            int height = GL11.glGetTexLevelParameteri(GL11.GL_TEXTURE_2D, 0, GL11.GL_TEXTURE_HEIGHT);
            if (width < 64 || width % 64 != 0 || height != width) return null;
            NativeImage image = new NativeImage(width, height, false);
            try {
                image.downloadTexture(0, false);
                return image;
            } catch (RuntimeException | Error error) {
                image.close();
                throw error;
            }
        } finally {
            GlStateManager._bindTexture(previous);
        }
    }

    static boolean closeEyes(NativeImage image) {
        int scale = image.getWidth() / 64;
        // A custom face can put its eyes one row higher/lower than the vanilla skins.
        // Require two eye markings so an unrecognisable mask or printed face is left intact.
        for (int row : new int[]{12, 11, 13}) {
            if (!eyeMark(image, 9, 10, row, scale) || !eyeMark(image, 14, 13, row, scale)) continue;
            for (int first : new int[]{9, 13}) {
                for (int x = first * scale; x < (first + 2) * scale; x++) {
                    for (int y = 0; y < scale; y++) {
                        int skin = image.getPixelRGBA(x, (row + 1) * scale + y);
                        // The source eyelid has a warm crease adjoining the cheek colour.
                        if (2 * y < scale) skin = ABGR32.color(ABGR32.alpha(skin),
                                ABGR32.blue(skin) * 72 / 100, ABGR32.green(skin) * 73 / 100, ABGR32.red(skin) * 86 / 100);
                        image.setPixelRGBA(x, row * scale + y, skin);
                    }
                }
            }
            return true;
        }
        return false;
    }

    private static boolean eyeMark(NativeImage image, int outer, int inner, int row, int scale) {
        int white = image.getPixelRGBA(outer * scale + scale / 2, row * scale + scale / 2);
        int iris = image.getPixelRGBA(inner * scale + scale / 2, row * scale + scale / 2);
        int cheek = image.getPixelRGBA(inner * scale + scale / 2, (row + 1) * scale + scale / 2);
        int light = ABGR32.red(white) + 2 * ABGR32.green(white) + ABGR32.blue(white);
        int dark = ABGR32.red(iris) + 2 * ABGR32.green(iris) + ABGR32.blue(iris);
        return ABGR32.alpha(white) > 240 && ABGR32.alpha(iris) > 240 && ABGR32.alpha(cheek) > 240
                && light > 500 && light - dark > 180 && iris != cheek;
    }

    public static void clear() {
        if (registered) Minecraft.getInstance().getTextureManager().release(CLOSED);
        registered = false;
        source = null;
    }
}
