package com.stardew.craft.gingerisland;

import com.stardew.craft.model.AnimatedModel;
import com.stardew.craft.model.ModelAnimation;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** The persistent cave actor. Crop requests and walnut rewards are owned by island progression. */
public final class GourmandEntity extends Entity implements AnimatedModel {
    private static final EntityDataAccessor<Long> REACTION_START =
            SynchedEntityData.defineId(GourmandEntity.class, EntityDataSerializers.LONG);

    private static final EntityDataAccessor<Boolean> REQUEST_AVAILABLE =
            SynchedEntityData.defineId(GourmandEntity.class, EntityDataSerializers.BOOLEAN);

    public boolean requestAvailable() { return entityData.get(REQUEST_AVAILABLE); }
    void setRequestAvailable(boolean available) { entityData.set(REQUEST_AVAILABLE, available); }

    private boolean fieldActor;
    public boolean isFieldActor() { return fieldActor; }
    public void setFieldActor() { fieldActor = true; }

    public GourmandEntity(EntityType<? extends GourmandEntity> type, Level level) {
        super(type, level);
        setNoGravity(true);
    }

    @Override protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(REACTION_START, -1L);
        builder.define(REQUEST_AVAILABLE, false);
    }

    /** Server-owned event time; late observers join the same one-second reaction. */
    public void react() {
        if (!level().isClientSide) entityData.set(REACTION_START, level().getGameTime());
    }

    @Override protected void readAdditionalSaveData(CompoundTag tag) {
        entityData.set(REACTION_START, tag.contains("ReactionStart") ? tag.getLong("ReactionStart") : -1L);
        setNoGravity(true);
    }

    @Override protected void addAdditionalSaveData(CompoundTag tag) {
        tag.putLong("ReactionStart", entityData.get(REACTION_START));
    }

    @Override public ModelAnimation modelAnimation(boolean moving, float partialTick) {
        if (fieldActor) return ModelAnimation.loop("source_field_idle").withTime((level().getGameTime() % 20 + partialTick) / 20.0);
        long start = entityData.get(REACTION_START);
        double age = (level().getGameTime() - start + (double) partialTick) / 20;
        if (start >= 0 && age >= 0 && age < 1) return ModelAnimation.play("source_cave_react").withTime(age);
        return ModelAnimation.loop("source_cave_idle")
                .withTime((level().getGameTime() % 20 + (double) partialTick) / 20);
    }

    @Override public int modelTransitionTicks() { return 2; }
    @Override public boolean isPickable() { return true; }
    @Override public boolean isPushable() { return false; }
    @Override public boolean canBeCollidedWith() { return isAlive(); }
    @Override public net.minecraft.world.InteractionResult interact(net.minecraft.world.entity.player.Player player,
                                                                   net.minecraft.world.InteractionHand hand) {
        var building = GourmandPlacementItem.interact(this,player,hand);
        if (building != net.minecraft.world.InteractionResult.PASS) return building;
        if (fieldActor || hand != net.minecraft.world.InteractionHand.MAIN_HAND) return building;
        if (level().isClientSide) return net.minecraft.world.InteractionResult.SUCCESS;
        return player instanceof net.minecraft.server.level.ServerPlayer visitor && GourmandRequests.talk(visitor, this)
                ? net.minecraft.world.InteractionResult.CONSUME : building;
    }
    @Override public boolean hurt(DamageSource source, float amount) {
        return source.getDirectEntity() instanceof net.minecraft.world.entity.player.Player player
                && GourmandPlacementItem.remove(this,player);
    }
    @Override public void push(double x, double y, double z) { }
    @Override public void push(Entity other) { }
    @Override public void move(MoverType type, Vec3 movement) { }
    @Override public void tick() {
        super.tick();
        setDeltaMovement(Vec3.ZERO);
    }
}
