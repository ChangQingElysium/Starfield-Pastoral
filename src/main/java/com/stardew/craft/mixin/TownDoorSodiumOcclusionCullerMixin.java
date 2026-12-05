package com.stardew.craft.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.stardew.craft.client.interior.TownDoorRenderContext;
import net.minecraft.core.SectionPos;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/** Disable cave occlusion and start discovery at the destination only during nested views. */
@Pseudo
@Mixin(targets = {"net.caffeinemc.mods.sodium.client.render.chunk.occlusion.OcclusionCuller",
        "me.jellysquid.mods.sodium.client.render.chunk.occlusion.OcclusionCuller"}, remap = false)
public abstract class TownDoorSodiumOcclusionCullerMixin {
    @ModifyVariable(method = "findVisible", at = @At("HEAD"), argsOnly = true, ordinal = 0, require = 1)
    private boolean stardewcraft$keepRemoteGroundVisible(boolean useOcclusionCulling) {
        return TownDoorRenderContext.isRendering() ? false : useOcclusionCulling;
    }

    // Both supported package layouts call Viewport.getChunkCoord here. Its SectionPos
    // descriptor also has different names in development and Fabric's production namespace.
    @ModifyExpressionValue(method = {"init", "initWithinWorld"}, at = @At(value = "INVOKE", target = "getChunkCoord"), require = 2)
    private SectionPos stardewcraft$destinationOrigin(SectionPos original) {
        SectionPos origin = TownDoorRenderContext.discoveryOrigin();
        return origin != null ? origin : original;
    }
}
