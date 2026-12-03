package com.stardew.craft.entity.monster;
import com.stardew.craft.monster.*;
import com.stardew.craft.combat.MonsterStats;
import com.stardew.craft.combat.skill.runtime.WeaponSkillMovementControl;
import com.stardew.craft.entity.ModEntities;
import com.stardew.craft.mining.*;
import com.stardew.craft.effect.ModMobEffects;
import com.stardew.craft.sound.ModSounds;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.*;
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
import org.joml.Vector3f;
/** Ghost.cs ordinary family: gliding through terrain, source inertia, contact relocation. */
@SuppressWarnings("null")
public final class MineGhostEntity extends StardewMonsterEntity {
    public static final float WIDTH=.76F,HEIGHT=1.13F;
    public static final double LIFT=.45;
    public static final double SPIT_HEIGHT = .55;
    public static final int IDLE = 0, WINDUP = 1, RUSH = 2, SPIT = 3, RECOVER = 4;
    public enum Variant {
        NORMAL("ghost"), CARBON("carbon_ghost"), PUTRID("putrid_ghost");
        private final String id;
        Variant(String id) { this.id = id; }
    }
    private static final EntityDataAccessor<Long> HIT=SynchedEntityData.defineId(MineGhostEntity.class,EntityDataSerializers.LONG);
    private static final EntityDataAccessor<Boolean> SLOWED=SynchedEntityData.defineId(MineGhostEntity.class,EntityDataSerializers.BOOLEAN);
    private final GhostSteering steering=new GhostSteering();
    private final Variant variant;
    private int putridTimer = -1, dripTimer;
    private double groundY;
    private int stunMilliseconds;
    public MineGhostEntity(EntityType<? extends MineGhostEntity> type, Level level, boolean carbon) {
        this(type, level, carbon ? Variant.CARBON : Variant.NORMAL);
    }

    public MineGhostEntity(EntityType<? extends MineGhostEntity> type, Level level, Variant variant) {
        super(type, level);
        this.variant = variant;
        setNoGravity(true);
        noPhysics = true;
        addTag("sd_mob_ghost");
        if (carbon()) addTag("sd_mob_carbon_ghost");
        if (putrid()) addTag("sd_mob_putrid_ghost");
    }

