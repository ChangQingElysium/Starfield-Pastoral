package com.stardew.craft.mixin;

import com.stardew.craft.horse.StableHorseVisual;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.world.entity.animal.horse.Horse;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Horse.class)
public abstract class StableHorseVisualMixin implements StableHorseVisual {
    @Unique private static final EntityDataAccessor<Integer> STARDEW_HORSE_POSE =
            SynchedEntityData.defineId(Horse.class, EntityDataSerializers.INT);

    @Inject(method = "defineSynchedData", at = @At("TAIL"))
    private void stardewcraft$defineHorse(SynchedEntityData.Builder builder, CallbackInfo ci) {
        builder.define(STARDEW_HORSE_POSE, -1);
    }

    @Override public int stardewcraft$horsePose() {
        return ((Horse)(Object)this).getEntityData().get(STARDEW_HORSE_POSE);
    }

    @Override public void stardewcraft$horsePose(int ticks) {
        ((Horse)(Object)this).getEntityData().set(STARDEW_HORSE_POSE, ticks);
    }
}
