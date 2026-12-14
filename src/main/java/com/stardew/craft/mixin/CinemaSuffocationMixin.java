package com.stardew.craft.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.stardew.craft.communitycenter.CinemaBoxOfficeView;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(Entity.class)
abstract class CinemaSuffocationMixin {
    // ForgeGradle's patched dev jar recompiles the lambda. Production uses the SRG name.
    @WrapOperation(method = {"lambda$isInWall$11", "lambda$isInWall$2", "m_201940_"}, remap = false,
            at = @At(value = "INVOKE", remap = true,
            target = "Lnet/minecraft/world/level/Level;getBlockState(Lnet/minecraft/core/BlockPos;)Lnet/minecraft/world/level/block/state/BlockState;"))
    private BlockState stardewcraft$eyeBlock(Level level, BlockPos pos, Operation<BlockState> original) {
        var state = original.call(level, pos);
        if ((Object)this instanceof ServerPlayer player && com.stardew.craft.forest.RaccoonStumpView.within(pos))
            return com.stardew.craft.forest.RaccoonStumpView.collision(player, pos, state);
        return (Object)this instanceof ServerPlayer viewer ? CinemaBoxOfficeView.collision(viewer, pos, state) : state;
    }
}
