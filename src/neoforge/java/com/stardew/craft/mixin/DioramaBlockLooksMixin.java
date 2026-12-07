package com.stardew.craft.mixin;

import com.stardew.craft.client.model.terrain.TerrainSeasonTextures;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(targets = "dev.diorama.bake.BlockLooks", remap = false)
public abstract class DioramaBlockLooksMixin {
    @Unique private static int stardewcraft$bakedSeason = -1;

    @Inject(method = "build", at = @At("RETURN"))
    private static void stardewcraft$recordBakedSeason(CallbackInfoReturnable<Object> callback) {
        stardewcraft$bakedSeason = TerrainSeasonTextures.currentTextureSet();
    }

    @Inject(method = "isStale", at = @At("HEAD"), cancellable = true)
    private static void stardewcraft$refreshSeasonColours(CallbackInfoReturnable<Boolean> callback) {
        if (stardewcraft$bakedSeason >= 0
                && stardewcraft$bakedSeason != TerrainSeasonTextures.currentTextureSet()) {
            callback.setReturnValue(true);
        }
    }
}
