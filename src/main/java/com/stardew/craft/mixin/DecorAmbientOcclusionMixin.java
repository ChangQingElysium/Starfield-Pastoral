package com.stardew.craft.mixin;

import com.stardew.craft.StardewCraft;
import java.util.BitSet;
import net.minecraft.client.renderer.block.ModelBlockRenderer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ModelBlockRenderer.class)
public abstract class DecorAmbientOcclusionMixin {
    // Vanilla interpolates the four sampled light values with these coordinates and their complements.
    // Vertices past the root cell produce negative weights and can wrap the packed sky light to black.
    @Inject(method = "calculateShape", at = @At("RETURN"))
    private void stardewcraft$boundDecorLightWeights(BlockAndTintGetter level, BlockState state, BlockPos pos,
            int[] vertices, Direction direction, float[] bounds, BitSet flags, CallbackInfo ci) {
        if (bounds == null || !flags.get(1)) return;
        for (int i = 0; i < bounds.length; i++) {
            if (bounds[i] >= 0 && bounds[i] <= 1) continue;
            if (!state.getBlock().builtInRegistryHolder().key().location().getNamespace().equals(StardewCraft.MODID)) return;
            for (int j = i; j < bounds.length; j++) bounds[j] = Mth.clamp(bounds[j], 0, 1);
            return;
        }
    }
}
