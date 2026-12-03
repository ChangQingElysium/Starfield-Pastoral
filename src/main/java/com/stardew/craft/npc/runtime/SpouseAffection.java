package com.stardew.craft.npc.runtime;

import com.stardew.craft.entity.npc.StardewNpcEntity;
import com.stardew.craft.farm.FarmhouseBedLocations;
import com.stardew.craft.farm.SpouseResidence;
import com.stardew.craft.network.payload.EmoteBroadcastPayload;
import com.stardew.craft.player.PlayerDataEventHandler;
import com.stardew.craft.player.PlayerDataManager;
import com.stardew.craft.sound.ModSounds;
import com.stardew.craft.time.StardewTimeManager;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import com.stardew.craft.port.net.neoforged.neoforge.network.PacketDistributor;

final class SpouseAffection {
    private SpouseAffection() {}

    static void newDay(ServerLevel level, int day) {
        var data = NpcFriendshipDataManager.get(level);
        for (var npc : com.stardew.craft.npc.data.NpcDataRegistry.dialogues().keySet()) {
            var owner = data.spouseOwner(npc);
            if (owner != null) captureBed(level,data.get(owner,npc),day,SpouseResidence.of(level,npc));
        }
    }

    static void captureBed(ServerLevel level, NpcFriendshipDataManager.FriendshipState state,
                           int day, SpouseResidence home) {
        if (state.hasBedRecord(day) || state.isRoommate() || home == null) return;
        var presence = FarmhouseBedLocations.forDoubleBeds(level).residentDoubleBed(level,home);
        if (presence == FarmhouseBedLocations.BedPresence.UNKNOWN) return;
        state.recordBed(day,presence == FarmhouseBedLocations.BedPresence.PRESENT);
        NpcFriendshipDataManager.get(level).setDirty();
    }

    static boolean interact(ServerPlayer farmer, StardewNpcEntity npc, String name,
                            NpcFriendshipDataManager.FriendshipState state, int day) {
        if (!state.isMarried() || !farmer.getMainHandItem().isEmpty() || !FarmerKiss.ready(farmer)
                || npc.isWalking() || npc.isNativeActivityMovementLocked() || !npc.getStagedAnimation().isEmpty()) return false;
        int minutes = StardewTimeManager.get().getCurrentTime();
        double dx = npc.getX() - farmer.getX(), dz = npc.getZ() - farmer.getZ();
        if (minutes < 360 || minutes >= 1320 || !FarmerKiss.withinReach(dx,npc.getY()-farmer.getY(),dz)) return false;
        var level = farmer.serverLevel();
        captureBed(level,state,day,SpouseResidence.of(level,name));
        float yaw = (float)Math.toDegrees(Math.atan2(-dx,dz));
        FarmerKiss.face(farmer,yaw);
        if (state.points() < 2500 || !state.sleptInBed()) {
            float away = npc.getRandom().nextBoolean() ? 0 : 180;
            npc.setYRot(away); npc.setYBodyRot(away); npc.setYHeadRot(away);
            emote(npc,12);
            return true;
        }
        float facing = yaw + 180;
        npc.setYRot(facing); npc.setYBodyRot(facing); npc.setYHeadRot(facing);
        PacketDistributor.sendToPlayersTrackingEntity(npc,new FarmerKiss(npc.getId(),facing));
        if (state.kissed(day)) {
            if (npc.getRandom().nextDouble() < .1) emote(npc,20);
        } else {
            state.recordKiss(day);
            state.addPoints(10,NpcInteractionService.getMaxFriendshipPointsFor(name,state));
            NpcFriendshipDataManager.get(level).setDirty();
            var data = PlayerDataManager.getPlayerData(farmer);
            data.cureExhaustion();
            PlayerDataEventHandler.syncPlayerData(farmer,data);
            if (state.isRoommate()) emote(npc,32);
            else level.sendParticles(ParticleTypes.HEART,npc.getX(),npc.getEyeY()+.3,npc.getZ(),1,0,0,0,.01);
            level.playSound(null,npc.blockPosition(),ModSounds.DWOP.get(),SoundSource.NEUTRAL,1,1);
        }
        return true;
    }

    private static void emote(StardewNpcEntity npc, int frame) {
        PacketDistributor.sendToPlayersTrackingEntity(npc,new EmoteBroadcastPayload(npc.getId(),frame));
    }
}
