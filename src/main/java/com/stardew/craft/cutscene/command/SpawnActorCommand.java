package com.stardew.craft.cutscene.command;

import com.stardew.craft.cutscene.runtime.EventActorEntity;
import com.stardew.craft.cutscene.runtime.EventPlayerActorEntity;
import com.stardew.craft.cutscene.runtime.EventPlayer;
import com.stardew.craft.cutscene.runtime.CutsceneAnchorRegistry;
import com.stardew.craft.client.renderer.entity.EventPlayerActorRenderer;
import com.stardew.craft.entity.ModEntities;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.entity.Mob;

/**
 * spawn_actor: creates a client-only actor entity at the given position.
 * JSON: { "cmd": "spawn_actor", "actor": "alice", "npc_id": "abigail", "x": 0, "y": 0, "z": 0, "relative": true }
 */
public class SpawnActorCommand implements EventCommand {

    private final String actorTag;
    private final String npcId;
    private final double x, y, z;
    private final boolean relative;
    private final float facing; // yaw
    private final String anchor;
    private final String targetAnchor;

    public SpawnActorCommand(String actorTag, String npcId, double x, double y, double z, boolean relative, float facing) {
        this(actorTag, npcId, x, y, z, relative, facing, null);
    }

    public SpawnActorCommand(String actorTag, String npcId, double x, double y, double z,
                              boolean relative, float facing, String anchor) {
        this(actorTag, npcId, x, y, z, relative, facing, anchor, null);
    }

    public SpawnActorCommand(String actorTag, String npcId, double x, double y, double z,
                              boolean relative, float facing, String anchor, String targetAnchor) {
        this.targetAnchor = targetAnchor;
        this.actorTag = actorTag;
        this.npcId = npcId;
        this.x = x;
        this.y = y;
        this.z = z;
        this.relative = relative;
        this.facing = facing;
        this.anchor = anchor;
    }

    @Override
    public void start(EventPlayer player) {
        spawn(player, player.broadcastFarmer());
    }

    @SuppressWarnings("null")
    void spawn(EventPlayer player, com.stardew.craft.cutscene.network.FarmVisitPayload.Farmer host) {
        Minecraft mc = Minecraft.getInstance();
        ClientLevel level = mc.level;
        if (level == null || mc.player == null) return;

        String resolvedNpcId = "$winter_star_giver".equals(npcId)
            ? com.stardew.craft.client.festival.WinterStarCutsceneContext.giverId()
            : com.stardew.craft.cutscene.runtime.CombatRescueCutsceneContext.resolveNpcId(npcId);

        if ("$leah_ex".equals(npcId)) {
            resolvedNpcId = com.stardew.craft.client.ClientPlayerDataCache.isPlayerMale() ? "kel_male" : "kel_female";
        }
        if ("$wedding_spouse".equals(npcId)) {
            var fiance = com.stardew.craft.client.NpcFriendshipClientCache.fiance();
            if (player.wedding() != null && player.wedding().partner().isPresent()) {
                resolvedNpcId = "player";
                host = player.wedding().partner().get();
            } else if (player.wedding() != null) resolvedNpcId = player.wedding().spouse();
            else if (fiance != null) resolvedNpcId = fiance.npcId();
            else throw new IllegalStateException("Wedding started without an engagement");
        }
        // Choose entity type based on npc_id
        Mob actor;
        if ("player".equals(resolvedNpcId)) {
            EventPlayerActorEntity playerActor = new EventPlayerActorEntity(ModEntities.EVENT_PLAYER_ACTOR.get(), level);
            if (host != null) {
                playerActor.setBroadcastProfile(host.profile());
                playerActor.setOutfit(host.outfit());
                playerActor.setSkinSourcePlayerId(host.profile().getId());
                playerActor.setSlimSkinModel(com.stardew.craft.port.net.minecraft.client.resources.PlayerSkin.account(mc.getSkinManager(), host.profile()).model()
                        == com.stardew.craft.port.net.minecraft.client.resources.PlayerSkin.Model.SLIM);
                var slots = com.stardew.craft.cutscene.network.FarmVisitPayload.Farmer.SLOTS;
                for (int i = 0; i < slots.size(); i++) playerActor.setItemSlot(slots.get(i), host.armor().get(i).copy());
            } else {
                playerActor.setSkinSourcePlayerId(mc.player.getUUID());
                playerActor.setSlimSkinModel(EventPlayerActorRenderer.isSlimSkin(mc.player.getUUID()));
                // Copy equipment from local player
                for (net.minecraft.world.entity.EquipmentSlot slot : net.minecraft.world.entity.EquipmentSlot.values()) {
                    playerActor.setItemSlot(slot, mc.player.getItemBySlot(slot).copy());
                }
            }
            actor = playerActor;
        } else if ("ranch_white_hen".equals(resolvedNpcId) || "ranch_blue_hen".equals(resolvedNpcId)) {
            var hen = new com.stardew.craft.animal.runtime.LivestockEntity(ModEntities.LIVESTOCK_ANIMAL.get(), level);
            hen.setAppearance("ranch_blue_hen".equals(resolvedNpcId)
                    ? com.stardew.craft.animal.runtime.LivestockSpecies.BLUE_CHICKEN
                    : com.stardew.craft.animal.runtime.LivestockSpecies.WHITE_CHICKEN, false);
            actor = hen;
        } else if ("ranch_cow".equals(resolvedNpcId)) {
            actor = new com.stardew.craft.entity.animal.CowEntity(ModEntities.COW.get(), level);
            actor.setNoAi(true);
            var scale = actor.getAttribute(com.stardew.craft.port.PortAttributes.SCALE.get());
            if (scale != null) scale.setBaseValue(1.55);
        } else {
            EventActorEntity npcActor = new EventActorEntity(ModEntities.EVENT_ACTOR.get(), level);
            npcActor.setNpcId(resolvedNpcId);
            actor = npcActor;
        }

        double px, py, pz;
        if (relative) {
            px = mc.player.getX() + x;
            py = mc.player.getY() + y;
            pz = mc.player.getZ() + z;
        } else {
            px = x + com.stardew.craft.cutscene.runtime.CutsceneAnchorRegistry.offsetX(anchor);
            py = y + com.stardew.craft.cutscene.runtime.CutsceneAnchorRegistry.offsetY(anchor);
            pz = z + com.stardew.craft.cutscene.runtime.CutsceneAnchorRegistry.offsetZ(anchor);
        }
        actor.setPos(px, py, pz);
        float facing = CutsceneAnchorRegistry.yawTo(targetAnchor, px, pz, this.facing);
        actor.setYRot(facing);
        actor.yRotO = facing;
        actor.setYHeadRot(facing);
        actor.setYBodyRot(facing);

        // Use a unique negative entity ID to avoid conflicts
        int fakeId = -(actorTag.hashCode() & 0x7FFFFFFF) - 1;
        actor.setId(fakeId);

        level.putNonPlayerEntity(actor.getId(), actor); // PORT(1.20.1): 1.21 ClientLevel#addEntity(entity)
        player.registerActor(actorTag, actor);
    }

    @Override
    public void tick(EventPlayer player) {}

    @Override
    public boolean isComplete() { return true; }
}
