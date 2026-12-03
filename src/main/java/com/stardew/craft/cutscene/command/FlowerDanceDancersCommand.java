package com.stardew.craft.cutscene.command;

import com.stardew.craft.client.renderer.entity.EventPlayerActorRenderer;
import com.stardew.craft.client.npcnative.NativeNpcAssets;
import com.stardew.craft.cutscene.runtime.EventActorEntity;
import com.stardew.craft.cutscene.runtime.EventPlayer;
import com.stardew.craft.cutscene.runtime.EventPlayerActorEntity;
import com.stardew.craft.entity.ModEntities;
import com.stardew.craft.festival.client.FlowerDanceCutsceneClientState;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

public class FlowerDanceDancersCommand implements EventCommand {
    private static final String ACTION_SPAWN = "spawn";
    private static final String ACTION_DANCE = "dance";
    private static final float EAST_YAW = -90.0F;
    private static final float WEST_YAW = 90.0F;
    private static final float SOUTH_YAW = 0.0F;
    private static final float NORTH_YAW = 180.0F;
    private static final double Y = 60.0D;
    // The existing dance floor's first Girls tile corresponds to source tile (9,24).
    private static Vec3 fromSource(double tileX, double tileZ) {
        return new Vec3(-240.5D + tileX - 9, Y, 114.5D + tileZ - 24);
    }

    private static Vec3 dancerPosition(int column, int count, boolean maleSide) {
        float spacing = Math.max(1F, 10F / Math.max(1, count - 1));
        return fromSource(9 + Math.rint(column * spacing), maleSide ? 27 : 24);
    }

    private final String action;
    private final int totalTicks;
    private final List<DanceActor> danceActors = new ArrayList<>();
    private int ticksElapsed;
    private boolean done;

    public FlowerDanceDancersCommand(String action, int ticks) {
        this.action = action == null || action.isBlank() ? ACTION_SPAWN : action;
        this.totalTicks = Math.max(1, ticks);
    }

    @Override
    public void start(EventPlayer player) {
        danceActors.clear();
        ticksElapsed = 0;
        done = false;
        if (ACTION_DANCE.equals(action)) {
            DanceCamera.lastShot = -1;
            collectDanceActors(player);
            for (DanceActor dancer : danceActors) {
                if (dancer.actor() instanceof EventActorEntity npc && npc.wearsFlowerDanceOutfit()) {
                    npc.setCustomAnimation("flower_dance", false);
                    npc.presentationStart = player.presentationTick();
                } else if (dancer.actor() instanceof EventPlayerActorEntity avatar && avatar.flowerDanceSide() != null) {
                    avatar.startFlowerDance(player.presentationTick());
                }
            }
            return;
        }
        spawnScene(player);
        done = true;
    }

    @Override
    public void tick(EventPlayer player) {
        if (done) {
            return;
        }
        ticksElapsed++;
        if (ACTION_DANCE.equals(action)) {
            DanceCamera.drive(ticksElapsed / 20.0D, heroIndex(), FlowerDanceCutsceneClientState.pairs().size());
        }
        double beat = Math.sin((ticksElapsed / 12.0D) * Math.PI);
        double side = Math.sin((ticksElapsed / 24.0D) * Math.PI) * 0.18D;
        double bob = Math.max(0.0D, beat) * 0.08D;
        boolean walking = ticksElapsed % 24 < 18;
        for (DanceActor dancer : danceActors) {
            if (dancer.actor() instanceof EventActorEntity npc && npc.wearsFlowerDanceOutfit()) {
                continue;
            }
            if (dancer.actor() instanceof EventPlayerActorEntity avatar && avatar.flowerDanceSide() != null) {
                continue;
            }
            double signedSide = dancer.maleSide() ? -side : side;
            dancer.actor().setPos(dancer.base().x + signedSide, dancer.base().y + bob, dancer.base().z);
            float yaw = dancer.maleSide() ? NORTH_YAW : SOUTH_YAW;
            if (ticksElapsed % 96 >= 72) {
                yaw = dancer.maleSide() ? WEST_YAW : EAST_YAW;
            }
            setYaw(dancer.actor(), yaw);
            setWalking(dancer.actor(), walking);
        }
        if (ticksElapsed >= totalTicks) {
            for (DanceActor dancer : danceActors) {
                dancer.actor().setPos(dancer.base());
                setYaw(dancer.actor(), dancer.maleSide() ? NORTH_YAW : SOUTH_YAW);
                setWalking(dancer.actor(), false);
            }
            done = true;
        }
    }

