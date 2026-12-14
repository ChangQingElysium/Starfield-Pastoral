package com.stardew.craft.entity.passive;

import com.stardew.craft.model.ModelAnimation;
import net.minecraft.core.BlockPos;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;

public final class WildRabbit extends BushRunner {
    private static final EntityDataAccessor<Boolean> WINTER = SynchedEntityData.defineId(WildRabbit.class, EntityDataSerializers.BOOLEAN);

    public WildRabbit(EntityType<? extends WildRabbit> type, Level level) { super(type, level); }

    @Override protected void defineSynchedData(SynchedEntityData.Builder data) {
        super.defineSynchedData(data);
        data.define(WINTER, false);
    }

    void arrive(OutdoorHabitat home, BlockPos start, int direction, boolean winter) {
        super.arrive(home, start, direction);
        entityData.set(WINTER, winter);
    }

    public boolean winter() { return entityData.get(WINTER); }

    @Override public ModelAnimation modelAnimation(boolean moving, float partial) {
        return running() ? ModelAnimation.loop("bound").withTime(elapsed(partial) / 20)
                : ModelAnimation.loop("crouch");
    }
}
