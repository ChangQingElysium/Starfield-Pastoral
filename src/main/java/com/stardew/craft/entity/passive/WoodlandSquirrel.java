package com.stardew.craft.entity.passive;

import com.stardew.craft.block.utility.TapperBlock;
import com.stardew.craft.entity.npc.StardewNpcEntity;
import com.stardew.craft.event.WildTreeShakeEvents;
import com.stardew.craft.model.AnimatedModel;
import com.stardew.craft.model.ModelAnimation;
import com.stardew.craft.tree.WildTrees;
import com.stardew.craft.tree.prefab.PrefabTreeInstance;
import com.stardew.craft.tree.prefab.PrefabTreeRegistry;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

public final class WoodlandSquirrel extends Mob implements AnimatedModel {
    enum Action { SIT, NIBBLE, RUN, CLIMB }
    private static final Action[] ACTIONS=Action.values();
    private static final EntityDataAccessor<Integer> ACTION=SynchedEntityData.defineId(WoodlandSquirrel.class,EntityDataSerializers.INT);
    private static final EntityDataAccessor<Long> START=SynchedEntityData.defineId(WoodlandSquirrel.class,EntityDataSerializers.LONG);
    private static final double STEP=12.0/64;
    private SquirrelHabitat.Route path;
    private UUID startledBy;
    private int duration;

    public WoodlandSquirrel(EntityType<? extends WoodlandSquirrel> type, Level level) {
        super(type,level);
        setNoGravity(true);
        setNoAi(true);
        setInvulnerable(true);
    }
    @Override protected void defineSynchedData() {
        super.defineSynchedData();
        this.entityData.define(ACTION,Action.SIT.ordinal());
        this.entityData.define(START,0L);
    }

    void arrive(SquirrelHabitat.Route path) {
        this.path=path;
        var pos=net.minecraft.world.phys.Vec3.atBottomCenterOf(path.start());
        float yaw=path.side()>0?90:-90;
        moveTo(pos.x,pos.y,pos.z,yaw,0);
        setYBodyRot(yaw);
        setYHeadRot(yaw);
        begin(Action.SIT,20);
    }

    private void begin(Action action,int ticks) {
        entityData.set(ACTION,action.ordinal());
        entityData.set(START,level().getGameTime());
        duration=ticks;
    }

    Action action() { return ACTIONS[entityData.get(ACTION)]; }
    public boolean climbing() { return action()==Action.CLIMB; }

    private void checkPeople(ServerLevel world) {
        var people=world.getEntitiesOfClass(LivingEntity.class,getBoundingBox().inflate(12,4,12),
                who -> who.isAlive() && !who.isSpectator() && (who instanceof ServerPlayer || who instanceof StardewNpcEntity)
                        && who.position().subtract(position()).horizontalDistanceSqr()<=144);
        if (people.isEmpty()) return;
        var viewer=people.stream().filter(ServerPlayer.class::isInstance).findFirst();
        viewer.ifPresent(who -> startledBy=who.getUUID());
        begin(Action.RUN,0);
    }

    @Override public void tick() {
        super.tick();
        if (!(level() instanceof ServerLevel world) || path==null) return;
        var tree=PrefabTreeRegistry.get(world).getByRoot(path.tree());
        if (tree==null || tree.felled() || !world.isPositionEntityTicking(path.tree())) {
            discard();
            return;
        }
        if (action().ordinal()<=Action.NIBBLE.ordinal() && tickCount%4==0) checkPeople(world);
        long age=world.getGameTime()-entityData.get(START);
        switch (action()) {
            case SIT -> { if (age>=duration) begin(Action.NIBBLE,8*random.nextIntBetweenInclusive(2,7)+4); }
            case NIBBLE -> { if (age>=duration) begin(Action.SIT,random.nextInt(40)); }
            case RUN -> approach(world);
            case CLIMB -> {
                setPos(getX(),path.start().getY()+Math.min(age,14)*STEP,getZ());
                if (age>=14) {
                    shake(world,tree);
                    discard();
                }
            }
        }
    }

    private void approach(ServerLevel world) {
        double remaining=Math.abs(getX()-path.faceX());
        double next=getX()-path.side()*Math.min(STEP,remaining);
        var foot=BlockPos.containing(next,getY(),getZ());
        if (!foot.equals(path.tree()) && !RabbitHabitat.passable(world,foot)) {
            discard();
            return;
        }
        setPos(next,getY(),getZ());
        if (remaining<=STEP) begin(Action.CLIMB,14);
    }

    private void shake(ServerLevel world,PrefabTreeInstance tree) {
        var def=WildTrees.findByModernRoot(world.getBlockState(tree.root()));
        if (def==null || !TapperBlock.attachedTappers(world,tree.members()).isEmpty()) return;
        var viewer=startledBy==null?null:world.getPlayerByUUID(startledBy);
        if (viewer==null) viewer=world.getNearestPlayer(this,64);
        WildTreeShakeEvents.shake(world,tree.root(),def,viewer instanceof ServerPlayer player?player:null,getY()+.4);
    }

    @Override public ModelAnimation modelAnimation(boolean moving,float partial) {
        double t=Math.max(0,level().getGameTime()-entityData.get(START)+partial)/20;
        String clip=switch(action()) {case SIT -> "sit"; case NIBBLE -> "nibble"; case RUN -> "scamper"; case CLIMB -> "climb";};
        return ModelAnimation.loop(clip).withTime(t);
    }
    @Override public int modelTransitionTicks() { return 0; }
    @Override public void travel(Vec3 input) {}
    @Override public boolean isPushable() { return false; }
    @Override public boolean canBeLeashed(net.minecraft.world.entity.player.Player player) { return false; }
    @Override protected void doPush(Entity entity) {}
    @Override protected void pushEntities() {}
    @Override public boolean removeWhenFarAway(double distance) { return false; }
}
