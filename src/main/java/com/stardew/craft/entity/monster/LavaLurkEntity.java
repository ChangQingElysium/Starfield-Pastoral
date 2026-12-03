package com.stardew.craft.entity.monster;

import com.stardew.craft.entity.ModEntities;
import com.stardew.craft.entity.projectile.SquidFireballEntity;
import com.stardew.craft.monster.*;
import com.stardew.craft.sound.ModSounds;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.*;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

public final class LavaLurkEntity extends StardewMonsterEntity {
    public static final int SUBMERGED=0, LURKING=1, EMERGED=2, FIRING=3, DIVING=4, RESUBMERGING=5;
    private int remaining, untilShot, dx=1, dz=1;
    private boolean approach;
    public LavaLurkEntity(EntityType<? extends LavaLurkEntity> type,Level level) {
        super(type,level);
        setNoGravity(true);
    }
    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH,220).add(Attributes.ATTACK_DAMAGE,15)
                .add(Attributes.FOLLOW_RANGE,64).add(Attributes.MOVEMENT_SPEED,.25);
    }
    @Override protected ResourceLocation definitionId() { return ResourceLocation.fromNamespaceAndPath("stardewcraft","lava_lurk"); }
    @Override protected void configureSpawn(MonsterDefinition definition, MonsterSpawnContext context) {
        var resolved=MonsterStatResolver.base(definition,context,random);
        setInitialHealth(resolved.initialHealth());
        replaceCombatStats(resolved.combat());
        submerge();
    }
    private void submerge() {
        startAction(SUBMERGED,true);
        remaining = random.nextInt(60,101);
        dx = random.nextBoolean() ? 1 : -1;
        dz = random.nextBoolean() ? 1 : -1;
    }
    private void change(int next) {
        startAction(next,true);
        remaining=20;
        if (next != FIRING) playSound(ModSounds.WATER_SLOSH.get(),.8F,1F);
    }
    private boolean inRoom(Player player) {
        return !player.isSpectator() && !player.isCreative() && player.isAlive()
                && !player.hasEffect(com.stardew.craft.effect.ModMobEffects.AVOID_MONSTERS) && sharesVolcanoRoom(player);
    }
    private Player closestFarmer(ServerLevel level) {
        return level.getNearestPlayer(getX(),getY(),getZ(),getPersistentData().contains("VolcanoFloor") ? -1 : 64,
                entity -> entity instanceof Player player && inRoom(player));
    }
    @Override protected void customServerAiStep() {
        var level=(ServerLevel)level();
        if (!initialized()) initialize(MonsterSpawnContext.capture(level,MonsterSpawnContext.Source.WORLD,1));
        Player target=getTarget() instanceof Player player && inRoom(player) ? player : closestFarmer(level);
        if (target != getTarget()) setTarget(target);
        int phase=phase();
        int speed=phase==SUBMERGED ? 2 : phase==LURKING || phase==RESUBMERGING ? 1 : 0;
        if (target != null && approach) {
            if (getBlockX()!=target.getBlockX()) dx=Integer.compare(target.getBlockX(),getBlockX());
            if (getBlockZ()!=target.getBlockZ()) dz=Integer.compare(target.getBlockZ(),getBlockZ());
        }
        for (int i=0;i<3 && speed>0;i++) {
            double x=getX()+dx*speed/64., z=getZ()+dz*speed/64.;
            if (swimmable(x,getZ())) setPos(x,getY(),getZ()); else dx=-dx;
            if (swimmable(getX(),z)) setPos(getX(),getY(),z); else dz=-dz;
        }
        if (target != null && (phase==EMERGED || phase==FIRING)) {
            setYRot((float)Math.toDegrees(Math.atan2(getX()-target.getX(),target.getZ()-getZ())));
        } else if (speed>0) setYRot((float)Math.toDegrees(Math.atan2(-dx,dz)));
        yBodyRot=getYRot();
        if (phase==FIRING && --untilShot<=0) {
            untilShot=5;
            if (target!=null) {
                var shot=new SquidFireballEntity(ModEntities.SQUID_FIREBALL.get(),level);
                shot.launchFromLava(this,target);
                if (level.addFreshEntity(shot)) playSound(ModSounds.FIREBALL.get(),1,1);
            }
        }
        if (--remaining>0) return;
        switch (phase) {
            case SUBMERGED -> change(LURKING);
            case LURKING -> change(target!=null && Math.abs(target.getX()-getX())<=10
                    && Math.abs(target.getZ()-getZ())<=10 ? EMERGED : RESUBMERGING);
            case EMERGED -> { change(FIRING); untilShot=5; }
            case FIRING -> change(DIVING);
            default -> { approach=!approach; if (approach) setTarget(closestFarmer(level)); submerge(); }
        }
    }
    /** MC feet track the surface, with the source 48 px clearance on each side. */
    private boolean swimmable(double x,double z) {
        var hull=getBoundingBox().move(x-getX(),0,z-getZ()).inflate(.75,0,.75);
        int y=getBlockY()-1;
        for(int xx=net.minecraft.util.Mth.floor(hull.minX);xx<=net.minecraft.util.Mth.floor(hull.maxX);xx++)
            for(int zz=net.minecraft.util.Mth.floor(hull.minZ);zz<=net.minecraft.util.Mth.floor(hull.maxZ);zz++)
                if (!level().getFluidState(new BlockPos(xx,y,zz)).is(FluidTags.LAVA)) return false;
        return true;
    }
    @Override public boolean hurt(DamageSource source,float damage) {
        if (phase()==SUBMERGED && !source.is(DamageTypes.GENERIC_KILL) && !source.is(DamageTypes.FELL_OUT_OF_WORLD)) return false;
        return super.hurt(source,damage);
    }
    @Override public boolean isPushable(){return false;}
    @Override public void knockback(double strength,double x,double z){}
    @Override public void travel(Vec3 input){setDeltaMovement(Vec3.ZERO);}
    @Override public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putInt("LurkRemaining",remaining);tag.putInt("LurkShot",untilShot);
        tag.putInt("LurkX",dx);tag.putInt("LurkZ",dz);tag.putBoolean("LurkApproach",approach);
    }
    @Override public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        remaining=tag.getInt("LurkRemaining");untilShot=tag.getInt("LurkShot");
        dx=tag.getInt("LurkX")<0?-1:1;dz=tag.getInt("LurkZ")<0?-1:1;approach=tag.getBoolean("LurkApproach");
    }
}
