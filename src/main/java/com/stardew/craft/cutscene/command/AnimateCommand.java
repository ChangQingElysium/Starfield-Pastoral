package com.stardew.craft.cutscene.command;

import com.stardew.craft.cutscene.runtime.EventActorEntity;
import com.stardew.craft.cutscene.runtime.EventPlayer;
import com.stardew.craft.cutscene.runtime.EventPlayerActorEntity;
import net.minecraft.world.entity.Mob;

/**
 * animate: play an animation on the actor's current NPC model.
 * JSON: { "cmd": "animate", "actor": "alice", "anim": "laugh", "loop": false }
 */
public class AnimateCommand implements EventCommand {

    private final String actorTag;
    private final String animName;
    private final boolean loop;

    private final double cycleSeconds;
    private final double blendSeconds;
    private final double holdAtSeconds;

    public AnimateCommand(String actorTag, String animName, boolean loop) {
        this(actorTag, animName, loop, 0);
    }

    public AnimateCommand(String actorTag, String animName, boolean loop, double cycleSeconds) {
        this(actorTag, animName, loop, cycleSeconds, -1);
    }

    public AnimateCommand(String actorTag, String animName, boolean loop, double cycleSeconds, double holdAtSeconds) {
        this(actorTag, animName, loop, cycleSeconds, holdAtSeconds, 0);
    }

    public AnimateCommand(String actorTag, String animName, boolean loop, double cycleSeconds, double holdAtSeconds, double blendSeconds) {
        this.blendSeconds = Math.max(0, blendSeconds);
        this.holdAtSeconds = holdAtSeconds;
        this.cycleSeconds = cycleSeconds;
        this.actorTag = actorTag;
        this.animName = animName;
        this.loop = loop;
    }

    @Override
    public void start(EventPlayer player) {
        Mob actor = player.getActor(actorTag);
        if (actor instanceof com.stardew.craft.entity.monster.MineRockGolemEntity golem) {
            golem.presentSceneAction(animName);
            return;
        }
        if (actor instanceof com.stardew.craft.animal.runtime.LivestockEntity hen) {
            hen.scenePeck("peck".equals(animName), loop);
        } else if (actor instanceof EventActorEntity npcActor) {
            npcActor.setCustomAnimation(animName, loop);
            npcActor.presentationCycleSeconds = cycleSeconds;
            npcActor.holdAtSeconds = holdAtSeconds;
            npcActor.animationBlendSeconds = blendSeconds;
            npcActor.presentationStart = player.presentationTick();
        } else if (actor instanceof EventPlayerActorEntity playerActor) {
            var prototypePose = switch (animName) {
                case "lab_ladder" -> EventPlayerActorEntity.DevicePose.LADDER;
                case "lab_skyward" -> EventPlayerActorEntity.DevicePose.SKYWARD;
                case "lab_kiss" -> EventPlayerActorEntity.DevicePose.KISS;
                case "knock" -> EventPlayerActorEntity.DevicePose.KNOCK;
                case "device_contact" -> EventPlayerActorEntity.DevicePose.CONTACT;
                case "device_shock" -> EventPlayerActorEntity.DevicePose.SHOCK;
                case "device_burn" -> EventPlayerActorEntity.DevicePose.BURN;
                case "device_healed" -> EventPlayerActorEntity.DevicePose.HEALED;
                default -> null;
            };
            if (player.wedding() != null && "spouse".equals(actorTag) && animName.startsWith("wedding_")) {
                playerActor.setLeaning("wedding_kiss".equals(animName));
                return;
            }
            if ("water_tread".equals(animName) || "water_kiss".equals(animName)) {
                playerActor.startBathing("water_kiss".equals(animName));
                return;
            }
            playerActor.paintingAtEasel = "lesson_paint".equals(animName);
            if ("lesson_show".equals(animName)) playerActor.setHoldingItemAboveHead(true);
            if (prototypePose != null) {
                playerActor.setDevicePose(prototypePose);
            } else if ("pour_water".equals(animName)) {
                playerActor.startWatering();
            } else if ("receive_pier_can".equals(animName)) {
                playerActor.receivePierCan();
            } else if ("picnic_strike".equals(animName)) {
                playerActor.swing(net.minecraft.world.InteractionHand.MAIN_HAND);
            } else if ("under_quilt".equals(animName) || "leave_bed".equals(animName)) {
                playerActor.setUnderQuilt("under_quilt".equals(animName));
            } else if ("telescope_look".equals(animName) || "telescope_rise".equals(animName)) {
                playerActor.lookThroughTelescope("telescope_look".equals(animName));
            } else if ("lean_in".equals(animName) || "settle_back".equals(animName)) {
                playerActor.setLeaning("lean_in".equals(animName));
            } else if ("hospital_bed".equals(animName)) {
                playerActor.lieInHospitalBed();
            } else if ("hospital_get_up".equals(animName)) {
                playerActor.getUpFromHospitalBed();
            } else if ("collapsed".equals(animName)) {
                playerActor.setCollapsed(true);
            } else if ("spring_onion_grin".equals(animName) || "grin".equals(animName)) {
                playerActor.startGrin(cycleSeconds);
            } else if ("harp_hold".equals(animName) || "harp_play".equals(animName)) {
                playerActor.setRainHarp("harp_play".equals(animName));
            } else if ("board_reach".equals(animName) || "touch_counter".equals(animName)) {
                playerActor.touchSpiritBoard();
            } else if ("sit_in_chair".equals(animName)) {
                playerActor.sitInDiningChair();
            } else if ("sit_on_sand".equals(animName)) {
                playerActor.settleOnSand();
            } else if ("rise_from_sand".equals(animName)) {
                playerActor.riseFromSand();
            } else if ("tasting_reaction".equals(animName)) {
                playerActor.setTastingReaction(true);
            } else if ("floor_pickup".equals(animName)) {
                playerActor.pickUpFromFloor();
            } else if ("reach_shelf".equals(animName)) {
                playerActor.reachShelf();
            } else if ("place_item_at_feet".equals(animName)) {
                playerActor.placeItemAtFeet();
            } else if ("enter_low_doorway".equals(animName)) {
                playerActor.releaseStartle();
                playerActor.enterLowDoorway();
            } else if ("learn_recipe".equals(animName)) {
                playerActor.setRecipePose(true);
            } else if ("scratch_head".equals(animName)) {
                playerActor.scratchHead();
            } else if ("startled".equals(animName)) {
                playerActor.startle();
            } else if ("idle".equals(animName)) {
                playerActor.setDevicePose(EventPlayerActorEntity.DevicePose.NONE);
                playerActor.setRecipePose(false);
                playerActor.releaseSpiritBoard();
                playerActor.stopGrin();
                playerActor.setTastingReaction(false);
                playerActor.finishPlacingItem();
                playerActor.releaseStartle();
                playerActor.setCollapsed(false);
            }
        }
    }

    @Override
    public void tick(EventPlayer player) {}

    @Override
    public boolean isComplete() { return true; }
}
