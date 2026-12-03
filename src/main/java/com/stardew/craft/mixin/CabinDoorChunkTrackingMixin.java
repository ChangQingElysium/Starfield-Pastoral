package com.stardew.craft.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.stardew.craft.cutscene.data.KrobusCove;
import com.stardew.craft.cutscene.server.ServerCutsceneTracker;
import com.stardew.craft.interior.door.CabinDoorViews;
import com.stardew.craft.shop.RenovationVisit;
import java.util.function.Consumer;
import net.minecraft.network.protocol.game.ClientboundSetChunkCacheCenterPacket;
import net.minecraft.server.level.ChunkMap;
import net.minecraft.server.level.ChunkTrackingView;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.ChunkPos;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ChunkMap.class)
abstract class CabinDoorChunkTrackingMixin {
    @Shadow abstract int getPlayerViewDistance(ServerPlayer player);
    @Shadow private void applyChunkTrackingView(ServerPlayer player, ChunkTrackingView view) { throw new AssertionError(); }

    @Inject(method = "updateChunkTracking", at = @At("HEAD"), cancellable = true)
    private void stardewcraft$watchCabinThreshold(ServerPlayer player, CallbackInfo ci) {
        var centers = ServerCutsceneTracker.isKrobusCoveViewer(player) ? java.util.List.of(KrobusCove.VIEW)
                : RenovationVisit.eye(player)==null ? CabinDoorViews.centers(player) : java.util.List.<ChunkPos>of();
        if (centers.isEmpty()) return;
        var previous = player.getChunkTrackingView();
        var center = player.chunkPosition();
        var extension = new CabinDoorViews.View(new ChunkTrackingView.Positioned(center,getPlayerViewDistance(player)),centers);
        if (!extension.equals(previous)) {
            var oldLocal = previous instanceof CabinDoorViews.View v ? v.local() : previous;
            if (!(oldLocal instanceof ChunkTrackingView.Positioned located) || !located.center().equals(center))
                player.connection.send(new ClientboundSetChunkCacheCenterPacket(center.x,center.z));
            applyChunkTrackingView(player,extension);
        }
        ci.cancel();
    }

    @WrapOperation(method = "applyChunkTrackingView", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/server/level/ChunkTrackingView;difference(Lnet/minecraft/server/level/ChunkTrackingView;Lnet/minecraft/server/level/ChunkTrackingView;Ljava/util/function/Consumer;Ljava/util/function/Consumer;)V"))
    private void stardewcraft$keepOverlappingChunks(ChunkTrackingView before, ChunkTrackingView after, Consumer<ChunkPos> added,
            Consumer<ChunkPos> removed, Operation<Void> original) {
        if (!(before instanceof CabinDoorViews.View) && !(after instanceof CabinDoorViews.View)) {
            original.call(before,after,added,removed);
            return;
        }
        before.forEach(pos -> { if (!after.contains(pos)) removed.accept(pos); });
        after.forEach(pos -> { if (!before.contains(pos)) added.accept(pos); });
    }
}