    public static AttributeSupplier.Builder createAttributes(){return Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH,96).add(Attributes.ATTACK_DAMAGE,10).add(Attributes.MOVEMENT_SPEED,.25).add(Attributes.FOLLOW_RANGE,128).add(com.stardew.craft.port.PortAttributes.STEP_HEIGHT.get(),0);}
    @Override protected void registerGoals(){}
    public boolean carbon() { return variant == Variant.CARBON; }
    public boolean putrid() { return variant == Variant.PUTRID; }
    public String variantId() { return variant.id; }
    public boolean slowed(){return entityData.get(SLOWED);}
    @Override protected ResourceLocation definitionId() { return new ResourceLocation("stardewcraft:" + variantId()); }

    @Override protected void configureSpawn(MonsterDefinition definition, MonsterSpawnContext context) {
        var source = MonsterStatResolver.base(definition, context, random);
        var stats = source.combat();
        if (putrid() && context.difficulty() > 1
                && (context.source() == MonsterSpawnContext.Source.ORDINARY_MINE
                || context.source() == MonsterSpawnContext.Source.SKULL_CAVERN)) {
            var harder = MonsterStatResolver.dangerous(definition.health(), stats, context.difficulty() - 1);
            setSourceMaximumAndRefill(harder.initialHealth());
            replaceCombatStats(harder.combat());
        } else {
            setInitialHealth(source.initialHealth());
            replaceCombatStats(putrid() ? MonsterStats.builder().damage(stats.getDamage()).resilience(stats.getResilience())
                    .missChance(stats.getMissChance()).experience(stats.getExperience()).isDangerous(true).build() : stats);
        }
        groundY = getY();
        setPos(getX(), groundY + LIFT, getZ());
    }

    @Override protected void defineSynchedData(){super.defineSynchedData();this.entityData.define(HIT,-100L);this.entityData.define(SLOWED,false);}
    public double hitTime(float p){return (level().getGameTime()-entityData.get(HIT)+p)/20.;}
    public GhostSteering steering(){return steering;}
    public void stunFor(int ms){stunMilliseconds=Math.max(stunMilliseconds,ms);}
    private boolean valid(Player p){return p.isAlive()&&!p.isCreative()&&!p.isSpectator()&&(putrid() || !p.hasEffect(ModMobEffects.AVOID_MONSTERS.get()))&&(monsterState().context().generation()==null||monsterState().context().isOnFloor(p.blockPosition()));}
    @Override protected void customServerAiStep(){
        if(!initialized())initialize(MonsterSpawnContext.capture((ServerLevel)level(),MonsterSpawnContext.Source.WORLD,1));
        var target=level().getNearestPlayer(getX(),groundY,getZ(),128,e->e instanceof Player p&&valid(p));setTarget(target);
        if (putrid()) {
            if (WeaponSkillMovementControl.isLocked(this, level().getGameTime())) {
                if (phase() == WINDUP || phase() == RUSH) startPutridAction(IDLE, -1);
                return;
            }
            if (tickPutrid(target)) {
                hover();
                return;
            }
        }
        for(int i=0;i<3;i++){
            boolean stunned=stunMilliseconds>0;
            if(!stunned){setPos(getX()+steering.x()/64,getY(),getZ()-steering.y()/64);steering.decay();}
            else stunMilliseconds=Math.max(0,stunMilliseconds-17);
            if(target!=null){
                if(!stunned){
                    var contactBox=getBoundingBox();
                    if(contactBox.intersects(target.getBoundingBox())){
                        var attack=MonsterDamageSource.contact(this);target.hurt(attack,attack.baseDamage());
                        if(target.invulnerableTime>0)relocate(target);
                    }
                }
                // Ghost.updateAnimation still steers while stunned; MovePosition alone is paused.
                steering.animate((target.getX()-getX())*64,(target.getZ()-getZ())*64,random);
                double dx=target.getX()-getX(),dz=target.getZ()-getZ();if(dx*dx+dz*dz>.001){setYRot((float)Math.toDegrees(Math.atan2(-dx,dz)));yBodyRot=getYRot();setYHeadRot(getYRot());}
            }
        }
        hover();
    }

    private void hover() {
        int offset = (int) (Math.sin(level().getGameTime() / 20D * Math.PI * 2) * 20);
        double y = groundY + LIFT - offset / 64D;
        if (phase() == IDLE || MonsterSpace.blocks(this, getBoundingBox(), new Vec3(0, y - getY(), 0)) == null)
            setPos(getX(), y, getZ());
    }

    /** An ordinary ghost drift runs only while the putrid variant is between attacks. */
    private boolean tickPutrid(Player target) {
        if ((dripTimer -= 50) <= 0) {
            ((ServerLevel) level()).sendParticles(ParticleTypes.FALLING_SPORE_BLOSSOM, getX(),
                    getY() + .46, getZ(), 1, .19, .08, .19, 0);
            dripTimer = random.nextInt(300, 500);
        }
        if (putridTimer > 0) putridTimer = Math.max(0, putridTimer - 50);
        boolean visible = target != null && MineMonsterSight.sees(this, target, 11)
                && MonsterSpace.blocks(this, getBoundingBox(), Vec3.ZERO) == null;
        if (phase() == IDLE) {
            if (putridTimer < 0) putridTimer = random.nextInt(1000, 2000);
            if (!visible || putridTimer > 0 || Math.abs(target.getX() - getX()) >= 7
                    || Math.abs(target.getZ() - getZ()) >= 7) return false;
            face(target.position().subtract(position()));
            playSound(ModSounds.CROAK.get(), .9F, 1);
            startPutridAction(WINDUP, 500);
            return true;
        }
        if (!visible && phase() <= SPIT) {
            startPutridAction(IDLE, -1);
            return true;
        }
        switch (phase()) {
            case WINDUP -> {
                face(target.position().subtract(position()));
                if (putridTimer == 0) startPutridAction(RUSH, 0);
            }
            case RUSH -> {
                Vec3 direction = target.position().subtract(position());
                face(direction);
                if (Math.abs(direction.x) < 1.25 && Math.abs(direction.z) < 1.25) {
                    startPutridAction(SPIT, 50);
                    break;
                }
                Vec3 step = new Vec3(direction.x, 0, direction.z).normalize().scale(30D / 64);
                if (MonsterSpace.blocks(this, getBoundingBox(), step) != null) startPutridAction(IDLE, -1);
                else setPos(position().add(step));
            }
            case SPIT -> {
                if (putridTimer == 0) {
                    fireAt(target);
                    startPutridAction(RECOVER, 1000);
                }
            }
            case RECOVER -> {
                if (putridTimer == 0) startPutridAction(IDLE, random.nextInt(3000, 4000));
            }
        }
        if (target != null && getBoundingBox().intersects(target.getBoundingBox())) {
            var attack = MonsterDamageSource.contact(this);
            target.hurt(attack, attack.baseDamage());
        }
        return true;
    }

    private void fireAt(Player target) {
        var shot = ModEntities.PUTRID_SPIT.get().create(level());
        if (shot == null) return;
        var delta = target.getBoundingBox().getCenter().subtract(position().add(0, SPIT_HEIGHT, 0));
        // Aim once, in world space: the source's wide 2D hit rectangle maps to the actual player's body.
        if (delta.lengthSqr() < 1e-8) delta = getViewVector(0);
        face(delta);
        shot.launch(this, delta);
        if (level().addFreshEntity(shot)) playSound(ModSounds.FISH_SLAP.get(), .9F, 1);
    }

    private void face(Vec3 direction) {
        if (direction.horizontalDistanceSqr() < 1e-6) return;
        float yaw = (float) Math.toDegrees(Math.atan2(-direction.x, direction.z));
        setYRot(yaw);
        yBodyRot = yaw;
        setYHeadRot(yaw);
    }

    private void startPutridAction(int action, int duration) {
        putridTimer = duration;
        if (action == WINDUP) steering.halt();
        startAction(action, false);
    }

    private void relocate(Player player){
        var f=monsterState().context().address();OrdinaryMineLayout layout=monsterState().context().generation()==null?null:OrdinaryMineLayout.load((ServerLevel)level(),f);
        var o=layout==null?BlockPos.ZERO:layout.origin(f).offset(layout.tileX,0,layout.tileZ);
        int px=player.getBlockX()-o.getX(),pz=player.getBlockZ()-o.getZ();
        int x=px+random.nextInt(-12,12),z=pz+random.nextInt(-12,12);
        for(int attempt=0;attempt<3;attempt++){
            boolean passable;
            if(layout!=null){var cell=layout.cell(x,z);passable=x>=0&&z>=0&&x<layout.width&&z<layout.depth&&cell!=null&&cell.back()>=0&&!layout.blocksSight(x,z);}
            else{var at=BlockPos.containing(o.getX()+x+.5,groundY,o.getZ()+z);passable=level().getBlockState(at).isAir()&&!level().getBlockState(at.below()).getCollisionShape(level(),at.below()).isEmpty();}
            if(passable&&(x!=px||z!=pz)){setPos(o.getX()+x+.5,getY(),o.getZ()+z);return;}
            x=px+random.nextInt(-12,12);z=pz+random.nextInt(-12,12);
        }
    }
    @Override public boolean hurt(DamageSource source,float amount){
        float hp=getHealth();boolean result=super.hurt(source,amount);
        if(!level().isClientSide){entityData.set(SLOWED,true);((ServerLevel)level()).sendParticles(new DustParticleOptions(new Vector3f(.6F,.8F,1),.5F),getX(),getY()+.6,getZ(),6,.2,.3,.2,.02);if(getHealth()<hp) {
                entityData.set(HIT,level().getGameTime());
                if (putrid() && isAlive() && (phase() == WINDUP || phase() == RUSH)) startPutridAction(IDLE, -1);
            }}
        return result;
    }
    @Override public void knockback(double strength,double x,double z){super.knockback(strength,x,z);var v=getDeltaMovement();steering.knockback(v.x*64,-v.z*64);setDeltaMovement(Vec3.ZERO);}
    @Override public boolean isPushable(){return false;}
    @Override public void push(Entity e){}
    @Override public void travel(Vec3 input){setDeltaMovement(Vec3.ZERO);}
    @Override public boolean causeFallDamage(float d,float m,DamageSource s){return false;}
    @Override public void lerpTo(double x, double y, double z, float yaw, float pitch, int steps, boolean teleport){if(position().distanceToSqr(new Vec3(x,y,z))>9){setPos(x,y,z);xo=x;yo=y;zo=z;}super.lerpTo(x, y, z, yaw, pitch, steps, teleport);}
    @Override protected SoundEvent getHurtSound(DamageSource s){return null;}
    @Override protected SoundEvent getDeathSound(){return ModSounds.GHOST.get();}
    @Override public void addAdditionalSaveData(CompoundTag t){super.addAdditionalSaveData(t);t.put("GhostSteering",steering.save());t.putDouble("GhostGround",groundY);t.putBoolean("GhostSlowed",slowed());t.putInt("GhostStun",stunMilliseconds);if(putrid()){t.putInt("PutridTimer",putridTimer);t.putInt("PutridDrip",dripTimer);}}
    @Override public void readAdditionalSaveData(CompoundTag t){super.readAdditionalSaveData(t);if(t.contains("GhostSteering"))steering.load(t.getCompound("GhostSteering"));groundY=t.contains("GhostGround")?t.getDouble("GhostGround"):getY()-LIFT;entityData.set(SLOWED,t.getBoolean("GhostSlowed"));stunMilliseconds=t.getInt("GhostStun");putridTimer=t.contains("PutridTimer")?t.getInt("PutridTimer"):-1;dripTimer=t.getInt("PutridDrip");setNoGravity(true);noPhysics=true;}
}
