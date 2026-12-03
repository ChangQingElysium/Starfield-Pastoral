package com.stardew.craft.entity.monster;

import com.stardew.craft.entity.ModEntities;
import com.stardew.craft.mining.OrdinaryMineLayout;
import com.stardew.craft.monster.MineMonsterSight;
import com.stardew.craft.monster.MonsterDamageSource;
import com.stardew.craft.monster.MonsterDefinition;
import com.stardew.craft.monster.MonsterFlightPlacement;
import com.stardew.craft.monster.MonsterFlightRoute;
import com.stardew.craft.monster.MonsterSpace;
import com.stardew.craft.monster.MonsterSpawnContext;
import com.stardew.craft.monster.MonsterStatResolver;
import com.stardew.craft.monster.StardewMonsterEntity;
import com.stardew.craft.sound.ModSounds;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.ai.navigation.PathNavigation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

public final class MineBlueSquidEntity extends StardewMonsterEntity {
    public static final String ID = "blue_squid";
    public static final int HOVER = 0, PULSE = 1, CHARGE = 2, RELEASE = 3, HIT = 4;
    public static final int CHARGE_MS = 1000, RELEASE_MS = 500;
    private Vec3 velocity = Vec3.ZERO;
    private int drag = 7, pulseDelay, nextFire, remaining, state;
    private boolean thrustInCycle;

    public MineBlueSquidEntity(EntityType<? extends MineBlueSquidEntity> type, Level level) {
        super(type, level);
        setNoGravity(true);
    }

    @Override protected ResourceLocation definitionId() {
        return ResourceLocation.fromNamespaceAndPath("stardewcraft", ID);
    }

    @Override protected void configureSpawn(MonsterDefinition definition, MonsterSpawnContext context) {
        var stats = MonsterStatResolver.base(definition, context, random);
        setInitialHealth(stats.initialHealth());
        replaceCombatStats(stats.combat());
        drag = random.nextInt(6,9);
        pulseDelay = random.nextInt(500);
        setPos(getX(), getY()+.40, getZ());
        MonsterFlightPlacement.ensureSpawnAir(this);
    }

    @Override protected void registerGoals() {}
    @Override protected PathNavigation createNavigation(Level level) { return new MonsterFlightRoute(this, level); }
    @Override public void travel(Vec3 input) { setDeltaMovement(Vec3.ZERO); }
    @Override public boolean isPushable() { return false; }

    private boolean valid(Player player) {
        var owner = monsterState().context();
        return player.isAlive() && !player.isSpectator() && !player.isCreative()
                && (owner.generation()==null || owner.isOnFloor(player.blockPosition()));
    }

    @Override protected void customServerAiStep() {
        var server = (ServerLevel)level();
        if (!initialized()) initialize(MonsterSpawnContext.capture(server, MonsterSpawnContext.Source.WORLD, 18));
        if (isRemoved()) return;
        var target = level().getNearestPlayer(getX(), getY(), getZ(),
                getTags().contains("sd_focused_on_farmers") ? 32 : 10, entity -> entity instanceof Player player && valid(player));
        setTarget(target);
        var route = (MonsterFlightRoute)getNavigation();
        Vec3 waypoint = target == null ? null : route.waypoint(target.getBoundingBox().getCenter().subtract(0,getBbHeight()/2-.20,0));
        for (int frame=0; frame<3; frame++) {
            int elapsed = frame == 2 ? 18 : 16;
            tickAction(target, waypoint, elapsed, frame);
            Vec3 step=velocity.scale(1.0/64);
            var wall=MonsterSpace.blocks(this,getBoundingBox().inflate(.02),step);
            move(MoverType.SELF, step.scale(wall==null ? 1 : Math.max(0,wall.fraction()-1e-5)));
            if (wall!=null) {
                velocity=velocity.subtract(wall.normal().scale(Math.min(0,velocity.dot(wall.normal())))).scale(.45);
                route.blocked(wall.normal());
            }
            velocity=velocity.scale(1-1.0/drag);
            if (velocity.lengthSqr()<.0025) velocity=Vec3.ZERO;
        }
        for (var player : server.players()) {
            if (valid(player) && getBoundingBox().intersects(player.getBoundingBox())) {
                var attack = MonsterDamageSource.contact(this);
                player.hurt(attack, attack.baseDamage());
            }
        }
    }

