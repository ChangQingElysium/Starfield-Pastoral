package com.stardew.craft.mixin;

import com.google.common.collect.BiMap;
import com.stardew.craft.client.texture.LocalizedSignSprite;
import com.stardew.craft.client.texture.CinemaFloorTiles;
import com.stardew.craft.client.texture.GreenhouseGlazing;
import net.minecraft.client.renderer.texture.atlas.SpriteSourceType;
import net.minecraft.client.renderer.texture.atlas.SpriteSources;
import net.minecraft.resources.ResourceLocation;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(SpriteSources.class)
abstract class LocalizedSignAtlasMixin {
    @Shadow @Final private static BiMap<ResourceLocation, SpriteSourceType> TYPES;

    @Inject(method = "<clinit>", at = @At("TAIL"))
    private static void stardewcraft$registerSignSprite(CallbackInfo ci) {
        TYPES.put(GreenhouseGlazing.ID, GreenhouseGlazing.TYPE);
        TYPES.put(CinemaFloorTiles.ID, CinemaFloorTiles.TYPE);
        TYPES.put(LocalizedSignSprite.ID, LocalizedSignSprite.TYPE);
    }
}
