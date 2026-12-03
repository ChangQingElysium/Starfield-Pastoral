package com.stardew.craft.entity.monster;

import com.stardew.craft.entity.ModEntities;
import com.stardew.craft.entity.bomb.StardewBombEntity;
import com.stardew.craft.sound.ModSounds;
import java.util.UUID;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;

/** HotHead.cs arms below 25 HP. Its discarded charge outlives the monster. */
public final class HotHeadEntity extends MineMetalHeadEntity {
    private static final EntityDataAccessor<Boolean> ANGRY = SynchedEntityData.defineId(HotHeadEntity.class,EntityDataSerializers.BOOLEAN);
    private UUID attacker;
    private int remaining = -1;
    private boolean dropped;

    public HotHeadEntity(EntityType<? extends HotHeadEntity> type, Level level) {
        super(type,level);
        removeTag("sd_mob_metal_head");
        movement.slipperiness(4);
    }
    @Override protected ResourceLocation definitionId() { return ResourceLocation.fromNamespaceAndPath("stardewcraft","hot_head"); }
    @Override protected void configureSpawn(com.stardew.craft.monster.MonsterDefinition definition,
                                            com.stardew.craft.monster.MonsterSpawnContext context) {
        var stats = com.stardew.craft.monster.MonsterStatResolver.base(definition,context,random);
        setInitialHealth(stats.initialHealth());
        replaceCombatStats(stats.combat());
        movement.face(2);
    }
    @Override protected void defineSynchedData(SynchedEntityData.Builder b) {
        super.defineSynchedData(b);
        b.define(ANGRY,false);
    }
    public boolean angry() { return entityData.get(ANGRY); }

    @Override public boolean hurt(DamageSource source, float damage) {
        if (!level().isClientSide && source.getEntity() instanceof ServerPlayer player) attacker = player.getUUID();
        boolean hit = super.hurt(source,damage);
        if (!level().isClientSide && hit && isAlive() && remaining < 0 && getHealth() < 25) {
            remaining = 48;
            entityData.set(ANGRY,true);
            movement.speed(5);
        }
        return hit;
    }

    @Override protected void customServerAiStep() {
        if (remaining > 0) {
            if (remaining % 3 == 0) playSound(ModSounds.FUSE.get(),.7F,1F);
            if (--remaining == 0) {
                dropCharge();
                discard();
                return;
            }
        }
        super.customServerAiStep();
    }

    @Override protected void onFinalDeath(DamageSource source) {
        super.onFinalDeath(source);
        dropCharge();
    }
    private void dropCharge() {
        if (attacker == null || dropped) return;
        var charge = new StardewBombEntity(ModEntities.STARDEW_BOMB.get(),level());
        // Three 25 ms frames per loop. Even an expired timer plays one loop.
        int loops = Math.max(1,(remaining < 0 ? 48 : remaining) / 2);
        charge.armHotHead(attacker,(int)monsterState().stats().getDamage(),(loops*3+1)/2);
        charge.setPos(getBlockX()+.5,getY(),getBlockZ()+.5);
        dropped = level().addFreshEntity(charge);
        if (dropped) playSound(ModSounds.THUD_STEP.get(),1,1);
    }
    @Override public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        if (attacker != null) tag.putUUID("HotHeadAttacker",attacker);
        tag.putInt("HotHeadRemaining",remaining);
        tag.putBoolean("HotHeadDropped",dropped);
    }
    @Override public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        attacker = tag.hasUUID("HotHeadAttacker") ? tag.getUUID("HotHeadAttacker") : null;
        remaining = tag.contains("HotHeadRemaining") ? tag.getInt("HotHeadRemaining") : -1;
        dropped = tag.getBoolean("HotHeadDropped");
        entityData.set(ANGRY,remaining >= 0);
        movement.speed(remaining < 0 ? 2 : 5);
    }
}
