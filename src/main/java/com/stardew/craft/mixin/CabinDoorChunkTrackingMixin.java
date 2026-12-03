package com.stardew.craft.mixin;

import com.stardew.craft.interior.door.CabinDoorViews;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.network.protocol.game.ClientboundLevelChunkWithLightPacket;
import net.minecraft.server.level.ChunkMap;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.ChunkPos;
import org.apache.commons.lang3.mutable.MutableObject;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(ChunkMap.class)
abstract class CabinDoorChunkTrackingMixin {
    @Shadow @Final private ServerLevel level;

    // ChunkMap uses this list for newly ready chunks, block changes and light broadcasts.
    @Inject(method = "getPlayers", at = @At("RETURN"), cancellable = true)
    private void stardewcraft$includeExtraViews(ChunkPos pos, boolean border, CallbackInfoReturnable<List<ServerPlayer>> result) {
        List<ServerPlayer> expanded = null;
        for (var player : level.players()) {
            if (!CabinDoorViews.extra(player, pos) || result.getReturnValue().contains(player)) continue;
            if (border && CabinDoorViews.extra(player, new ChunkPos(pos.x - 1, pos.z))
                    && CabinDoorViews.extra(player, new ChunkPos(pos.x + 1, pos.z))
                    && CabinDoorViews.extra(player, new ChunkPos(pos.x, pos.z - 1))
                    && CabinDoorViews.extra(player, new ChunkPos(pos.x, pos.z + 1))) continue;
            if (expanded == null) expanded = new ArrayList<>(result.getReturnValue());
            expanded.add(player);
        }
        if (expanded != null) result.setReturnValue(expanded);
    }

    @Inject(method = "updateChunkTracking", at = @At("HEAD"), cancellable = true)
    private void stardewcraft$keepRemoteWatch(ServerPlayer player, ChunkPos pos,
            MutableObject<ClientboundLevelChunkWithLightPacket> packet, boolean before, boolean after, CallbackInfo ci) {
        if (before && !after && CabinDoorViews.extra(player, pos)) ci.cancel();
    }
}
