package com.stardew.craft.entity.npc;

import com.stardew.craft.sound.ModSounds;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.animal.camel.Camel;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;

/** Tethered animal beside the Desert Trader. Its stall is present even during the Night Market. */
public final class DesertTraderCamel extends Camel implements com.stardew.craft.model.AnimatedModel {
    private static final net.minecraft.network.syncher.EntityDataAccessor<Long> REACTION =
            net.minecraft.network.syncher.SynchedEntityData.defineId(DesertTraderCamel.class, net.minecraft.network.syncher.EntityDataSerializers.LONG);
    private int lastTenMinutes = -1;

    @Override protected void defineSynchedData(net.minecraft.network.syncher.SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(REACTION, -10L);
    }

    private void react() {
        long now = level().getGameTime();
        if (now - entityData.get(REACTION) >= 6) entityData.set(REACTION, now);
    }

    @Override public void tick() {
        super.tick();
        if (level().isClientSide) return;
        int period = com.stardew.craft.time.StardewTimeManager.get().getCurrentTime() / 10;
        if (lastTenMinutes >= 0 && lastTenMinutes != period) react();
        lastTenMinutes = period;
    }

    @Override public com.stardew.craft.model.ModelAnimation modelAnimation(boolean moving, float partialTick) {
        double age = level().getGameTime() - entityData.get(REACTION) + partialTick;
        return age >= 0 && age < 6 ? com.stardew.craft.model.ModelAnimation.at("interact", age / 20)
                : com.stardew.craft.model.ModelAnimation.loop("idle");
    }

    @Override public int modelTransitionTicks() { return 0; }
    public DesertTraderCamel(EntityType<? extends Camel> type, Level level) {
        super(type, level);
        setNoAi(true);
        setPersistenceRequired();
    }

    @Override
    public boolean isPushable() {
        return false;
    }

    @Override
    protected void doPush(Entity entity) {
    }

    @Override
    public boolean canBeLeashed() {
        return false;
    }

    @Override
    public boolean isInvulnerableTo(DamageSource source) {
        return true;
    }

    @Override
    public InteractionResult mobInteract(Player player, InteractionHand hand) {
        if (!level().isClientSide()) {
            playSound(ModSounds.CAMEL.get(), 1.0F, 1.0F);
            react();
        }
        return InteractionResult.sidedSuccess(level().isClientSide());
    }

}
