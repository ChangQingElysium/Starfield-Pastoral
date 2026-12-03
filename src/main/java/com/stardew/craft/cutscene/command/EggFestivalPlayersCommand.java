package com.stardew.craft.cutscene.command;

import com.stardew.craft.cutscene.runtime.EventPlayer;
import com.stardew.craft.cutscene.runtime.EventPlayerActorEntity;
import com.stardew.craft.client.renderer.entity.EventPlayerActorRenderer;
import com.stardew.craft.entity.ModEntities;
import com.stardew.craft.festival.EggFestivalLayout;
import com.stardew.craft.festival.client.EggFestivalCutsceneClientState;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.Vec3;

import java.util.List;
import java.util.UUID;

public class EggFestivalPlayersCommand implements EventCommand {
    private static final String ACTION_SPAWN_LINEUP = "spawn_lineup";
    private static final String ACTION_AWARD_WALK = "award_walk";
    private static final String ACTION_NPC_WIN_REACT = "npc_win_react";
    private static final String ACTION_NPC_WIN_READY_PRIZE = "npc_win_ready_prize";
    private static final String ACTION_NPC_WIN_RETURN = "npc_win_return";
    private static final float NORTH_YAW = 180.0F;
    private static final float SOUTH_YAW = 0.0F;
    private static final float WEST_YAW = 90.0F;

    private final String action;
    private final int totalTicks;
    private MoveActorCommand walk;
    private Mob walker;
    private float finalYaw;
    private boolean done;

    public EggFestivalPlayersCommand(String action, int ticks) {
        this.action = action == null || action.isBlank() ? ACTION_SPAWN_LINEUP : action;
        this.totalTicks = Math.max(1, ticks);
    }

    @Override
    public void start(EventPlayer player) {
        walk = null;
        walker = null;
        done = false;
        if (ACTION_AWARD_WALK.equals(action)) {
            boolean won = EggFestivalCutsceneClientState.playerWon();
            startWalk(player, won ? "lewis" : "abigail", won ? 1 : -1, won ? SOUTH_YAW : NORTH_YAW);
            return;
        }
        if (ACTION_NPC_WIN_REACT.equals(action)) {
            reactToNpcWin(player);
            done = true;
            return;
        }
        if (ACTION_NPC_WIN_READY_PRIZE.equals(action)) {
            readyNpcPrize(player);
            done = true;
            return;
        }
        if (ACTION_NPC_WIN_RETURN.equals(action)) {
            boolean won = EggFestivalCutsceneClientState.playerWon();
            startWalk(player, won ? "lewis" : "abigail", won ? -1 : 2, NORTH_YAW);
            return;
        }
        if ("children_turn".equals(action)) {
            boolean even = EggFestivalCutsceneClientState.evenYear();
            face(player.getActor("vincent"), even ? -90 : 90);
            face(player.getActor("jas"), even ? 90 : -90);
        } else if ("camera".equals(action)) {
            boolean even = EggFestivalCutsceneClientState.evenYear();
            new CameraCommand(even ? 4.5 : 2.5, 70, even ? 16.5 : 14.5, 180, 37, false, 0).start(player);
        } else if ("npc_prize_step".equals(action)) {
            if (EggFestivalCutsceneClientState.playerWon()) done = true;
            else startWalk(player, "abigail", -1, NORTH_YAW);
            return;
        } else {
            spawnLineupActors(player);
        }
        done = true;
    }

    @Override
    public void tick(EventPlayer player) {
        if (done || walk == null) return;
        walk.tick(player);
        if (walk.isComplete()) {
            face(walker, finalYaw);
            done = true;
        }
    }

    @Override
    public void onSkip(EventPlayer player) {
        if (walk != null) walk.onSkip(player);
        done = true;
    }

    @Override
    public boolean isComplete() {
        return done;
    }

    private void spawnLineupActors(EventPlayer player) {
        Minecraft mc = Minecraft.getInstance();
        ClientLevel level = mc.level;
        var localPlayer = mc.player;
        if (level == null || localPlayer == null) {
            return;
        }
        boolean even = EggFestivalCutsceneClientState.evenYear();
        for (String id : List.of("lewis", "abigail", "maru", "jas", "vincent", "sam", "leo")) {
            if ("leo".equals(id) && !EggFestivalCutsceneClientState.leoAttends()) continue;
            var slot = EggFestivalLayout.actor(even, id);
            var pos = slot.position();
            new HideNpcCommand(id).start(player);
            new SpawnActorCommand(id, id, pos.x, pos.y, pos.z, false, slot.yaw()).start(player);
        }
        int count = Math.min(EggFestivalCutsceneClientState.participantCount(), 24);
        for (int index = 0; index < count; index++) {
            EventPlayerActorEntity actor = new EventPlayerActorEntity(ModEntities.EVENT_PLAYER_ACTOR.get(), level);
            UUID participantId = EggFestivalCutsceneClientState.participantId(index);
            AbstractClientPlayer sourcePlayer = findClientPlayer(level, participantId, localPlayer);
            actor.setSkinSourcePlayerId(participantId == null ? sourcePlayer.getUUID() : participantId);
            actor.setSlimSkinModel(EventPlayerActorRenderer.isSlimSkin(actor.getSkinSourcePlayerId()));
            for (EquipmentSlot slot : EquipmentSlot.values()) {
                actor.setItemSlot(slot, sourcePlayer.getItemBySlot(slot).copy());
            }
            var lineup = EggFestivalLayout.player(even, "spawn_award".equals(action), index);
            Vec3 position = lineup.position();
            actor.setPos(position.x, position.y, position.z);
            actor.setYRot(lineup.yaw());
            actor.setYHeadRot(lineup.yaw());
            actor.setYBodyRot(lineup.yaw());
            actor.setId(-((actorTag(index).hashCode() & 0x7FFFFFFF) + 2000));
            level.putNonPlayerEntity(actor.getId(), actor); // PORT(1.20.1): 1.21 ClientLevel#addEntity(entity)
            player.registerActor(actorTag(index), actor);
        }
    }

    private void startWalk(EventPlayer player, String id, int dz, float yaw) {
        walker = player.getActor(id);
        if (walker == null) {
            done = true;
            return;
        }
        finalYaw = yaw;
        walk = new MoveActorCommand(id, 0, 0, dz, totalTicks, true);
        walk.start(player);
    }

    private void reactToNpcWin(EventPlayer player) {
        if (EggFestivalCutsceneClientState.playerWon()) {
            return;
        }
        Mob abigail = player.getActor("abigail");
        if (abigail != null) {
            Vec3 motion = abigail.getDeltaMovement();
            abigail.setDeltaMovement(motion.x, 0.5D, motion.z);
            abigail.hasImpulse = true;
        }
        face(player.getActor("vincent"), WEST_YAW);
    }

    private void readyNpcPrize(EventPlayer player) {
        if (!EggFestivalCutsceneClientState.playerWon()) {
            face(player.getActor("vincent"), NORTH_YAW);
        }
    }

    private static AbstractClientPlayer findClientPlayer(ClientLevel level, UUID playerId, AbstractClientPlayer fallback) {
        if (playerId == null) {
            return fallback;
        }
        for (AbstractClientPlayer player : level.players()) {
            if (player.getUUID().equals(playerId)) {
                return player;
            }
        }
        return fallback;
    }

    private static void face(Mob actor, float yaw) {
        if (actor == null) {
            return;
        }
        actor.setYRot(yaw);
        actor.setYHeadRot(yaw);
        actor.setYBodyRot(yaw);
    }

    private static String actorTag(int index) {
        return "festival_player_" + index;
    }
}
