package com.stardew.craft.entity.festival;

import com.stardew.craft.model.AnimatedModel;
import com.stardew.craft.model.ModelAnimation;
import com.stardew.craft.entity.ModEntities;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.core.BlockPos;
import java.util.Random;
import javax.annotation.Nullable;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundAddEntityPacket;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerEntity;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;

@SuppressWarnings("null")
public class MoonlightJellyEntity extends Entity implements AnimatedModel {
    private static final EntityDataAccessor<Float> DATA_ALPHA = SynchedEntityData.defineId(MoonlightJellyEntity.class, EntityDataSerializers.FLOAT);

    private static final EntityDataAccessor<Byte> COVE_FORM = SynchedEntityData.defineId(MoonlightJellyEntity.class, EntityDataSerializers.BYTE);
    private static final EntityDataAccessor<Long> FESTIVAL_BORN = SynchedEntityData.defineId(MoonlightJellyEntity.class, EntityDataSerializers.LONG);
    public boolean festival() { return entityData.get(FESTIVAL_BORN) != Long.MIN_VALUE; }
    @Nullable private BlockPos coveAnchor;
    private int coveDay;
    private double xRange, zRange, xPeriod, zPeriod, phase;

    @Nullable public BlockPos coveAnchor() { return coveAnchor; }
    public int coveDay() { return coveDay; }
    public boolean small() { return entityData.get(COVE_FORM) == 2; }
    public boolean green() { return entityData.get(COVE_FORM) == 3; }

    public void setFestivalForm(boolean small, boolean green, long born) {
        entityData.set(FESTIVAL_BORN, born);
        entityData.set(COVE_FORM, (byte) (small ? 2 : green ? 3 : 0));
        setAlpha(1.0F);
    }

    public void setCoveDrift(BlockPos pos, int day, boolean small, boolean green, Random motion) {
        coveAnchor = pos.immutable();
        coveDay = day;
        entityData.set(COVE_FORM, (byte) (small ? 2 : green ? 3 : 1));
        setAlpha(1.0F);
        xRange = motion.nextDouble() < .76 ? .25 : 0;
        zRange = motion.nextDouble() < .76 ? .1875 : 0;
        xPeriod = 110 + motion.nextDouble() * 50;
        zPeriod = 110 + motion.nextDouble() * 50;
        phase = motion.nextDouble() * Math.PI * 2;
        setYRot(motion.nextFloat() * 360F);
        drift();
    }

    private void drift() {
        double t = level().getGameTime() * Math.PI * 2;
        double x = coveAnchor.getX() + .5 + xRange * Math.sin(t / xPeriod + phase);
        double z = coveAnchor.getZ() + .5 + zRange * Math.cos(t / zPeriod + phase);
        double y = coveAnchor.getY() + (small() ? .25 : -.16) + .055 * Math.sin(t / 137 + phase);
        setPos(x, y, z);
    }

    public MoonlightJellyEntity(EntityType<?> type, Level level) {
        super(type, level);
        this.noPhysics = true;
        this.setNoGravity(true);
    }

    /** Frustum-cull the whole shoal instead of drawing every jelly off screen; covers the widest glow billboard. */
    @Override
    public net.minecraft.world.phys.AABB getBoundingBoxForCulling() {
        return getBoundingBox().inflate(2.0D);
    }

    public MoonlightJellyEntity(Level level, double x, double y, double z) {
        this(ModEntities.MOONLIGHT_JELLY.get(), level);
        setPos(x, y, z);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(FESTIVAL_BORN, Long.MIN_VALUE);
        builder.define(DATA_ALPHA, 0.0F);
        builder.define(COVE_FORM, (byte) 0);
    }

    @Override
    public void tick() {
        super.tick();
        if (coveAnchor != null) drift();
        this.setNoGravity(true);
        this.setGlowingTag(false);
    }

    public float getAlpha() {
        return this.entityData.get(DATA_ALPHA);
    }

    public void setAlpha(float alpha) {
        this.entityData.set(DATA_ALPHA, Math.max(0.0F, Math.min(1.0F, alpha)));
    }

    @Override
    public ModelAnimation modelAnimation(boolean moving, float partialTick) {
        var pulse = ModelAnimation.loop("animation");
        if (festival()) {
            int cycle = small() ? 16 : 20;
            long elapsed = level().getGameTime() - entityData.get(FESTIVAL_BORN);
            return pulse.withTime(1.65 * (Math.floorMod(elapsed, cycle) + partialTick) / cycle);
        }
        if (entityData.get(COVE_FORM) == 0) return pulse;
        return pulse.withTime(((level().getGameTime() + partialTick + Math.floorMod(getUUID().hashCode(), 33)) % 33) / 20.0);
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
    }

    @Override
    public boolean isPushable() {
        return false;
    }

    @Override
    public boolean canBeCollidedWith() {
        return false;
    }

    @Override
    public boolean isPickable() {
        return false;
    }

    @Override
    public boolean isInvulnerableTo(DamageSource source) {
        return true;
    }

    @Override
    public boolean shouldBeSaved() {
        return false;
    }

    @Override
    public Packet<ClientGamePacketListener> getAddEntityPacket(ServerEntity serverEntity) {
        return new ClientboundAddEntityPacket(this, serverEntity);
    }
}
