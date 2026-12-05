package com.stardew.craft.mixin;

import com.stardew.craft.lostandfound.MartReturns;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(LevelChunk.class)
public abstract class MartPlacementMixin {
    @Inject(method = "setBlockState", at = @At("RETURN"))
    private void stardewcraft$forgetRemovedStoreProperty(BlockPos pos, BlockState state, boolean moving,
                                                         CallbackInfoReturnable<BlockState> result) {
        if (!MartReturns.inside(pos)) return;
        var old = result.getReturnValue();
        if (old != null && !old.is(state.getBlock()) && ((LevelChunk)(Object)this).getLevel() instanceof ServerLevel level)
            MartReturns.removed(level, pos);
    }
}
