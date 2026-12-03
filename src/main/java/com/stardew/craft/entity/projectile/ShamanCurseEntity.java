package com.stardew.craft.entity.projectile;
import com.stardew.craft.entity.monster.MineShadowShamanEntity;
import com.stardew.craft.effect.ModMobEffects;
import com.stardew.craft.combat.equipment.*;
import com.stardew.craft.item.trinket.TrinketEffectHandler;
import com.stardew.craft.monster.MonsterSpace;
import com.stardew.craft.monster.MonsterProjectileMovement;
import com.stardew.craft.sound.ModSounds;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.*;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.*;
import org.joml.Vector3f;
/** Source DebuffingProjectile 14/7: wavy 15px/frame, four wall bounces, status only. */
@SuppressWarnings("null")
public final class ShamanCurseEntity extends Projectile {
    private int frames,bounces=4,tailCounter=50;
    private MineProjectileBinding binding;
    private final java.util.ArrayDeque<Vec3> tail=new java.util.ArrayDeque<>();
    public ShamanCurseEntity(EntityType<? extends ShamanCurseEntity> type,Level level){super(type,level);setNoGravity(true);}
    @Override protected void defineSynchedData(SynchedEntityData.Builder b){}
    public void launch(MineShadowShamanEntity owner,Player player){setOwner(owner);binding=MineProjectileBinding.from(owner.monsterState().context());setPos(owner.getX(),owner.getY()+.85,owner.getZ());setDeltaMovement(MonsterSpace.aim(position(),player.getBoundingBox(),45./64));}
    public int bouncesLeft(){return bounces;}public int sourceFrames(){return frames;}public java.util.List<Vec3> tail(){return java.util.List.copyOf(tail);}
    public static Vec3 sourceStep(Vec3 velocity,long tick,int substep){double phase=((int)(Math.floorMod(tick,20)*50+substep*1000./60)%1000)*Math.PI/128;return velocity.scale(1./3).add(Math.sin(phase)/8,0,Math.cos(phase)/8);}
    /** Rotate the source wave with the shot, including elevation, rather than fixing it to world XZ. */
    public static Vec3 spatialStep(Vec3 velocity,long tick,int substep){
        Vec3 wave=sourceStep(Vec3.ZERO,tick,substep),forward=velocity.normalize();
        Vec3 right=forward.cross(new Vec3(0,1,0)).normalize();
        if(right.lengthSqr()<1e-8)right=new Vec3(1,0,0);
        return velocity.scale(1./3).add(right.scale(wave.x)).add(forward.scale(wave.z));
    }
    @Override public void tick(){
        super.tick();if(!level().isClientSide&&binding!=null&&!binding.exists((ServerLevel)level())){discard();return;}
        for(int i=0;i<3&&!isRemoved();i++){
            var step=spatialStep(getDeltaMovement(),level().getGameTime(),i);frames++;
            if(level().isClientSide)setPos(position().add(step));
            else {
                boolean active=frames*16>100;
                var wall=MonsterProjectileMovement.step(this,step,active,binding==null?null:binding.room(),this::hitPlayer);
                if(wall!=null&&active){
                    if(bounces<=0){breakByWeapon();break;}
                    bounces--;var velocity=getDeltaMovement();if(velocity.dot(wall.normal())<0)setDeltaMovement(MonsterSpace.reflect(velocity,wall.normal()));hurtMarked=true;
                }
            }
            tailCounter-=16;if(tailCounter<=0){tailCounter=50;tail.addFirst(position());while(tail.size()>4)tail.removeLast();}
        }
        if(!level().isClientSide&&binding==null&&(tickCount>1200||!level().hasChunkAt(blockPosition())))discard();
    }
    /** Immunity consumes neither HP nor the projectile; no contact-only Yoba/eating/i-frame gate. */
    public boolean hitPlayer(ServerPlayer player){
        if(level().isClientSide||isRemoved())return false;
        var protection=EquipmentNegativeStatusProtection.decideMilliseconds(player,8000);
        if(protection.resisted()||player.hasEffect(ModMobEffects.SQUID_INK_RAVIOLI)||TrinketEffectHandler.blocksNegativeEffects(player))return false;
        EquipmentMobEffectHandler.addPreAdjustedEffect(player,new MobEffectInstance(ModMobEffects.JINXED,protection.durationTicks(),0));
        explode();playSound(ModSounds.DEBUFF_HIT.get(),1,(float)Math.pow(2,-.1+random.nextDouble()*.353));discard();return true;
    }
    public void breakByWeapon(){if(!level().isClientSide&&!isRemoved()){explode();discard();}}
    private void explode(){((ServerLevel)level()).sendParticles(com.stardew.craft.weather.ModParticles.SHAMAN_CURSE_IMPACT.get(),getX(),getY(),getZ(),1,0,0,0,0);}
    @Override public boolean isPickable(){return !isRemoved();}
    @Override public boolean hurt(DamageSource source,float amount){if(source.getEntity() instanceof Player p&&(com.stardew.craft.combat.WeaponCombatIdentity.isWeapon(p.getMainHandItem())||p.getMainHandItem().getItem() instanceof net.minecraft.world.item.SwordItem)){breakByWeapon();return true;}return false;}
    @Override protected void addAdditionalSaveData(CompoundTag t){super.addAdditionalSaveData(t);t.putInt("SourceFrames",frames);t.putInt("Bounces",bounces);t.putInt("TailCounter",tailCounter);if(binding!=null)binding.save(t);}
    @Override protected void readAdditionalSaveData(CompoundTag t){super.readAdditionalSaveData(t);frames=t.getInt("SourceFrames");bounces=t.contains("Bounces")?t.getInt("Bounces"):4;tailCounter=t.getInt("TailCounter");binding=MineProjectileBinding.load(t,blockPosition());setNoGravity(true);}
}