    @Override
    public boolean isComplete() {
        return done;
    }

    private void spawnScene(EventPlayer player) {
        Minecraft mc = Minecraft.getInstance();
        ClientLevel level = mc.level;
        if (level == null || mc.player == null) {
            return;
        }
        int pairCount = FlowerDanceCutsceneClientState.pairs().size();
        for (int index = 0; index < pairCount; index++) {
            FlowerDanceCutsceneClientState.DancePair pair = FlowerDanceCutsceneClientState.pairs().get(index);
            Vec3 femalePosition = dancerPosition(index, pairCount, false);
            Vec3 malePosition = dancerPosition(index, pairCount, true);
            spawnPartner(player, level, pair.femaleSide(), tag(index, false), femalePosition, SOUTH_YAW);
            spawnPartner(player, level, pair.maleSide(), tag(index, true), malePosition, NORTH_YAW);
            dressDancer(player.getActor(tag(index, false)), EventPlayerActorEntity.FlowerDanceSide.SOUTH);
            dressDancer(player.getActor(tag(index, true)), EventPlayerActorEntity.FlowerDanceSide.NORTH);
        }
        var audience = FlowerDanceCutsceneClientState.spectators();
        for (int index = 0; index < audience.size(); index++) {
            var seat = audience.get(index);
            float yaw = net.minecraft.core.Direction.from2DDataValue((seat.facing() + 2) % 4).toYRot();
            spawnPartner(player, level, seat.actor(), "flower_dance_spectator_" + index,
                fromSource(seat.tileX(), seat.tileZ()), yaw);
        }
    }

    private static void dressDancer(Mob actor, EventPlayerActorEntity.FlowerDanceSide side) {
        if (actor instanceof EventActorEntity npc) {
            String id = NativeNpcAssets.renderId(npc.getNpcId());
            var formal = NativeNpcAssets.model(id + "_flower_dance");
            if (formal != null && formal.clips().containsKey("animation." + id + ".flower_dance")) {
                npc.wearFlowerDanceOutfit();
            }
        } else if (actor instanceof EventPlayerActorEntity avatar
                && NativeNpcAssets.model(side.modelId(avatar.isSlimSkinModel())) != null) {
            avatar.wearFlowerDanceOutfit(side);
        }
    }

    private void collectDanceActors(EventPlayer player) {
        int pairCount = FlowerDanceCutsceneClientState.pairs().size();
        for (int index = 0; index < pairCount; index++) {
            Mob female = player.getActor(tag(index, false));
            Mob male = player.getActor(tag(index, true));
            if (female != null) {
                danceActors.add(new DanceActor(female, dancerPosition(index, pairCount, false), false));
            }
            if (male != null) {
                danceActors.add(new DanceActor(male, dancerPosition(index, pairCount, true), true));
            }
        }
    }

    private void spawnPartner(EventPlayer player, ClientLevel level, FlowerDanceCutsceneClientState.Partner partner,
                              String actorTag, Vec3 position, float yaw) {
        if (partner == null) {
            return;
        }
        if (partner.kind() == FlowerDanceCutsceneClientState.Partner.Kind.PLAYER) {
            spawnPlayer(player, level, partner.playerId(), actorTag, position, yaw);
        } else {
            spawnNpc(player, level, partner.npcId(), actorTag, position, yaw);
        }
    }

    private void spawnNpc(EventPlayer player, ClientLevel level, String npcId, String actorTag, Vec3 position, float yaw) {
        if (npcId == null || npcId.isBlank()) {
            return;
        }
        EventActorEntity actor = new EventActorEntity(ModEntities.EVENT_ACTOR.get(), level);
        actor.setNpcId(npcId);
        actor.setPos(position);
        setYaw(actor, yaw);
        actor.setId(-((actorTag.hashCode() & 0x7FFFFFFF) + 3000));
        level.putNonPlayerEntity(actor.getId(), actor); // PORT(1.20.1): 1.21 ClientLevel#addEntity(entity)
        player.registerActor(actorTag, actor);
    }

