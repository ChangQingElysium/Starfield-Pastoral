package com.stardew.craft.entity.monster;

import com.stardew.craft.effect.ModMobEffects;
import com.stardew.craft.monster.*;
import com.stardew.craft.sound.ModSounds;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.*;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** A canister sentry faces the farmer even while its thruster idles. */
public final class DwarvishSentryEntity extends StardewMonsterEntity {
    private int pauseMs = 10000;
    public DwarvishSentryEntity(EntityType<? extends DwarvishSentryEntity> type, Level level) {
        super(type,level);
        setNoGravity(true);
    }
    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH,300).add(Attributes.ATTACK_DAMAGE,18)
                .add(Attributes.MOVEMENT_SPEED,.25).add(Attributes.FOLLOW_RANGE,64);
    }
    @Override protected ResourceLocation definitionId() { return new ResourceLocation("stardewcraft:dwarvish_sentry"); }
    @Override protected void configureSpawn(MonsterDefinition definition, MonsterSpawnContext context) {
        var stats = MonsterStatResolver.base(definition,context,random);
        setInitialHealth(stats.initialHealth());
        replaceCombatStats(stats.combat());
    }
    @Override protected void registerGoals() {}
    private boolean eligible(Player player) {
        return player.isAlive() && !player.isCreative() && !player.isSpectator()
                && !player.hasEffect(ModMobEffects.AVOID_MONSTERS.get()) && sharesVolcanoRoom(player);
    }
    @Override protected void customServerAiStep() {
        var level = (ServerLevel)level();
        if (!initialized()) initialize(MonsterSpawnContext.capture(level,MonsterSpawnContext.Source.WORLD,1));
        if (tickCount==10) playSound(ModSounds.DWARVISH_SENTRY.get(), 1, 1);
        var target=level.getNearestPlayer(getX(),getY(),getZ(),64,e->e instanceof Player p && eligible(p));
        if (target==null) { startAction(0,false); return; }
        var delta=target.getBoundingBox().getCenter().subtract(getBoundingBox().getCenter());
        setYRot((float)Math.toDegrees(Math.atan2(-delta.x,delta.z)));
        yBodyRot=getYRot();
        for (int i=0;i<3;i++) {
            pauseMs = Math.min(10000,pauseMs+(i==2?18:16));
            if (pauseMs<10000) move(MoverType.SELF,delta.normalize().scale(1./64));
            else if (random.nextDouble()<.01) pauseMs=random.nextInt(5000);
        }
        startAction(pauseMs<10000 ? 1 : 0,false);
        for (var farmer:level.players()) if (eligible(farmer) && getBoundingBox().intersects(farmer.getBoundingBox())) {
            var contact=MonsterDamageSource.contact(this);
            farmer.hurt(contact,contact.baseDamage());
        }
    }
    @Override public void travel(Vec3 input) { setDeltaMovement(Vec3.ZERO); }
    @Override public void knockback(double strength,double x,double z) {}
    @Override protected SoundEvent getHurtSound(DamageSource source) { return ModSounds.CLANK.get(); }
    @Override protected SoundEvent getDeathSound() { return ModSounds.FIREBALL.get(); }
    @Override public void addAdditionalSaveData(CompoundTag tag) { super.addAdditionalSaveData(tag); tag.putInt("SentryPause",pauseMs); }
    @Override public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag); pauseMs=tag.contains("SentryPause")?tag.getInt("SentryPause"):10000;
    }
}
