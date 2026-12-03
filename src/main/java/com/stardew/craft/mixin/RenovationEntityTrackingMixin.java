package com.stardew.craft.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.stardew.craft.shop.RenovationVisit;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(targets="net.minecraft.server.level.ChunkMap$TrackedEntity")
abstract class RenovationEntityTrackingMixin {
    @org.spongepowered.asm.mixin.Shadow @org.spongepowered.asm.mixin.Final
    private net.minecraft.world.entity.Entity entity;
    @ModifyExpressionValue(method="updatePlayer",at=@At(value="INVOKE",target="Lnet/minecraft/server/level/ServerPlayer;position()Lnet/minecraft/world/phys/Vec3;"))
    private Vec3 stardewcraft$viewResidents(Vec3 actual,ServerPlayer player) {
        return com.stardew.craft.interior.door.CabinDoorViews.trackingEye(player, actual, entity.chunkPosition());
    }
    @ModifyExpressionValue(method="updatePlayer",at=@At(value="FIELD",target="Lnet/minecraft/server/level/ChunkMap;viewDistance:I"))
    private int stardewcraft$trackResidenceEntities(int distance,ServerPlayer player) {
        return RenovationVisit.watchDistance(player,distance);
    }

}
