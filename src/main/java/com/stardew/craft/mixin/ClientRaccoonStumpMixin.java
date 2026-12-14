package com.stardew.craft.mixin;

import com.stardew.craft.forest.RaccoonStumpLayout;
import com.stardew.craft.forest.RaccoonStumpView;
import com.stardew.craft.forest.RaccoonStumpViewPayload;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Mixin(ClientLevel.class)
abstract class ClientRaccoonStumpMixin implements RaccoonStumpViewPayload.ClientView {
    @Unique private RaccoonStumpLayout stardewcraft$stump;

    @Unique private int stardewcraft$berryDay = Integer.MIN_VALUE;
    @Override public int stardewcraft$berryDay() { return stardewcraft$berryDay; }
    @Override public RaccoonStumpLayout stardewcraft$currentStump() { return stardewcraft$stump; }

    @Override public void stardewcraft$stumpLayout(RaccoonStumpLayout layout, int day) {
        stardewcraft$berryDay = day;
        stardewcraft$stump = layout;
    }

    // Both section deltas and ordinary block corrections after a click enter here.
    @ModifyVariable(method = "setServerVerifiedBlockState", at = @At("HEAD"), argsOnly = true, ordinal = 0)
    private BlockState stardewcraft$forestStump(BlockState actual, BlockPos pos, BlockState incoming, int flags) {
        return stardewcraft$stump != null && RaccoonStumpView.within(pos) ? stardewcraft$stump.project(pos, actual) : actual;
    }
}