    private void tickAction(Player target, Vec3 waypoint, int elapsed, int frame) {
        nextFire=Math.max(0,nextFire-elapsed);
        if (state==CHARGE) {
            remaining-=elapsed;
            if (target==null) enter(HOVER,0);
            else if (remaining<=0) {
                if (MineMonsterSight.sees(this,target,10)) fire(target);
                enter(RELEASE,RELEASE_MS);
            }
            return;
        }
        if (state==RELEASE || state==PULSE || state==HIT) {
            if ((remaining-=elapsed)<=0) enter(HOVER,0);
            if (state==RELEASE || state==HIT) return;
        }
        int cycle=(int)Math.floorMod(level().getGameTime()*50+frame*16,2000);
        if (cycle<1000) thrustInCycle=false;
        if (target==null || Math.max(Math.abs(velocity.x), Math.abs(velocity.z))>=1) return;
        pulseDelay=Math.max(0,pulseDelay-elapsed);
        if (pulseDelay>0) return;
        if (cycle>=1000 && !thrustInCycle && waypoint!=null) {
            thrustInCycle=true;
            var direction=waypoint.subtract(position()).add(random.nextDouble()*.6-.3,0,random.nextDouble()*.6-.3);
            velocity=direction.normalize().scale(random.nextInt(25,50));
            face(velocity);
            pulseDelay=500;
            enter(PULSE,500);
            playSound(SoundEvents.BUBBLE_COLUMN_UPWARDS_INSIDE,.5F,1.25F);
        } else if (nextFire==0 && MineMonsterSight.sees(this,target,6) && canChargeHere() && random.nextDouble()<.003) {
            face(target.position().subtract(position()));
            enter(CHARGE,CHARGE_MS);
            playSound(SoundEvents.BUBBLE_COLUMN_UPWARDS_AMBIENT,.55F,1.2F);
        }
    }

    private boolean canChargeHere() {
        var context=monsterState().context();
        if (context.generation()==null) return true;
        var layout=OrdinaryMineLayout.load((ServerLevel)level(),context.address());
        var origin=layout.origin(context.address());
        int x=getBlockX()-origin.getX()-layout.tileX, z=getBlockZ()-origin.getZ()-layout.tileZ;
        var cell=layout.cell(x,z);
        return cell!=null && cell.back()>=0 && !cell.front() && !layout.blocksSight(x,z);
    }

    private void face(Vec3 direction) {
        if (direction.horizontalDistanceSqr()<1e-6) return;
        float angle=(float)Math.toDegrees(Math.atan2(-direction.x,direction.z));
        setYRot(angle); yBodyRot=angle;setYHeadRot(angle);
    }

    private void enter(int action,int duration) {
        state=action;
        remaining=duration;
        startAction(action,false);
    }

    private void fire(Player player) {
        var bubble=ModEntities.BLUE_SQUID_BUBBLE.get().create(level());
        if (bubble==null) return;
        bubble.launch(this,player);
        if (level().addFreshEntity(bubble)) playSound(ModSounds.DEBUFF_SPELL.get(),.75F,1.1F);
        velocity=Vec3.ZERO;
        nextFire=random.nextInt(1200,3500);
    }

    @Override public void knockback(double strength,double x,double z) {
        super.knockback(strength,x,z);
        var moved=getDeltaMovement();
        velocity=new Vec3(moved.x,0,moved.z).scale(64/3.);
        setDeltaMovement(Vec3.ZERO);
    }

    @Override public boolean hurt(DamageSource source,float amount) {
        float previous=getHealth();
        boolean hit=super.hurt(source,amount);
        if (!level().isClientSide && hit && isAlive() && getHealth()<previous) {
            enter(HIT,250);
            playSound(ModSounds.MONSTER_SLIME_HIT.get(),.8F,.85F);
        }
        return hit;
    }

    @Override protected void onFinalDeath(DamageSource source) {
        velocity=Vec3.ZERO;
        playSound(ModSounds.SLIMEDEAD.get(),.8F,1.08F);
        ((ServerLevel)level()).sendParticles(new DustParticleOptions(new Vector3f(.92F,.37F,.69F),.8F),
                getX(),getY()+.6,getZ(),20,.38,.34,.38,.025);
    }

    @Override public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putInt("SquidState",state);tag.putInt("SquidRemaining",remaining);tag.putInt("SquidRecovery",nextFire);
        tag.putInt("SquidPulseDelay",pulseDelay);tag.putInt("SquidDrag",drag);tag.putBoolean("SquidThrust",thrustInCycle);
        tag.putDouble("SquidVX",velocity.x);tag.putDouble("SquidVY",velocity.y);tag.putDouble("SquidVZ",velocity.z);
    }

    @Override public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        state=Mth.clamp(tag.getInt("SquidState"),HOVER,HIT);remaining=tag.getInt("SquidRemaining");nextFire=tag.getInt("SquidRecovery");
        pulseDelay=tag.getInt("SquidPulseDelay");drag=Mth.clamp(tag.getInt("SquidDrag"),6,8);thrustInCycle=tag.getBoolean("SquidThrust");
        velocity=new Vec3(tag.getDouble("SquidVX"),tag.getDouble("SquidVY"),tag.getDouble("SquidVZ"));
    }
}
