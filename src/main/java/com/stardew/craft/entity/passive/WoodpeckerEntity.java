package com.stardew.craft.entity.passive;

import com.stardew.craft.entity.npc.StardewNpcEntity;
import com.stardew.craft.model.AnimatedModel;
import com.stardew.craft.model.ModelAnimation;
import com.stardew.craft.sound.ModSounds;
import com.stardew.craft.tree.prefab.PrefabTreeRegistry;
import java.util.Comparator;
import net.minecraft.core.BlockPos;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

public final class WoodpeckerEntity extends Mob implements AnimatedModel {
    public enum Action { CLING, DRUM, SPRING, FLIGHT }
    private static final Action[] ACTIONS = Action.values();
    private static final EntityDataAccessor<Integer> POSE = SynchedEntityData.defineId(WoodpeckerEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Long> SINCE = SynchedEntityData.defineId(WoodpeckerEntity.class, EntityDataSerializers.LONG);
    private static final int[] TURNS = {0, 35, -35, 70, -70, 110, -110, 150, -150, 180};
    private BlockPos treeRoot, log;
    private BlockState bark;
    private OutdoorHabitat habitat;
    private Vec3 outward, heading;
    private int deadline, impacts;

    public WoodpeckerEntity(EntityType<? extends WoodpeckerEntity> type, Level level) {
        super(type,level);
        setNoGravity(true);
        setNoAi(true);
        setInvulnerable(true);
    }

    @Override protected void defineSynchedData() {
        super.defineSynchedData();
        this.entityData.define(POSE,0);
        this.entityData.define(SINCE,0L);
    }

    public Action action() { return ACTIONS[entityData.get(POSE)]; }
    public BlockPos treeRoot() { return treeRoot; }

    void attach(BlockPos root, WoodpeckerHabitat.Bark hold) {
        treeRoot = root;
        log = hold.log();
        bark = level().getBlockState(log);
        habitat = WoodpeckerHabitat.at((ServerLevel)level(),root);
        outward = Vec3.atLowerCornerOf(hold.outward().getNormal());
        setPos(hold.feet());
        face(outward.scale(-1));
    }

    private void face(Vec3 direction) {
        float yaw = (float)Math.toDegrees(Math.atan2(-direction.x,direction.z));
        setYRot(yaw);
        setYHeadRot(yaw);
        setYBodyRot(yaw);
    }

    private void begin(Action action) {
        entityData.set(POSE,action.ordinal());
        entityData.set(SINCE,level().getGameTime());
    }

    void leaveTree(LivingEntity intruder) {
        heading = intruder==null ? outward : position().subtract(intruder.position()).multiply(1,0,1).normalize();
        if (heading.lengthSqr()<.01) heading = outward;
        begin(Action.SPRING);
    }

    private boolean escapeStep(ServerLevel world, Vec3 preferred) {
        for (int turn : TURNS) {
            Vec3 direction = preferred.yRot((float)Math.toRadians(turn));
            Vec3 flat = direction.scale(18.0/64);
            for (double rise : new double[]{3.0/64, 0}) {
                var step = flat.add(0,rise,0);
                if (!world.hasChunkAt(BlockPos.containing(position().add(step)))) continue;
                var sweep = getBoundingBox().expandTowards(step).deflate(.001);
                if (world.getBlockCollisions(this,sweep).iterator().hasNext()) continue;
                face(direction);
                move(MoverType.SELF,step);
                if (action()==Action.FLIGHT) heading = direction;
                return true;
            }
        }
        return false;
    }

    @Override public void tick() {
        super.tick();
        if (!(level() instanceof ServerLevel world)) return;
        if (habitat==null || (tickCount%10==0 && world.players().stream().noneMatch(p ->
                p.isAlive() && !p.isSpectator() && habitat.equals(WoodpeckerHabitat.at(world,p.blockPosition()))))) {
            discard();
            return;
        }
        if (action()==Action.FLIGHT || action()==Action.SPRING) {
            long age = world.getGameTime()-entityData.get(SINCE);
            if (action()==Action.SPRING && age>=5) { begin(Action.FLIGHT); age=0; }
            if (!escapeStep(world,action()==Action.SPRING ? outward : heading) || getY()>=world.getMaxBuildHeight()-1
                    || !habitat.contains(world,new BlockPos(getBlockX(),treeRoot.getY(),getBlockZ()))) {
                discard();
            } else if (action()==Action.FLIGHT && (age*50)%260 <50) {
                world.playSound(null,blockPosition(),ModSounds.CROW_FLAP.get(),SoundSource.AMBIENT,.32F,1);
            }
            return;
        }
        face(outward.scale(-1));
        if (tickCount%4==0) {
            var tree = PrefabTreeRegistry.get(world).getByRoot(treeRoot);
            var intruder = world.getEntitiesOfClass(LivingEntity.class,getBoundingBox().inflate(6),
                    e -> (e instanceof ServerPlayer || e instanceof StardewNpcEntity)
                            && e.isAlive() && !e.isSpectator() && distanceToSqr(e)<=36)
                    .stream().min(Comparator.comparingDouble(this::distanceToSqr)).orElse(null);
            if (intruder!=null || tree==null || tree.felled() || !world.getBlockState(log).is(bark.getBlock())) {
                leaveTree(intruder);
                return;
            }
        }
        if (action()==Action.CLING && tickCount>=deadline) {
            impacts = 2+random.nextInt(6);
            deadline = tickCount + impacts*4;
            begin(Action.DRUM);
        } else if (action()==Action.DRUM) {
            long age = world.getGameTime()-entityData.get(SINCE);
            if (age%4==2 && age<impacts*4) {
                world.playSound(null,blockPosition(),ModSounds.COWBOY_GUNSHOT.get(),SoundSource.AMBIENT,.30F,1);
            }
            if (tickCount>=deadline) {
                begin(Action.CLING);
                deadline = tickCount+4+20+random.nextInt(40);
            }
        }
    }

    @Override public ModelAnimation modelAnimation(boolean moving,float partialTick) {
        double time = Math.max(0,level().getGameTime()-entityData.get(SINCE)+partialTick)/20.;
        return switch (action()) {
            case CLING -> ModelAnimation.loop("cling").withTime(time);
            case DRUM -> ModelAnimation.loop("drum").withTime(time);
            case SPRING -> ModelAnimation.at("spring",time);
            case FLIGHT -> ModelAnimation.loop("flight").withTime(time);
        };
    }

    @Override public int modelTransitionTicks() { return 1; }
    @Override public void travel(Vec3 input) {}
    @Override public boolean isPushable() { return false; }
    @Override protected void doPush(Entity entity) {}
    @Override protected void pushEntities() {}
    @Override public boolean canBeLeashed(net.minecraft.world.entity.player.Player player) { return false; }
}
