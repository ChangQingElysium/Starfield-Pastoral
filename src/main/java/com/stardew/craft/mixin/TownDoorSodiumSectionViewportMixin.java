package com.stardew.craft.mixin;

import com.stardew.craft.compat.render.TownDoorRendererCompatibility;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.stardew.craft.client.interior.TownDoorRenderContext;
import org.joml.FrustumIntersection;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

/** Section centres are world coordinates; Sodium's tree node centres are camera-relative. */
@Pseudo
@Mixin(targets = "net.caffeinemc.mods.sodium.client.render.viewport.Viewport", remap = false)
public abstract class TownDoorSodiumSectionViewportMixin implements TownDoorRendererCompatibility.TerrainViewport {
    @ModifyReturnValue(method = "isBoxVisible(III)Z", at = @At("RETURN"))
    private boolean stardewcraft$section(boolean visible, int x, int y, int z) {
        return visible && !TownDoorRenderContext.isWorldBoxOutsidePortalView(
                x - 9.125, y - 9.125, z - 9.125, x + 9.125, y + 9.125, z + 9.125);
    }

    @ModifyReturnValue(method = "isBoxVisibleLooser", at = @At("RETURN"))
    private boolean stardewcraft$expandedSection(boolean visible, int x, int y, int z) {
        return visible && !TownDoorRenderContext.isWorldBoxOutsidePortalView(
                x - 10.125, y - 10.125, z - 10.125, x + 10.125, y + 10.125, z + 10.125);
    }

    @ModifyReturnValue(method = "isBoxVisibleDirect", at = @At("RETURN"))
    private boolean stardewcraft$node(boolean visible, float x, float y, float z, float radius) {
        return visible && !TownDoorRenderContext.isCameraBoxOutsidePortalView(
                x - radius, y - radius, z - radius, x + radius, y + radius, z + radius);
    }

    @ModifyReturnValue(method = "getBoxIntersectionDirect", at = @At("RETURN"))
    private int stardewcraft$treeIntersection(int result, float x, float y, float z, float radius) {
        if (!TownDoorRenderContext.isRendering() || TownDoorRenderContext.isShadowPass()
                || result >= 0 || result == FrustumIntersection.OUTSIDE) return result;
        if (TownDoorRenderContext.isCameraBoxOutsidePortalView(
                x - radius, y - radius, z - radius, x + radius, y + radius, z + radius)) return FrustumIntersection.OUTSIDE;
        // A branch entirely inside Sodium's camera frustum can still straddle the aperture.
        return FrustumIntersection.INTERSECT;
    }
}
