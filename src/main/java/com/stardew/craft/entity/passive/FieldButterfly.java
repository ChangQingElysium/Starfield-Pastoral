package com.stardew.craft.entity.passive;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** Ambient flight. Colour is shared by observers; these butterflies never carry a blessing reward. */
public final class FieldButterfly extends Entity {
    private static final EntityDataAccessor<Integer> COLOUR = SynchedEntityData.defineId(FieldButterfly.class,EntityDataSerializers.INT);
    private ButterflyHabitat.Area area;
    private int flap;
    private double dx,dz,dy;

    public FieldButterfly(EntityType<?> type,Level level) {
        super(type,level);
        setNoGravity(true);
    }
    @Override protected void defineSynchedData() { this.entityData.define(COLOUR,128); }
    public int colour() { return entityData.get(COLOUR); }

    void arrive(ButterflyHabitat.Area habitat,Vec3 pos,int colour) {
        area=habitat;
        entityData.set(COLOUR,colour);
        setPos(pos);
        double angle=random.nextDouble()*Math.PI*2;
        dx=.05*Math.sin(angle);
        dz=.05*Math.cos(angle);
    }

    @Override public void tick() {
        super.tick();
        if (!(level() instanceof ServerLevel world)) return;
        if (area==null || tickCount%20==0 && world.players().stream().noneMatch(p->p.isAlive() && !p.isSpectator() && area.contains(world,p.blockPosition()))) {
            discard();
            return;
        }
        if (--flap<=0) {
            flap=random.nextIntBetweenInclusive(8,15);
            dx=com.stardew.craft.port.PortJava.clamp(dx+(random.nextDouble()-.5)*.065,-.09,.09);
            dz=com.stardew.craft.port.PortJava.clamp(dz+(random.nextDouble()-.5)*.065,-.09,.09);
            dy=.034+random.nextDouble()*.030;
        }
        dy=Math.max(-.045,dy-.007);
        var next=BlockPos.containing(getX()+dx,getY()+dy,getZ()+dz);
        if (!world.isPositionEntityTicking(next) || !area.contains(world,next)) {
            discard();
            return;
        }
        if (!world.noCollision(this,getBoundingBox().move(dx,dy,dz)) || !world.getFluidState(next).isEmpty()) {
            dx=-dx; dz=-dz; dy=.035;
            return;
        }
        setYRot((float)Math.toDegrees(Math.atan2(-dx,dz)));
        setPos(getX()+dx,getY()+dy,getZ()+dz);
    }
    @Override protected void readAdditionalSaveData(CompoundTag tag) {}
    @Override protected void addAdditionalSaveData(CompoundTag tag) {}
}
