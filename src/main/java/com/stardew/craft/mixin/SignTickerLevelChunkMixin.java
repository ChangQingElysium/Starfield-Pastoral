package com.stardew.craft.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.stardew.craft.block.IdleSignTickers;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * A vanilla sign's ticker only clears a departed editor, so it is registered only while the sign has one.
 * {@link SignTickerSignBlockEntityMixin} re-evaluates the ticker whenever the editor appears or goes away.
 */
@Mixin(LevelChunk.class)
public abstract class SignTickerLevelChunkMixin {
    @WrapOperation(
            method = "updateBlockEntityTicker",
            at = @At(value = "INVOKE",
                    target = "Lnet/minecraft/world/level/block/state/BlockState;getTicker(Lnet/minecraft/world/level/Level;Lnet/minecraft/world/level/block/entity/BlockEntityType;)Lnet/minecraft/world/level/block/entity/BlockEntityTicker;"))
    private BlockEntityTicker<?> stardewcraft$skipIdleSignTicker(BlockState state, Level level, BlockEntityType<?> type,
                                                                 Operation<BlockEntityTicker<?>> original,
                                                                 @Local(argsOnly = true) BlockEntity blockEntity) {
        BlockEntityTicker<?> ticker = original.call(state, level, type);
        return ticker != null && IdleSignTickers.idle(blockEntity, state) ? null : ticker;
    }
}
