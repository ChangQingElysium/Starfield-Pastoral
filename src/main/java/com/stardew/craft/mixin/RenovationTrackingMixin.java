package com.stardew.craft.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.stardew.craft.shop.RenovationVisit;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ChunkMap;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(ChunkMap.class)
abstract class RenovationTrackingMixin {
    @ModifyExpressionValue(method="updateChunkTracking",at=@At(value="INVOKE",target="Lnet/minecraft/server/level/ServerPlayer;chunkPosition()Lnet/minecraft/world/level/ChunkPos;"))
    private ChunkPos stardewcraft$viewResidence(ChunkPos actual,ServerPlayer player) {
        Vec3 eye=RenovationVisit.watchCenter(player);
        return eye==null ? actual : new ChunkPos(BlockPos.containing(eye));
    }
    @ModifyExpressionValue(method="updateChunkTracking",at=@At(value="INVOKE",target="Lnet/minecraft/server/level/ChunkMap;getPlayerViewDistance(Lnet/minecraft/server/level/ServerPlayer;)I"))
    private int stardewcraft$watchEntireResidence(int distance,ServerPlayer player) {
        return RenovationVisit.watchDistance(player,distance);
    }

}

@Mixin(targets="net.minecraft.server.level.ChunkMap$TrackedEntity")
abstract class RenovationEntityTrackingMixin {
    @org.spongepowered.asm.mixin.Shadow @org.spongepowered.asm.mixin.Final
    private net.minecraft.world.entity.Entity entity;
    @ModifyExpressionValue(method="updatePlayer",at=@At(value="INVOKE",target="Lnet/minecraft/server/level/ServerPlayer;position()Lnet/minecraft/world/phys/Vec3;"))
    private Vec3 stardewcraft$viewResidents(Vec3 actual,ServerPlayer player) {
        Vec3 eye=RenovationVisit.watchCenter(player);
        if (eye != null) return eye;
        return player.getChunkTrackingView() instanceof com.stardew.craft.interior.door.CabinDoorViews.View view
                ? view.trackingEye(actual,entity.chunkPosition()) : actual;
    }
    @ModifyExpressionValue(method="updatePlayer",at=@At(value="INVOKE",target="Lnet/minecraft/server/level/ChunkMap;getPlayerViewDistance(Lnet/minecraft/server/level/ServerPlayer;)I"))
    private int stardewcraft$trackResidenceEntities(int distance,ServerPlayer player) {
        return RenovationVisit.watchDistance(player,distance);
    }

}
