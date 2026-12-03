package com.stardew.craft.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.stardew.craft.animal.runtime.LivestockEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.navigation.PathNavigation;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Slice;

@Mixin(PathNavigation.class)
abstract class PortLivestockWaypointMixin {
    @Shadow @Final protected Mob mob;

    // Forge 1.20.1 measures waypoint arrival from node + (width + 1) / 2.
    // 1.21.1 measures it from node + 0.5, retaining the mob's width-based reach tolerance.
    // A wide cow approaching a barn from the east would otherwise stop outside its doorway.
    @ModifyExpressionValue(method = "followThePath",
            slice = @Slice(from = @At(value = "INVOKE",
                    target = "Lnet/minecraft/world/level/pathfinder/Path;getNextNodePos()Lnet/minecraft/core/BlockPos;")),
            at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/Mob;getBbWidth()F"),
            require = 2, allow = 2)
    private float stardewcraft$centerLivestockWaypoint(float width) {
        return mob instanceof LivestockEntity ? 0.0F : width;
    }
}
