package com.stardew.craft.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import java.util.Queue;
import net.minecraft.server.level.ChunkMap;
import net.minecraft.server.level.ServerLevel;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(ChunkMap.class)
abstract class ChunkMapShutdownMixin {
    @Shadow @Final private ServerLevel level;
    @Unique private int stardewcraft$shutdownUnloadsRemaining;

    // stopServer gives processUnloads an unlimited time budget. A holder whose
    // save future is done but whose generation still owns it can immediately
    // enqueue its own retry. Let the outer shutdown loop run generation tasks
    // before draining those newly queued callbacks.
    @ModifyExpressionValue(method = "processUnloads", at = @At(value = "INVOKE",
            target = "Ljava/util/Queue;size()I", remap = false))
    private int stardewcraft$startUnloadPass(int size) {
        stardewcraft$shutdownUnloadsRemaining = level.getServer().isStopped() ? size : -1;
        return size;
    }

    @WrapOperation(method = "processUnloads", at = @At(value = "INVOKE",
            target = "Ljava/util/Queue;poll()Ljava/lang/Object;", remap = false))
    private Object stardewcraft$pollPendingUnload(Queue<?> queue, Operation<Object> poll) {
        if (stardewcraft$shutdownUnloadsRemaining == 0) return null;
        if (stardewcraft$shutdownUnloadsRemaining > 0) stardewcraft$shutdownUnloadsRemaining--;
        return poll.call(queue);
    }
}
