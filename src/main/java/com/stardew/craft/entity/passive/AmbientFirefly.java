package com.stardew.craft.entity.passive;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

public final class AmbientFirefly extends Entity {
    private ButterflyHabitat.Area area;
    private double dx, dz, restHeight;
    private boolean jungle;

    public AmbientFirefly(EntityType<?> type, Level level) { super(type,level); setNoGravity(true); }
    void arrive(ButterflyHabitat.Area area, Vec3 pos, boolean jungle) {
        this.area = area;
        this.jungle = jungle;
        setPos(pos);
        restHeight = pos.y;
        dx = random.nextIntBetweenInclusive(-10,10) * .3 / 64;
        dz = random.nextIntBetweenInclusive(-10,10) * .3 / 64;
    }

    @Override public void tick() {
        super.tick();
        if (!(level() instanceof ServerLevel world)) return;
        if (area == null || tickCount % 20 == 0 && world.players().stream().noneMatch(p ->
                !p.isSpectator() && p.isAlive() && area.contains(world,p.blockPosition())
                        && (!jungle || ButterflyHabitat.inEastJungle(world,p.blockPosition())))) {
            discard();
            return;
        }
        // Three source updates per server tick, each bounded to one original pixel.
        double x=getX(), z=getZ();
        for (int i=0; i<3; i++) {
            x += dx/3;
            z += dz/3;
            dx = com.stardew.craft.port.PortJava.clamp(dx + random.nextIntBetweenInclusive(-1,1) * .3/64, -3.0/64, 3.0/64);
            dz = com.stardew.craft.port.PortJava.clamp(dz + random.nextIntBetweenInclusive(-1,1) * .3/64, -3.0/64, 3.0/64);
        }
        double y = restHeight + .13 * Math.sin((tickCount + getId()) * .073);
        var next = BlockPos.containing(x,y,z);
        if (!world.isPositionEntityTicking(next) || !area.contains(world,next)
                || jungle && !ButterflyHabitat.inEastJungle(world,next)) { discard(); return; }
        if (world.noCollision(this,getBoundingBox().move(x-getX(),y-getY(),z-getZ())) && world.getFluidState(next).isEmpty())
            setPos(x,y,z);
        else { dx=-dx; dz=-dz; }
    }
    @Override protected void defineSynchedData() {}
    @Override protected void readAdditionalSaveData(CompoundTag tag) {}
    @Override protected void addAdditionalSaveData(CompoundTag tag) {}
}
