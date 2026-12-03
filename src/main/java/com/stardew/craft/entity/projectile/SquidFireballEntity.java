package com.stardew.craft.entity.projectile;
import com.stardew.craft.entity.monster.MineSquidKidEntity;
import com.stardew.craft.effect.ModMobEffects;
import com.stardew.craft.combat.equipment.*;
import com.stardew.craft.item.trinket.TrinketEffectHandler;
import com.stardew.craft.monster.MonsterSpace;
import com.stardew.craft.monster.MonsterProjectileMovement;
import com.stardew.craft.sound.ModSounds;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.util.Mth;
import net.minecraft.server.level.*;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.*;
import org.joml.Vector3f;
/** Squid Kid BasicProjectile, with a separate range-limited Lava Lurk launch. */
@SuppressWarnings("null")
public final class SquidFireballEntity extends Projectile {
    private static final EntityDataAccessor<Boolean> LAVA_SHOT =
            SynchedEntityData.defineId(SquidFireballEntity.class, EntityDataSerializers.BOOLEAN);
    private static final int LAVA_RANGE_PIXELS = 640;
    private static final int FADE_PIXELS = 128;
    private static final int LAVA_STEP_PIXELS = 7;
    private static final EntityDataAccessor<Integer> FADE_REMAINING =
            SynchedEntityData.defineId(SquidFireballEntity.class, EntityDataSerializers.INT);

    private float previousOpacity = 1;
    private float lastTrackedOpacity = 1;
    private int opacityChangedAt;

    public float opacity(float partialTick) {
        float target = (float) entityData.get(FADE_REMAINING) / FADE_PIXELS;
        if (!level().isClientSide || tickCount == 0) return target;
        float progress = com.stardew.craft.port.PortJava.clamp(tickCount - opacityChangedAt + partialTick, 0F, 1F);
        return Mth.lerp(progress, previousOpacity, target);
    }

    @Override public void onSyncedDataUpdated(EntityDataAccessor<?> key) {
        super.onSyncedDataUpdated(key);
        if (FADE_REMAINING.equals(key) && level().isClientSide) {
            float current = (float) entityData.get(FADE_REMAINING) / FADE_PIXELS;
            previousOpacity = tickCount == 0 ? current : lastTrackedOpacity;
            lastTrackedOpacity = current;
            opacityChangedAt = tickCount;
        }
    }

    private void updateFade() {
        // Only the final two tiles change the tracked value. A new observer
        // tracking an existing shot sees its current remaining distance too.
        int remaining = LAVA_RANGE_PIXELS - frames * LAVA_STEP_PIXELS;
        entityData.set(FADE_REMAINING, com.stardew.craft.port.PortJava.clamp(remaining, 0, FADE_PIXELS));
    }