    private void spawnPlayer(EventPlayer player, ClientLevel level, UUID playerId, String actorTag, Vec3 position, float yaw) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) {
            return;
        }
        AbstractClientPlayer sourcePlayer = findClientPlayer(level, playerId, mc.player);
        EventPlayerActorEntity actor = new EventPlayerActorEntity(ModEntities.EVENT_PLAYER_ACTOR.get(), level);
        actor.setSkinSourcePlayerId(playerId == null ? mc.player.getUUID() : playerId);
        actor.setSlimSkinModel(EventPlayerActorRenderer.isSlimSkin(actor.getSkinSourcePlayerId()));
        if (sourcePlayer != null) {
            for (EquipmentSlot slot : EquipmentSlot.values()) actor.setItemSlot(slot, sourcePlayer.getItemBySlot(slot).copy());
        }
        actor.setPos(position);
        setYaw(actor, yaw);
        actor.setId(-((actorTag.hashCode() & 0x7FFFFFFF) + 4000));
        level.putNonPlayerEntity(actor.getId(), actor); // PORT(1.20.1): 1.21 ClientLevel#addEntity(entity)
        player.registerActor(actorTag, actor);
    }

    private static AbstractClientPlayer findClientPlayer(ClientLevel level, UUID playerId, AbstractClientPlayer fallback) {
        if (playerId == null) {
            return fallback;
        }
        for (AbstractClientPlayer candidate : level.players()) {
            if (playerId.equals(candidate.getUUID())) {
                return candidate;
            }
        }
        return null;
    }

    private static void setYaw(Mob actor, float yaw) {
        actor.setYRot(yaw);
        actor.setYHeadRot(yaw);
        actor.setYBodyRot(yaw);
    }

    private static void setWalking(Mob actor, boolean walking) {
        if (actor instanceof EventPlayerActorEntity playerActor) {
            playerActor.setWalking(walking);
        } else if (actor instanceof EventActorEntity npcActor) {
            npcActor.setWalking(walking);
        }
    }

    private static String tag(int pairIndex, boolean maleSide) {
        return "flower_dance_pair_" + pairIndex + (maleSide ? "_male" : "_female");
    }

    private record DanceActor(Mob actor, Vec3 base, boolean maleSide) {
    }

    /** The pair the camera dwells on: a farmer's pair (the innermost one), otherwise the middle pair. */
    private static int heroIndex() {
        var pairs = FlowerDanceCutsceneClientState.pairs();
        Minecraft mc = Minecraft.getInstance();
        UUID self = mc.player == null ? null : mc.player.getUUID();
        int any = -1;
        for (int i = 0; i < pairs.size(); i++) {
            for (var partner : new FlowerDanceCutsceneClientState.Partner[]{pairs.get(i).femaleSide(), pairs.get(i).maleSide()}) {
                if (partner == null || partner.kind() != FlowerDanceCutsceneClientState.Partner.Kind.PLAYER) continue;
                if (self != null && self.equals(partner.playerId())) return i;
                if (any < 0) any = i;
            }
        }
        return any >= 0 ? any : Math.max(0, pairs.size() / 2 - (pairs.size() % 2 == 0 ? 1 : 0));
    }

    /**
     * Shot list for the dance, timed to the choreography (beat 0.6 s; parts at 9.6 s, 18.9 s, 26.5 s).
     * Each shot moves the lens along an eased path and keeps a subject framed; shots change by cuts,
     * except the first, which eases in from the opening wide shot. Lens positions are eye positions.
     */
    static final class DanceCamera {
        private static final double FLOOR = Y, CHEST = Y + 1.15;
        private static final double GIRL_Z = fromSource(9, 24).z, BOY_Z = fromSource(9, 27).z;
        private static int lastShot = -1;

        private DanceCamera() {}

        private static double ease(double u) {
            u = Math.max(0, Math.min(1, u));
            return u * u * (3 - 2 * u);
        }

        private static Vec3 lerp(Vec3 a, Vec3 b, double u) {
            return a.add(b.subtract(a).scale(u));
        }

        /** The boys close in on the girls during the second part (in the clip's root motion). */
        private static double boysAdvance(double t) {
            return ease((t - 9.7D) / 2.2D) * (62.0D / 64.0D);
        }

        static void drive(double t, int hero, int pairCount) {
            int count = Math.max(1, pairCount);
            double west = dancerPosition(0, count, false).x, east = dancerPosition(count - 1, count, false).x;
            double cx = (west + east) / 2, hx = dancerPosition(Math.min(hero, count - 1), count, false).x;
            // half the gap between two columns of dancers: a lens placed there passes between them, never through one
            double gap = count > 1 ? (dancerPosition(1, count, false).x - west) / 2 : 1.0;
            double boyZ = BOY_Z - boysAdvance(t);
            Vec3 centre = new Vec3(cx, CHEST - 0.2, (GIRL_Z + BOY_Z) / 2);
            Vec3 girl = new Vec3(hx, CHEST + 0.1, GIRL_Z), boy = new Vec3(hx, CHEST, boyZ);
            Vec3 pair = girl.add(boy).scale(0.5);
            Vec3 eye, look;
            int shot;
            if (t < 4.8) {                       // 1: the wide opening shot sinks and pushes in over the boys' shoulders
                shot = 0; double u = ease(t / 4.8);
                eye = lerp(new Vec3(cx, FLOOR + 6.9, 126.75), new Vec3(cx, FLOOR + 4.2, BOY_Z + 5.5), u);
                look = centre;
            } else if (t < 9.6) {                // 2: a dolly from the west end along both rows: the sways, the curtsy and the bow in profile
                shot = 1; double u = ease((t - 4.8) / 4.8);
                eye = lerp(new Vec3(west - 5.5, FLOOR + 2.2, centre.z), new Vec3(west - 2.8, FLOOR + 1.9, centre.z + 0.6), u);
                look = lerp(new Vec3(cx - 2, CHEST, centre.z), new Vec3(cx + 1, CHEST - 0.2, centre.z), u);
            } else if (t < 12.6) {               // 3: over his shoulder as he walks in, she twirls ahead of him
                shot = 2;
                eye = new Vec3(hx + 0.9, FLOOR + 2.3, boyZ + 2.6);
                look = girl;
            } else if (t < 15.6) {               // 4: a slow orbit round the pair from the east: claps and the swaying hands
                shot = 3; double a = Math.toRadians(-24 + 50 * ease((t - 12.6) / 3.0));
                eye = pair.add(Math.cos(a) * 4.2, 0.9, Math.sin(a) * 4.2);
                look = pair;
            } else if (t < 18.9) {               // 5: straight down on the floor while she twirls back; the view turns and sinks
                shot = 4; double u = ease((t - 15.6) / 3.3);
                setOrMove(shot, cx + 0.01, FLOOR + 12 - 2.5 * u, centre.z + 0.01, (float) (200 - 40 * u), 88.0F);
                return;
            } else if (t < 23.7) {               // 6: a low glide along the line from east to west, over the boys toward the girls
                shot = 5; double u = ease((t - 18.9) / 4.8);
                eye = lerp(new Vec3(east + 3.5, FLOOR + 3.4, BOY_Z + 4.0), new Vec3(west - 3.5, FLOOR + 3.4, BOY_Z + 4.0), u);
                look = new Vec3(eye.x * 0.55 + cx * 0.45, CHEST + 0.2, GIRL_Z);
            } else if (t < 26.6) {               // 7: close on her from the front side: the last twirl and the curtsy, his bow beside
                shot = 6; double u = ease((t - 23.7) / 2.9);
                eye = lerp(new Vec3(hx + gap, FLOOR + 2.3, GIRL_Z + 1.4), new Vec3(hx + gap, FLOOR + 1.9, GIRL_Z + 1.0), u);
                look = lerp(girl, pair, u * 0.3);
            } else {                             // 8: up and back to the whole floor, holding the final bows
                shot = 7; double u = ease((t - 26.6) / 2.6);
                eye = lerp(new Vec3(hx + gap, FLOOR + 1.9, GIRL_Z + 1.0), new Vec3(cx, FLOOR + 7.5, 127.5), u);
                look = lerp(pair, centre, u);
            }
            Vec3 d = look.subtract(eye);
            float yaw = (float) (Math.toDegrees(Math.atan2(d.z, d.x)) - 90.0D);
            float pitch = (float) -Math.toDegrees(Math.atan2(d.y, Math.sqrt(d.x * d.x + d.z * d.z)));
            setOrMove(shot, eye.x, eye.y, eye.z, yaw, pitch);
        }

        /** A new shot cuts; within a shot the lens is led one tick at a time so frames interpolate smoothly. */
        private static void setOrMove(int shot, double x, double y, double z, float yaw, float pitch) {
            if (shot != lastShot && shot != 0) {
                com.stardew.craft.cutscene.runtime.EventCameraController.setPosition(x, y, z, yaw, pitch);
            } else {
                com.stardew.craft.cutscene.runtime.EventCameraController.moveTo(x, y, z, yaw, pitch, 1);
            }
            lastShot = shot;
        }
    }

}
