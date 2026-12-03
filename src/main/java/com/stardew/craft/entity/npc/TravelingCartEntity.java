package com.stardew.craft.entity.npc;

import com.stardew.craft.model.AnimatedModel;
import com.stardew.craft.model.ModelAnimation;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.Level;

@SuppressWarnings("null")
public class TravelingCartEntity extends PathfinderMob implements AnimatedModel {

    private static final net.minecraft.network.syncher.EntityDataAccessor<Integer> FESTIVAL_WINDOW =
            net.minecraft.network.syncher.SynchedEntityData.defineId(TravelingCartEntity.class, net.minecraft.network.syncher.EntityDataSerializers.INT);

    @Override protected void defineSynchedData(net.minecraft.network.syncher.SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(FESTIVAL_WINDOW, 0);
    }

    public int festivalWindow() { return entityData.get(FESTIVAL_WINDOW); }

    @Override public void tick() {
        super.tick();
        if (!level().isClientSide && tickCount % 10 == 0 && getTags().contains(
                com.stardew.craft.festival.desert.DesertFestivalSpecialInteractionService.FESTIVAL_TRAVELING_CART_MARKER_TAG)) {
            entityData.set(FESTIVAL_WINDOW, com.stardew.craft.festival.FestivalService.currentTimeOfDay() >= 1000 ? 2 : 1);
        }
    }

    public TravelingCartEntity(EntityType<? extends PathfinderMob> entityType, Level level) {
        super(entityType, level);
        this.setPersistenceRequired();
        this.setInvulnerable(true);
        this.setNoAi(true);
        this.setSilent(true);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Mob.createMobAttributes()
                .add(Attributes.MAX_HEALTH, 20.0D)
                .add(Attributes.MOVEMENT_SPEED, 0.0D)
                .add(Attributes.FOLLOW_RANGE, 0.0D)
                .add(Attributes.KNOCKBACK_RESISTANCE, 1.0D);
    }

    @Override
    public boolean isInvulnerableTo(DamageSource source) {
        return true;
    }

    @Override
    public boolean isPushable() {
        return true;
    }

    @Override
    public void push(double x, double y, double z) {
        // Participate in normal entity collision so players cannot walk
        // through the cart and pig, but keep this fixed map fixture stationary.
    }

    @Override
    public net.minecraft.world.InteractionResult mobInteract(
            net.minecraft.world.entity.player.Player player,
            net.minecraft.world.InteractionHand hand) {
        return net.minecraft.world.InteractionResult.PASS;
    }

    @Override
    public boolean canBeLeashed() {
        return false;
    }

    @Override
    public ModelAnimation modelAnimation(boolean moving, float partialTick) {
        return ModelAnimation.loop(festivalWindow() > 0 ? "pig_idle" : "animation.traveling_cart.idle");
    }

    @Override public int modelTransitionTicks() { return 0; }

}
