package com.stardew.craft.entity.passive;

import com.stardew.craft.entity.npc.StardewNpcEntity;
import com.stardew.craft.model.AnimatedModel;
import com.stardew.craft.model.ModelAnimation;
import com.stardew.craft.sound.ModSounds;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

public final class WildFrog extends Mob implements AnimatedModel {
    private static final EntityDataAccessor<Boolean> SHORE = SynchedEntityData.defineId(WildFrog.class,EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Long> START = SynchedEntityData.defineId(WildFrog.class,EntityDataSerializers.LONG);
    private int direction;
    private double launchY;
    private long launchTick;

    public WildFrog(EntityType<? extends WildFrog> type, Level level) {
        super(type,level);
        setNoAi(true);
        setNoGravity(true);
        setInvulnerable(true);
    }

    @Override protected void defineSynchedData() {
        super.defineSynchedData();
        this.entityData.define(SHORE,false);
        this.entityData.define(START,-1L);
    }

    void arrive(BlockPos feet, int direction, boolean shore) {
        this.direction = direction;
        launchY = feet.getY();
        float yaw = direction > 0 ? -90 : 90;
        moveTo(feet.getX()+.5,launchY,feet.getZ()+.5,yaw,0);
        setYBodyRot(yaw);
        setYHeadRot(yaw);
        entityData.set(SHORE,shore);
        if (!shore) leap();
    }

    private void leap() {
        launchTick = level().getGameTime();
        entityData.set(START,launchTick);
    }

    public boolean shore() { return entityData.get(SHORE); }
    private float age(float partial) { return level().getGameTime() - entityData.get(START) + partial; }
    public float opacity(float partial) { return shore() ? 1 : com.stardew.craft.port.PortJava.clamp((40-age(partial))/20,0,1); }

    @Override public void tick() {
        super.tick();
        if (!(level() instanceof ServerLevel world)) return;
        if (entityData.get(START) < 0) {
            if (tickCount % 4 != 0) return;
            if (!world.getEntitiesOfClass(LivingEntity.class,getBoundingBox().inflate(6),
                    e -> e.isAlive() && !e.isSpectator() && (e instanceof ServerPlayer || e instanceof StardewNpcEntity)
                        && position().subtract(e.position()).horizontalDistanceSqr() <= 36).isEmpty()) leap();
            else if (random.nextFloat() < .01F)
                world.playSound(null,blockPosition(),ModSounds.CROAK.get(),SoundSource.AMBIENT,1,1);
            return;
        }
        double x = getX() + direction * (shore() ? 12.0 : 9.0)/64;
        var foot = BlockPos.containing(x,launchY,getZ());
        if (!world.isPositionEntityTicking(foot) || !shore() && age(0)>=40) {
            discard();
            return;
        }
        int step = (int)(world.getGameTime()-launchTick);
        boolean landing = !shore() || step >= 17;
        if (landing) {
            var surface = foot;
            for (int drop = 0; drop <= 2; drop++, surface = surface.below()) {
                var state = world.getBlockState(surface);
                if (!state.getCollisionShape(world,surface).isEmpty()) break;
                var fluid = state.getFluidState();
                if (fluid.is(FluidTags.WATER)) {
                    double waterY = surface.getY() + fluid.getHeight(world,surface);
                    world.sendParticles(ParticleTypes.SPLASH,x,waterY+.05,getZ(),12,.16,.05,.16,.09);
                    world.playSound(null,surface,ModSounds.DROP_ITEM_IN_WATER.get(),SoundSource.AMBIENT,1,1);
                    discard();
                    return;
                }
            }
        }
        if (shore() && landing) {
            launchTick = world.getGameTime();
            step = 0;
        }
        // Three source frames per server tick. Rain frogs launch at -6px/frame with +.25px/frame².
        double frames = step*3;
        double height = shore() ? Math.max(0,(6*frames-.125*frames*(frames-1))/64)
                : .23*Math.abs(Math.sin(age(0)*Math.PI/7.2));
        var next = BlockPos.containing(x,launchY+height+.05,getZ());
        if (!world.getBlockState(next).getCollisionShape(world,next).isEmpty() || shore() && age(0)>200) {
            discard();
            return;
        }
        setPos(x,launchY+height,getZ());
    }

    @Override public ModelAnimation modelAnimation(boolean moving,float partial) {
        if (entityData.get(START)<0) return ModelAnimation.loop("listen").withTime(((level().getGameTime()+getId())%26+partial)/20);
        return shore() ? ModelAnimation.at("leap",(age(partial)%17)/20)
                : ModelAnimation.loop("skip").withTime(age(partial)/20);
    }
    @Override public int modelTransitionTicks() { return 0; }
    @Override public void travel(Vec3 input) {}
    @Override public boolean isPushable() { return false; }
    @Override public boolean canBeLeashed(net.minecraft.world.entity.player.Player player) { return false; }
    @Override public boolean removeWhenFarAway(double distance) { return false; }
}
