package com.stardew.craft.mixin;

import com.stardew.craft.compat.render.TownDoorRendererCompatibility;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.stardew.craft.client.interior.TownDoorRenderContext;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

/** Sodium's box viewport accepts an absolute centre and three independent half-extents. */
@Pseudo
@Mixin(targets = {"net.caffeinemc.mods.sodium.client.render.viewport.Viewport",
        "me.jellysquid.mods.sodium.client.render.viewport.Viewport"}, remap = false)
public abstract class TownDoorSodiumViewportMixin implements TownDoorRendererCompatibility.TerrainViewport {
    @ModifyReturnValue(method = "isBoxVisible(IIIFFF)Z", at = @At("RETURN"), require = 1)
    private boolean stardewcraft$cullOutsideDoorway(boolean visible, int x, int y, int z, float rx, float ry, float rz) {
        return visible && !TownDoorRenderContext.isWorldBoxOutsidePortalView(
                (double)x - rx, (double)y - ry, (double)z - rz, (double)x + rx, (double)y + ry, (double)z + rz);
    }
}
