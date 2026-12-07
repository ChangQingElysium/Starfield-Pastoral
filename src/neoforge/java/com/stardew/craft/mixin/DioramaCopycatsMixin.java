package com.stardew.craft.mixin;

import com.stardew.craft.integration.xaero.XaeroMapMaterials;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(targets = "dev.diorama.data.Copycats", remap = false)
public abstract class DioramaCopycatsMixin {
    @Inject(method = "installed", at = @At("HEAD"), cancellable = true)
    private static void stardewcraft$sampleTemplateEntities(CallbackInfoReturnable<Boolean> callback) {
        callback.setReturnValue(true);
    }

    @Inject(method = "material", at = @At("HEAD"), cancellable = true)
    private static void stardewcraft$readTemplateMaterial(BlockEntity entity,
                                                        CallbackInfoReturnable<BlockState> callback) {
        BlockState material = XaeroMapMaterials.templateMaterial(entity);
        if (material != null && !material.isAir()) callback.setReturnValue(material);
    }
}
