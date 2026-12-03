package com.stardew.craft.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.stardew.craft.weather.GreenRainView;
import com.stardew.craft.weather.ModParticles;
import net.minecraft.client.Camera;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.resources.ResourceLocation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(LevelRenderer.class)
public abstract class GreenRainTextureMixin {
    @Shadow private ClientLevel level;
    @Unique private static final ResourceLocation stardewcraft$greenRain =
            ResourceLocation.fromNamespaceAndPath("stardewcraft", "textures/environment/green_rain.png");

    @ModifyExpressionValue(method = "renderSnowAndRain", at = @At(value = "FIELD",
            target = "Lnet/minecraft/client/renderer/LevelRenderer;RAIN_LOCATION:Lnet/minecraft/resources/ResourceLocation;"))
    private ResourceLocation stardewcraft$valleyRain(ResourceLocation normal, LightTexture light, float partialTick,
                                                     double cameraX, double cameraY, double cameraZ) {
        return GreenRainView.isActive(level, BlockPos.containing(cameraX, cameraY, cameraZ)) ? stardewcraft$greenRain : normal;
    }

    @ModifyExpressionValue(method = "tickRain", at = @At(value = "FIELD",
            target = "Lnet/minecraft/core/particles/ParticleTypes;RAIN:Lnet/minecraft/core/particles/SimpleParticleType;"))
    private SimpleParticleType stardewcraft$groundSplash(SimpleParticleType normal, Camera camera) {
        return GreenRainView.isActive(level, camera.getBlockPosition()) ? ModParticles.GREEN_RAIN_SPLASH.get() : normal;
    }
}
