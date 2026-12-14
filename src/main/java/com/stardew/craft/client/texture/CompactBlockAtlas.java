package com.stardew.craft.client.texture;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.logging.LogUtils;
import com.stardew.craft.StardewCraft;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.renderer.texture.MipmapGenerator;
import net.minecraft.client.renderer.texture.SpriteContents;
import net.minecraft.client.resources.metadata.animation.AnimationMetadataSection;
import net.minecraft.client.resources.metadata.animation.FrameSize;

/** Use the first mip as the base image on renderers that cannot allocate the full block atlas. */
public final class CompactBlockAtlas {
    private CompactBlockAtlas() {}

    public static List<SpriteContents> fit(List<SpriteContents> sprites, int limit) {
        long pixels = 0;
        for (var sprite : sprites) pixels += (long) sprite.width() * sprite.height();
        if (pixels <= (long) limit * limit) return sprites;

        // SpriteLoader supplies an immutable list. The atlas takes ownership of the replacements.
        var result = new ArrayList<>(sprites);
        int count = 0;
        for (int i = 0; i < result.size(); i++) {
            var contents = result.get(i);
            var id = contents.name();
            if (!StardewCraft.MODID.equals(id.getNamespace()) || !id.getPath().startsWith("block/")
                    || contents.width() < 256 || contents.height() < 256
                    || (contents.width() | contents.height()) % 2 != 0
                    || contents.getClass() != SpriteContents.class
                    || contents.metadata().getSection(AnimationMetadataSection.SERIALIZER).isPresent()) continue;
            NativeImage image = contents.getOriginalImage();
            if (image.getWidth() != contents.width() || image.getHeight() != contents.height()) continue;

            NativeImage half = MipmapGenerator.generateMipLevels(new NativeImage[]{image}, 1)[1];
            try {
                result.set(i, new SpriteContents(id, new FrameSize(half.getWidth(), half.getHeight()), half, contents.metadata()));
            } catch (RuntimeException | Error failure) {
                half.close();
                throw failure;
            }
            contents.close();
            count++;
        }
        LogUtils.getLogger().info("[StardewCraft] Reduced {} large block sprites for texture limit {}", count, limit);
        return result;
    }
}