    public boolean lavaShot(){return entityData.get(LAVA_SHOT);}
    public void launchFromLava(com.stardew.craft.entity.monster.LavaLurkEntity owner,Player target) {
        setOwner(owner);
        entityData.set(LAVA_SHOT,true);
        bounces=0;
        volcanoFloor=com.stardew.craft.gingerisland.VolcanoPassages.floorAt((ServerLevel)level(),owner.blockPosition());
        setPos(owner.getX(),owner.getY()+.55,owner.getZ());
        setDeltaMovement(MonsterSpace.aim(position(),target.getBoundingBox(),21./64.));
    }
    private int volcanoFloor = -1;
    private int frames,bounces=3,tailCounter=50;
    private MineProjectileBinding binding;
    private final java.util.ArrayDeque<Vec3> tail=new java.util.ArrayDeque<>();
    public SquidFireballEntity(EntityType<? extends SquidFireballEntity> type,Level level){super(type,level);setNoGravity(true);}
    @Override protected void defineSynchedData(){this.entityData.define(LAVA_SHOT,false);this.entityData.define(FADE_REMAINING,FADE_PIXELS);}
    public void launch(MineSquidKidEntity owner, Player player) {
        setOwner(owner);
        var context = owner.monsterState().context();
        binding = MineProjectileBinding.from(context);
        setPos(owner.getX(), owner.getY() + owner.getBbHeight() * .5, owner.getZ());
        var target = player.getBoundingBox();
        if (context.difficulty() > 0) {
            bounces = 2;
            double offset = owner.getRandom().nextInt(-128, 128) / 64.0;
            target = target.move(offset, 0, offset);
        }
        setDeltaMovement(MonsterSpace.aim(position(), target, 24.0 / 64));
    }
    public int bouncesLeft(){return bounces;}public int sourceFrames(){return frames;}public java.util.List<Vec3> tail(){return java.util.List.copyOf(tail);}
    @Override public void tick(){
        super.tick();if(!level().isClientSide&&binding!=null&&!binding.exists((ServerLevel)level())){discard();return;}
        for(int i=0;i<3&&!isRemoved();i++){
            var step=getDeltaMovement().scale(1./3);
            if (lavaShot() && (frames+1)*LAVA_STEP_PIXELS >= LAVA_RANGE_PIXELS) {
                // Projectile.update expires a range-limited shot before its
                // collision check for this source frame.
                int pixelsLeft = LAVA_RANGE_PIXELS - frames*LAVA_STEP_PIXELS;
                if (pixelsLeft > 0) {
                    setPos(position().add(step.scale((double)pixelsLeft / LAVA_STEP_PIXELS)));
                    frames++;
                }
                if (!level().isClientSide) discard();
                break;
            }
            if (lavaShot() && volcanoFloor>=0 && level() instanceof ServerLevel server
                    && com.stardew.craft.gingerisland.VolcanoPassages.floorAt(server,
                    net.minecraft.core.BlockPos.containing(position().add(step))) != volcanoFloor) { discard(); break; }
            frames++;
            if(level().isClientSide)setPos(position().add(step));
            else {
                boolean active=lavaShot()||frames*16>100;
                var wall=MonsterProjectileMovement.step(this,step,active,binding==null?null:binding.room(),this::hitPlayer,!lavaShot());
                if(wall!=null&&active){
                    if(bounces<=0){breakByWeapon();break;}
                    bounces--;setDeltaMovement(MonsterSpace.reflect(getDeltaMovement(),wall.normal()));hurtMarked=true;
                }
            }
            tailCounter-=16;if(tailCounter<=0){tailCounter=50;tail.addFirst(position());while(tail.size()>(lavaShot()?3:4))tail.removeLast();}
        }
        if (lavaShot() && !level().isClientSide && !isRemoved()) updateFade();
        if(!level().isClientSide&&binding==null&&(tickCount>1200||!level().hasChunkAt(blockPosition())))discard();
    }
    /** BasicProjectile has no contact damager: no thorns; vulnerable hits consume the projectile. */
    public boolean hitPlayer(ServerPlayer player){
        if(level().isClientSide||isRemoved())return false;
        if(lavaShot() && volcanoFloor>=0 && com.stardew.craft.gingerisland.VolcanoPassages.floorAt(player.serverLevel(),player.blockPosition())!=volcanoFloor)return false;
        boolean vulnerable=player.invulnerableTime<=0&&!YobaProtectionState.isActive(player,level().getGameTime())&&!(player.isUsingItem()&&player.getUseItem().getUseAnimation()==net.minecraft.world.item.UseAnim.EAT);
        if(vulnerable){var hit=new com.stardew.craft.monster.MonsterDamageSource(damageSources().mobProjectile(this,null),com.stardew.craft.monster.MonsterDamageSource.Kind.PROJECTILE,lavaShot()?25:15);player.hurt(hit,hit.baseDamage());}
        explode();if(vulnerable)discard();return vulnerable;
    }
    public void breakByWeapon(){if(!level().isClientSide&&!isRemoved()){explode();discard();}}
    private void explode(){if(lavaShot())return;((ServerLevel)level()).sendParticles(com.stardew.craft.weather.ModParticles.SQUID_FIREBALL_IMPACT.get(),getX(),getY(),getZ(),1,0,0,0,0);}
    @Override public boolean isPickable(){return !isRemoved();}
    @Override public boolean hurt(DamageSource source,float amount){if(source.getEntity() instanceof Player p&&(com.stardew.craft.combat.WeaponCombatIdentity.isWeapon(p.getMainHandItem())||p.getMainHandItem().getItem() instanceof net.minecraft.world.item.SwordItem)){breakByWeapon();return true;}return false;}
    @Override protected void addAdditionalSaveData(CompoundTag t){super.addAdditionalSaveData(t);t.putBoolean("LavaShot",lavaShot());t.putInt("VolcanoFloor",volcanoFloor);t.putInt("SourceFrames",frames);t.putInt("Bounces",bounces);t.putInt("TailCounter",tailCounter);if(binding!=null)binding.save(t);}
    @Override protected void readAdditionalSaveData(CompoundTag t){super.readAdditionalSaveData(t);entityData.set(LAVA_SHOT,t.getBoolean("LavaShot"));volcanoFloor=t.contains("VolcanoFloor")?t.getInt("VolcanoFloor"):-1;frames=t.getInt("SourceFrames");if(lavaShot())updateFade();bounces=t.contains("Bounces")?t.getInt("Bounces"):3;tailCounter=t.getInt("TailCounter");binding=MineProjectileBinding.load(t,blockPosition());setNoGravity(true);}
}
