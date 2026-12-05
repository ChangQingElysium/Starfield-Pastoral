package com.stardew.craft.entity.passive;

import com.stardew.craft.block.nature.BerryBushBlock;
import com.stardew.craft.blockentity.BushBlockEntity;
import com.stardew.craft.model.AnimatedModel;
import com.stardew.craft.model.ModelAnimation;
import com.stardew.craft.sound.ModSounds;
import net.minecraft.core.BlockPos;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

public final class WildRabbit extends Mob implements AnimatedModel {
    private static final EntityDataAccessor<Boolean> WINTER = SynchedEntityData.defineId(WildRabbit.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Long> RUN_START = SynchedEntityData.defineId(WildRabbit.class, EntityDataSerializers.LONG);
    private OutdoorHabitat habitat;
    private int direction;
    private java.util.UUID observer;

    public WildRabbit(EntityType<? extends WildRabbit> type, Level level) {
        super(type, level);
        setNoAi(true);
        setNoGravity(true);
        setInvulnerable(true);
    }

    @Override protected void defineSynchedData() {
        super.defineSynchedData();
        this.entityData.define(WINTER, false);
        this.entityData.define(RUN_START, -1L);
    }

    void arrive(OutdoorHabitat home, BlockPos start, int direction, boolean winter) {
        habitat = home;
        this.direction = direction;
        float yaw = direction > 0 ? -90 : 90;
        moveTo(start.getX()+.5, start.getY(), start.getZ()+.5, yaw, 0);
        setYBodyRot(yaw);
        setYHeadRot(yaw);
        entityData.set(WINTER, winter);
    }

    public boolean winter() { return entityData.get(WINTER); }
    public boolean running() { return entityData.get(RUN_START) >= 0; }

    void sightedBy(ServerPlayer viewer) {
        if (!running() && viewer.isAlive() && !viewer.isSpectator() && habitat != null
                && distanceToSqr(viewer) <= 96*96 && habitat.contains(viewer.serverLevel(), viewer.blockPosition())
                && viewer.hasLineOfSight(this)) {
            observer = viewer.getUUID();
            entityData.set(RUN_START, level().getGameTime());
        }
    }

    @Override public void tick() {
        super.tick();
        if (!(level() instanceof ServerLevel world) || !running()) return;
        // Six source pixels per 60 Hz frame, 64 source pixels per tile.
        double x = getX() + direction * (18.0/64);
        var next = BlockPos.containing(x, getY(), getZ());
        if (!world.isPositionEntityTicking(next) || !habitat.contains(world,next)) {
            discard();
            return;
        }
        var root = RabbitHabitat.bushAt(world,next);
        if (root != null) {
            var plant = world.getBlockState(root).getBlock();
            if (plant instanceof BerryBushBlock berry && world.getPlayerByUUID(observer) instanceof ServerPlayer viewer)
                berry.harvestIfRipe(world,root,viewer,true);
            world.blockEvent(root,plant,BushBlockEntity.RUSTLE,0);
            world.playSound(null,root,ModSounds.LEAFRUSTLE.get(),SoundSource.AMBIENT,.8F,1);
            discard();
        } else if (RabbitHabitat.passable(world,next)) {
            setPos(x,getY(),getZ());
        } else {
            discard();
        }
    }

    @Override public ModelAnimation modelAnimation(boolean moving, float partial) {
        return running() ? ModelAnimation.loop("bound").withTime((level().getGameTime()-entityData.get(RUN_START)+partial)/20)
                : ModelAnimation.loop("crouch");
    }
    @Override public int modelTransitionTicks() { return 0; }
    @Override public void travel(Vec3 input) {}
    @Override public boolean isPushable() { return false; }
    @Override protected void doPush(Entity entity) {}
    @Override protected void pushEntities() {}
    @Override public boolean canBeLeashed(net.minecraft.world.entity.player.Player player) { return false; }
    @Override public boolean removeWhenFarAway(double distance) { return false; }
}
