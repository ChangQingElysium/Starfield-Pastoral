package com.stardew.craft.client.texture;

import com.mojang.serialization.MapCodec;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.atlas.SpriteSource;
import net.minecraft.client.renderer.texture.atlas.SpriteSourceType;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.ResourceProvider;

import java.util.Optional;

/** Stitches one painted sign face for the local language. Changing language reloads the atlas. */
public record LocalizedSignSprite(ResourceLocation sprite) implements SpriteSource {
    public static final ResourceLocation ID = ResourceLocation.fromNamespaceAndPath("stardewcraft", "localized_sign");
    public static final MapCodec<LocalizedSignSprite> CODEC = ResourceLocation.CODEC.fieldOf("sprite")
            .xmap(LocalizedSignSprite::new, LocalizedSignSprite::sprite);
    public static final SpriteSourceType TYPE = new SpriteSourceType(CODEC);

    @Override
    public void run(ResourceManager resources, Output output) {
        String language = Minecraft.getInstance().options.languageCode;
        findImage(resources, language).ifPresent(resource -> output.add(sprite, resource));
    }

    Optional<Resource> findImage(ResourceProvider resources, String language) {
        return resources.getResource(TEXTURE_ID_CONVERTER.idToFile(sprite.withSuffix("/" + language)))
                .or(() -> resources.getResource(TEXTURE_ID_CONVERTER.idToFile(sprite.withSuffix("/en_us"))))
                .or(() -> resources.getResource(TEXTURE_ID_CONVERTER.idToFile(sprite)));
    }

    @Override
    public SpriteSourceType type() {
        return TYPE;
    }
}
