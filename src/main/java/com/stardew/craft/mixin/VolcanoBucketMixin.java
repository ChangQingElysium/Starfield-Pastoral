package com.stardew.craft.mixin;

import com.llamalad7.mixinextras.sugar.Local;
import com.stardew.craft.gingerisland.VolcanoPassages;
import net.minecraft.core.BlockPos;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.item.BucketItem;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.material.Fluid;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(BucketItem.class)
abstract class VolcanoBucketMixin {
    @Shadow @Final private Fluid content;

    // Check the actual destination before the bucket places water, waterlogs a block,
    // or releases a mob. Vanilla/Forge and NeoForge use different overloads.
    @Inject(method = "emptyContents", at = @At("HEAD"), cancellable = true)
    private void stardewcraft$preventVolcanoWater(CallbackInfoReturnable<Boolean> callback,
            @Local(argsOnly = true) Level level, @Local(argsOnly = true) BlockPos pos) {
        if (content.is(FluidTags.WATER) && VolcanoPassages.blocksWaterPlacement(level, pos)) {
            callback.setReturnValue(false);
        }
    }
}
