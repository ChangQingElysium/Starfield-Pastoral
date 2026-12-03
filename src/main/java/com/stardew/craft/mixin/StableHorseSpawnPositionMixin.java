package com.stardew.craft.mixin;

import com.stardew.craft.horse.StableHorses;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundAddEntityPacket;
import net.minecraft.network.protocol.game.VecDeltaCodec;
import net.minecraft.server.level.ServerEntity;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.animal.horse.Horse;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Entity.class)
abstract class StableHorseSpawnPositionMixin {
    @Inject(method = "getAddEntityPacket", at = @At("HEAD"), cancellable = true)
    private void stardewcraft$spawnRecalledHorseAtDestination(ServerEntity tracker,
            CallbackInfoReturnable<Packet<ClientGamePacketListener>> callback) {
        if (!((Object) this instanceof Horse horse) || !StableHorses.isStableHorse(horse)) return;

        // ChunkMap pairs new observers before sending movement. A horse spawned in the
        // unloaded source chunk never ticks the interpolation to its destination.
        var delta = new VecDeltaCodec();
        delta.setBase(tracker.getPositionBase());
        var pos = horse.trackingPosition();
        if (fitsRelativeMove(delta.encodeX(pos)) && fitsRelativeMove(delta.encodeY(pos))
                && fitsRelativeMove(delta.encodeZ(pos))) return;

        // The next tracker update is absolute. Existing observers keep their normal stream.
        callback.setReturnValue(new ClientboundAddEntityPacket(horse.getId(), horse.getUUID(),
                pos.x, pos.y, pos.z, horse.getXRot(), horse.getYRot(), horse.getType(), 0,
                horse.getDeltaMovement(), horse.getYHeadRot()));
    }

    @org.spongepowered.asm.mixin.Unique
    private static boolean fitsRelativeMove(long offset) {
        return offset >= Short.MIN_VALUE && offset <= Short.MAX_VALUE;
    }
}
