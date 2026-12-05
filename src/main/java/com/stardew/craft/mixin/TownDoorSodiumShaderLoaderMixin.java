package com.stardew.craft.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.stardew.craft.client.interior.TownDoorShaderPatcher;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

/** Patch the terrain vertex source before Sodium preprocesses it. */
@Pseudo
@Mixin(targets = {"net.caffeinemc.mods.sodium.client.gl.shader.ShaderLoader",
        "me.jellysquid.mods.sodium.client.gl.shader.ShaderLoader"}, remap = false)
public abstract class TownDoorSodiumShaderLoaderMixin {
    @ModifyReturnValue(method = "getShaderSource", at = @At("RETURN"), require = 1)
    private static String stardewcraft$patch(String source) {
        return TownDoorShaderPatcher.transformSodiumVertex(source);
    }
}
