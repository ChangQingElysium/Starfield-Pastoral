package com.stardew.craft.communitycenter;

import com.stardew.craft.entity.passive.PerchingEntity;
import com.stardew.craft.model.AnimatedModel;
import com.stardew.craft.model.ModelAnimation;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

public final class CinemaBird extends PerchingEntity implements AnimatedModel {
    public enum Plumage { BROWN, BLUE, WHITE, RED, CROW, OWL }
    public enum Action {
        PERCH("perch","idle",true), PECK("peck","peck",false),
        DEPART("depart","takeoff",false), FLAP("flap","fly",true), GLIDE("glide","fly_slow",true),
        ALIGHT("alight","takeoff",false), ROOST("roost","sleep",true), ROOST_LOOK("roost_look","wake",false);
        final String clip, crowClip;
        final boolean loop;
        Action(String clip, String crowClip, boolean loop) {
            this.clip = clip;
            this.crowClip = crowClip;
            this.loop = loop;
        }
    }
    private static final Action[] ACTIONS = Action.values();
    private static final Plumage[] COLORS = Plumage.values();
    private static final EntityDataAccessor<Integer> COLOR = SynchedEntityData.defineId(CinemaBird.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> ACTION = SynchedEntityData.defineId(CinemaBird.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Long> SINCE = SynchedEntityData.defineId(CinemaBird.class, EntityDataSerializers.LONG);
    CinemaFlock.Audience audience;
    int perch;
    private int waitFrames, lookFrames, retryAt;

    public CinemaBird(EntityType<? extends CinemaBird> type, Level level) { super(type,level); }

    @Override protected void defineSynchedData() {
        this.entityData.define(COLOR,0);
        this.entityData.define(ACTION,0);
        this.entityData.define(SINCE,0L);
    }
    static Plumage songbird(int index) { return COLORS[index]; }
    public Plumage plumage() { return COLORS[entityData.get(COLOR)]; }
    public Action action() { return ACTIONS[entityData.get(ACTION)]; }

    void arrive(CinemaFlock.Audience group, int seat, Plumage color) {
        audience = group;
        perch = seat;
        setPos(CinemaFlock.feet((ServerLevel)level(),seat));
        entityData.set(COLOR,color.ordinal());
        setYRot(random.nextInt(4)*90);
        pose(group.roost() ? Action.ROOST : Action.PERCH);
        waitFrames = 100+random.nextInt(200);
        lookFrames = 10+random.nextInt(70);
    }

    private void pose(Action next) {
        entityData.set(ACTION,next.ordinal());
        entityData.set(SINCE,level().getGameTime());
    }

    @Override public boolean broadcastToPlayer(ServerPlayer p) { return CinemaFlock.sees(p,audience) && super.broadcastToPlayer(p); }
    @Override protected void readAdditionalSaveData(CompoundTag tag) {}
    @Override protected void addAdditionalSaveData(CompoundTag tag) {}
    @Override protected boolean flightClear(ServerLevel level, Vec3 pos) { return CinemaFlock.clear(level,pos); }

    @Override protected void flightMotion(FlightMotion motion) {
        Action next = switch (motion) {
            case TAKEOFF -> Action.DEPART;
            case FLAP -> Action.FLAP;
            case GLIDE -> Action.GLIDE;
            case LAND -> Action.ALIGHT;
        };
        if (action()!=next) pose(next);
    }

    @Override protected void landed() {
        pose(Action.PERCH);
        setYRot(random.nextInt(4)*90);
        waitFrames = 350+random.nextInt(150)+(random.nextFloat()<.75F ? 200+random.nextInt(100) : 0);
    }

    @Override protected void perchedTick(ServerLevel level) {
        if (audience==null) { discard(); return; }
        if (tickCount%10==0) {
            var feet = CinemaFlock.feet(level,perch);
            if (feet==null || feet.distanceToSqr(position())>1e-6) { discard(); return; }
        }
        long age = level.getGameTime()-entityData.get(SINCE);
        if (action()==Action.PECK && age>=8) pose(Action.PERCH);
        if (action()==Action.ROOST_LOOK && age>=18) pose(Action.ROOST);
        if ((action()==Action.PERCH || action()==Action.ROOST) && (lookFrames-=3)<=0) {
            lookFrames = 10+random.nextInt(20);
            if (random.nextFloat()<.75F) {
                lookFrames += 50+random.nextInt(50);
                if (!audience.roost() && random.nextBoolean()) setYRot(getYRot()+180);
            }
            pose(audience.roost() ? Action.ROOST_LOOK : Action.PECK);
        }
        if (audience.roost()) return;
        waitFrames -= 3;
        if (tickCount<retryAt || (waitFrames>0 && (tickCount%5!=0 || !CinemaFlock.approached(level,audience,position())))) return;
        var flock = level.getEntitiesOfClass(CinemaBird.class,CinemaFlock.ROOM);
        var free = CinemaFlock.free(level,audience,flock,true);
        while (!free.isEmpty()) {
            int next = free.remove(random.nextInt(free.size()));
            var route = CinemaFlock.route(level,position(),CinemaFlock.feet(level,next));
            if (route.isEmpty()) continue;
            perch = next;
            takeOff(route);
            return;
        }
        retryAt = tickCount+20;
        waitFrames = 800+random.nextInt(400);
    }

    @Override public ModelAnimation modelAnimation(boolean moving, float partialTick) {
        var action = action();
        String clip = plumage()==Plumage.CROW ? action.crowClip : action.clip;
        double seconds = Math.max(0,level().getGameTime()-entityData.get(SINCE)+partialTick)/20.;
        // The crow's takeoff runs from folded wings to open wings in 0.16 seconds.
        if (plumage()==Plumage.CROW && action==Action.ALIGHT) seconds = Math.max(0,.16-seconds);
        return (action.loop ? ModelAnimation.loop(clip) : ModelAnimation.hold(clip)).withTime(seconds);
    }

    @Override public int modelTransitionTicks() { return 2; }
}
