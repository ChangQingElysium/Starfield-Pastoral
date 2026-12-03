package com.stardew.craft.entity.projectile;

import com.stardew.craft.combat.equipment.EquipmentMobEffectHandler;
import com.stardew.craft.combat.equipment.EquipmentNegativeStatusProtection;
import com.stardew.craft.effect.ModMobEffects;
import com.stardew.craft.entity.monster.MineBlueSquidEntity;
import com.stardew.craft.item.trinket.TrinketEffectHandler;
import com.stardew.craft.mining.MineFloorAddress;
import com.stardew.craft.mining.MineFloorDataManager;
import com.stardew.craft.monster.MonsterProjectileMovement;
import com.stardew.craft.monster.MonsterSpace;
import com.stardew.craft.sound.ModSounds;
import java.util.ArrayDeque;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** Blue Squid's status-only shot. Its lifetime belongs to the room generation, not its caster. */
public final class BlueSquidBubbleEntity extends Projectile {
    private static final int GRACE_MS=100;
    private final ArrayDeque<Vec3> tail=new ArrayDeque<>();
    private int elapsed,bounces=3;
    private MineFloorAddress room;
    private UUID generation;

    public BlueSquidBubbleEntity(EntityType<? extends BlueSquidBubbleEntity> type, Level level) {
        super(type,level);
        setNoGravity(true);
    }

    @Override protected void defineSynchedData(SynchedEntityData.Builder builder) {}

    public void launch(MineBlueSquidEntity caster, Player player) {
        setOwner(caster);
        var context=caster.monsterState().context();
        generation=context.generation();
        if(generation!=null) room=context.address();
        var source=caster.getBoundingBox().getCenter();
        setPos(source.x,source.y-getBbHeight()/2,source.z);
        setDeltaMovement(MonsterSpace.aim(position(),player.getBoundingBox(),24./64));
    }

    public List<Vec3> tail() { return List.copyOf(tail); }

    @Override public void tick() {
        super.tick();
        if(level().isClientSide) {
            tail.addFirst(position());
            while(tail.size()>4) tail.removeLast();
            return;
        }
        var server=(ServerLevel)level();
        if(room!=null) {
            var data=MineFloorDataManager.get(server).getFloorData(room);
            if(!room.equals(MineFloorAddress.at(blockPosition())) || data==null || !generation.equals(data.generationId())) {
                discard();
                return;
            }
        }
        if(elapsed>=12_000 || !server.hasChunkAt(blockPosition())) {
            discard();
            return;
        }
        for(int i=0;i<3&&!isRemoved();i++) {
            elapsed+=i==2?18:16;
            var delta=ShamanCurseEntity.spatialStep(getDeltaMovement(),level().getGameTime(),i);
            boolean active=elapsed>GRACE_MS;
            var wall=MonsterProjectileMovement.step(this,delta,active,room,this::hitPlayer);
            // A close wall can stop the shot during launch grace; it can't consume a bounce
            // or let the bubble reach a player behind solid MC geometry.
            if(wall==null || !active) continue;
            if(bounces--<=0) {
                pop();
                break;
            }
            Vec3 velocity=getDeltaMovement();
            if(velocity.dot(wall.normal())<0) setDeltaMovement(MonsterSpace.reflect(velocity,wall.normal()));
            hurtMarked=true;
        }
    }

    boolean hitPlayer(ServerPlayer player) {
        var protection=EquipmentNegativeStatusProtection.decideMilliseconds(player,10_000);
        if(protection.resisted() || player.hasEffect(ModMobEffects.SQUID_INK_RAVIOLI)
                || TrinketEffectHandler.blocksNegativeEffects(player)) return false;
        EquipmentMobEffectHandler.addPreAdjustedEffect(player,
                new MobEffectInstance(ModMobEffects.SQUID_WEAKNESS,protection.durationTicks(),0));
        pop();
        return true;
    }

    private void pop() {
        var server=(ServerLevel)level();
        server.sendParticles(ParticleTypes.BUBBLE_POP,getX(),getY()+.15,getZ(),12,.19,.19,.19,.04);
        playSound(ModSounds.DEBUFF_HIT.get(),.65F,1.12F);
        discard();
    }

    @Override public boolean isPickable() { return !isRemoved(); }
    @Override public boolean hurt(net.minecraft.world.damagesource.DamageSource source,float amount) {
        if(!level().isClientSide && source.getEntity() instanceof Player player
                && (com.stardew.craft.combat.WeaponCombatIdentity.isWeapon(player.getMainHandItem())
                    || player.getMainHandItem().getItem() instanceof net.minecraft.world.item.SwordItem)) {
            pop();
            return true;
        }
        return false;
    }

    @Override protected void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putInt("SquidBubbleElapsed",elapsed);
        tag.putInt("SquidBubbleBounces",bounces);
        if(room!=null) {
            tag.putInt("SquidRoomFloor",room.number());tag.putInt("SquidRoomWing",room.wing());
            tag.putUUID("SquidRoomGeneration",generation);
        }
    }

    @Override protected void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        elapsed=tag.getInt("SquidBubbleElapsed");
        bounces=tag.contains("SquidBubbleBounces")?tag.getInt("SquidBubbleBounces"):3;
        if(tag.hasUUID("SquidRoomGeneration")) {
            room=new MineFloorAddress(tag.getInt("SquidRoomWing"),tag.getInt("SquidRoomFloor"));
            generation=tag.getUUID("SquidRoomGeneration");
        }
    }
}
