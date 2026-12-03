package com.stardew.craft.gingerisland;

import com.stardew.craft.model.ModelAnimation;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.*;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;

public final class IslandMermaid extends Entity {
    private static final EntityDataAccessor<Integer> STATE = SynchedEntityData.defineId(IslandMermaid.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Long> SINCE = SynchedEntityData.defineId(IslandMermaid.class, EntityDataSerializers.LONG);
    private static final int IDLE=0, DANCE=1, REWARD=2, WAVE=3, REST_DANCE=4, REST_REWARD=5, REST_WAVE=6;
    private static final class Melody {
        int last;
        int index = -1;
        final Map<BlockPos, Long> repeatUntil = new HashMap<>();
    }
    private final Map<ServerPlayer, Melody> melodies = new WeakHashMap<>();
    private UUID danceFor;
    private long danceUntil;
    public IslandMermaid(EntityType<? extends IslandMermaid> type, Level level) {
        super(type,level); setNoGravity(true);
    }
    @Override protected void defineSynchedData(SynchedEntityData.Builder data) { data.define(STATE,IDLE); data.define(SINCE,0L); }
    @Override protected void readAdditionalSaveData(CompoundTag data) {}
    @Override protected void addAdditionalSaveData(CompoundTag data) {}
    private void enter(int state) {
        if (entityData.get(STATE)!=state) {
            entityData.set(STATE,state); entityData.set(SINCE,level().getGameTime());
        }
    }
    boolean note(ServerPlayer player, BlockPos flute, int pitch, int repeatDelay) {
        // The original song index is local to the listener. Only the reward belongs to the whole farm.
        var melody = melodies.computeIfAbsent(player, ignored -> new Melody());
        long now = level().getGameTime();
        if (melody.repeatUntil.getOrDefault(flute, 0L) > now) return false;
        melody.repeatUntil.values().removeIf(until -> until <= now);
        melody.repeatUntil.put(flute, now + repeatDelay);
        if (melody.index < 0) { melody.last = pitch; melody.index = 0; }
        int delta = pitch - melody.last;
        melody.last = pitch;
        if (delta == 9) melody.index = 1;
        else if (melody.index == 1 && delta == -2 || melody.index == 2 && delta == -4) melody.index++;
        else if (melody.index == 3 && delta == 2) {
            melody.index = 0;
            danceUntil = 0;
            danceFor = null;
            enter(REWARD);
            return true;
        } else {
            if (melody.index > 0) {
                melody.index = -1;
                if (player.getUUID().equals(danceFor) && entityData.get(STATE) == DANCE) {
                    danceUntil = 0;
                    danceFor = null;
                    enter(REST_DANCE);
                }
            }
            return false;
        }
        if (entityData.get(STATE) != REWARD) {
            danceFor = player.getUUID();
            danceUntil = now + 100;
            enter(DANCE);
        }
        return false;
    }
    void rest(boolean wave) {
        int state=entityData.get(STATE);
        long age=level().getGameTime()-entityData.get(SINCE);
        if (state==REWARD && age<50 || state==DANCE && level().getGameTime()<danceUntil) return;
        if (state==REWARD || state==DANCE || state==WAVE && !wave) {
            enter(state==REWARD ? REST_REWARD : state==DANCE ? REST_DANCE : REST_WAVE);return;
        }
        if (state>=REST_DANCE && age<13) return;
        enter(wave ? WAVE : IDLE);
    }
    public ModelAnimation animation(float partial) {
        double age=(level().getGameTime()-entityData.get(SINCE)+partial)/20;
        int state=entityData.get(STATE);
        if (state==IDLE) return ModelAnimation.loop("source_idle");
        String name=switch(state){case DANCE,REST_DANCE -> "dance"; case REWARD,REST_REWARD -> "reward"; default -> "wave";};
        if (state>=REST_DANCE) return ModelAnimation.hold(name+"_exit").withTime(age);
        if (age<.75) return ModelAnimation.play(name+"_enter").withTime(age);
        return (state==REWARD ? ModelAnimation.hold("source_reward") : ModelAnimation.loop("source_"+name)).withTime(age-.75);
    }
}
