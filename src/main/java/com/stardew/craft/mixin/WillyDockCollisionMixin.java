package com.stardew.craft.mixin;

import com.stardew.craft.world.CollisionStateOverrides;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockCollisions;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.CollisionContext;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(BlockCollisions.class)
abstract class WillyDockCollisionMixin {
    @Shadow @Final private CollisionContext context;
    @Shadow @Final private BlockPos.MutableBlockPos pos;

    // Runs for every block cell of every collision query on both sides. A value hook avoids the
    // per-call Operation and argument array of a wrapper; vanilla reads the state at this.pos.
    @ModifyExpressionValue(method = "computeNext", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/level/BlockGetter;getBlockState(Lnet/minecraft/core/BlockPos;)Lnet/minecraft/world/level/block/state/BlockState;"))
    private BlockState stardewcraft$boatShape(BlockState state) {
        return CollisionStateOverrides.apply(state, this.pos, this.context);
    }
}
