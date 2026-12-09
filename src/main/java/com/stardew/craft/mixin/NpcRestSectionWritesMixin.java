package com.stardew.craft.mixin;

import com.stardew.craft.npc.runtime.NpcRestCollision;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunkSection;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** A write count per chunk section, so a cached NPC collision notices any block change around it. */
@Mixin(LevelChunkSection.class)
abstract class NpcRestSectionWritesMixin implements NpcRestCollision.SectionWrites {
    @Unique private int stardewcraft$writes;

    @Inject(method = "setBlockState(IIILnet/minecraft/world/level/block/state/BlockState;Z)Lnet/minecraft/world/level/block/state/BlockState;", at = @At("RETURN"))
    private void stardewcraft$countWrite(int x, int y, int z, BlockState state, boolean useLocks, CallbackInfoReturnable<BlockState> callback) {
        stardewcraft$writes++;
    }

    @Override
    public int stardewcraft$writes() {
        return stardewcraft$writes;
    }

    @Override
    public void stardewcraft$invalidate() {
        stardewcraft$writes++;
    }
}
