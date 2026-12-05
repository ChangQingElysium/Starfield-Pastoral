package com.stardew.craft.client.texture;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.atlas.SpriteSource;
import net.minecraft.client.renderer.texture.atlas.SpriteSourceType;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.ResourceProvider;

import java.util.Optional;

/** Stitches one painted sign face for the local language. Changing language reloads the atlas. */
public record LocalizedSignSprite(ResourceLocation sprite, Map<String, ResourceLocation> variants) implements SpriteSource {
    public static final ResourceLocation ID = new ResourceLocation("stardewcraft", "localized_sign");
    public static final MapCodec<LocalizedSignSprite> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
            ResourceLocation.CODEC.fieldOf("sprite").forGetter(LocalizedSignSprite::sprite),
            com.stardew.craft.port.PortCodecs.optionalFieldOf(Codec.unboundedMap(Codec.STRING, ResourceLocation.CODEC), "variants", Map.of())
                    .forGetter(LocalizedSignSprite::variants)
    ).apply(instance, LocalizedSignSprite::new));
    public static final SpriteSourceType TYPE = new SpriteSourceType(CODEC.codec());

    public LocalizedSignSprite(ResourceLocation sprite) {
        this(sprite, Map.of());
    }

    @Override
    public void run(ResourceManager resources, Output output) {
        String language = Minecraft.getInstance().options.languageCode;
        findImage(resources, language).ifPresent(resource -> output.add(sprite, resource));
    }

    Optional<Resource> findImage(ResourceProvider resources, String language) {
        return resources.getResource(TEXTURE_ID_CONVERTER.idToFile(variants.getOrDefault(language, sprite.withSuffix("/" + language))))
                .or(() -> resources.getResource(TEXTURE_ID_CONVERTER.idToFile(sprite.withSuffix("/en_us"))))
                .or(() -> resources.getResource(TEXTURE_ID_CONVERTER.idToFile(sprite)));
    }

    @Override
    public SpriteSourceType type() {
        return TYPE;
    }
}
