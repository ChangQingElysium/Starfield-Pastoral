package com.stardew.craft.entity.passive;

import com.stardew.craft.entity.npc.StardewNpcEntity;
import com.stardew.craft.model.ModelAnimation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;

public final class Opossum extends BushRunner {
    private int watchTicks;

    public Opossum(EntityType<? extends Opossum> type, Level level) {
        super(type, level);
        watchTicks = random.nextIntBetweenInclusive(10, 60);
    }

    @Override protected boolean alert() { return watchTicks <= 0; }
    @Override protected int jumpTicks() { return 12; }

    @Override public void tick() {
        super.tick();
        if (level() instanceof ServerLevel world && watchTicks > 0 && --watchTicks > 0
                && !world.getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(8),
                who -> who.isAlive() && !who.isSpectator() && (who instanceof ServerPlayer || who instanceof StardewNpcEntity)
                        && position().subtract(who.position()).horizontalDistanceSqr() <= 64).isEmpty()) {
            watchTicks = 0;
        }
    }

    @Override public ModelAnimation modelAnimation(boolean moving, float partial) {
        if (!running()) return ModelAnimation.loop("watch").withTime(((level().getGameTime() + getId()) % 58 + partial) / 20);
        float age = elapsed(partial);
        return age < jumpTicks() ? ModelAnimation.loop("startle").withTime(age / 20)
                : ModelAnimation.loop("scurry").withTime((age - jumpTicks()) / 20);
    }
}
