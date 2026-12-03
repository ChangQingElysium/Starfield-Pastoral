package com.stardew.craft.client.cutscene;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.stardew.craft.StardewCraft;
import com.stardew.craft.client.npcnative.NativeNpcPose;
import com.stardew.craft.cutscene.command.EventCommand;
import com.stardew.craft.cutscene.runtime.EventActorEntity;
import com.stardew.craft.cutscene.runtime.EventPlayer;
import com.stardew.craft.cutscene.runtime.EventPlayerActorEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.Sheets;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import org.joml.Vector3f;

@EventBusSubscriber(modid = StardewCraft.MODID, value = Dist.CLIENT)
public final class HaleyJarScene {
    private static final ModelResourceLocation GLASS = model("jar"), LID = model("lid");
    private static final float SCALE = .52f;
    private static EventActorEntity haley;
    private static EventPlayerActorEntity farmer;
    private static Vec3 haleyGrip, haleyOtherHand, leftHand, rightHand;
    private static Phase phase;
    private static int start;
    public enum Phase { HOLD, PASS, BRACE, TWIST, OPEN, RETURN }

    public record Cue(Phase phase) implements EventCommand {
        @Override public void start(EventPlayer scene) {
            if (!(scene.getActor("haley") instanceof EventActorEntity h) ||
                    !(scene.getActor("fake_player") instanceof EventPlayerActorEntity f)) return;
            if (h != haley) {
                haleyGrip = h.position().add(0,.98,0);
                haleyOtherHand = haleyGrip;
                leftHand = rightHand = f.position().add(0,1,0);
            }
            haley = h;
            farmer = f;
            HaleyJarScene.phase = phase;
            start = scene.presentationTick();
        }
        @Override public void tick(EventPlayer scene) {}
        @Override public boolean isComplete() { return true; }
    }

    private static ModelResourceLocation model(String name) {
        return ModelResourceLocation.standalone(ResourceLocation.fromNamespaceAndPath(StardewCraft.MODID,"event/haley/"+name));
    }

    private static float ease(float t) {
        t = Mth.clamp(t,0,1);
        return t*t*(3-2*t);
    }

    private static float progress(float partial) {
        return Math.max(0,EventPlayer.get().presentationTick()-start+partial);
    }

    private static float farmerGrip(float age) {
        return switch (phase) {
            case HOLD -> 0;
            case PASS -> ease(age/7);
            case RETURN -> 1-ease(age/8);
            default -> 1;
        };
    }

    public static void poseFarmer(EventPlayerActorEntity actor, PlayerModel<EventPlayerActorEntity> model, float age) {
        if (actor != farmer) return;
        float time = progress(age-actor.tickCount);
        float grip = farmerGrip(time);
        if (grip <= 0) return;
        float twist = phase == Phase.TWIST ? Mth.sin(time*.59f)*.11f : 0;
        float opened = phase == Phase.OPEN ? ease(time/5) : phase == Phase.RETURN ? 1-ease(time/5) : 0;
        model.head.xRot += .19f*grip;
        model.leftArm.xRot = Mth.lerp(grip,model.leftArm.xRot,-1.03f);
        model.rightArm.xRot = Mth.lerp(grip,model.rightArm.xRot,-1.28f-.31f*opened);
        model.leftArm.yRot = Mth.lerp(grip,model.leftArm.yRot,.42f);
        model.rightArm.yRot = Mth.lerp(grip,model.rightArm.yRot,-.40f+twist+.34f*opened);
        model.rightArm.zRot += twist*.35f;
        model.hat.copyFrom(model.head);
        model.leftSleeve.copyFrom(model.leftArm);
        model.rightSleeve.copyFrom(model.rightArm);
    }

    public static void sampleHaley(EventActorEntity actor, NativeNpcPose pose, float yaw, float ground, float partial) {
        if (actor != haley) return;
        var palm = pose.boneMatrix("forearm_left").transformPosition(new Vector3f(5.4f,12.5f,-.7f));
        var other = pose.boneMatrix("forearm_right").transformPosition(new Vector3f(-5.4f,12.5f,-.7f));
        float angle = (float)Math.toRadians(180-yaw);
        haleyGrip = actor.getPosition(partial).add(new Vec3(palm.x/16,(palm.y+ground)/16,palm.z/16).yRot(angle));
        haleyOtherHand = actor.getPosition(partial).add(new Vec3(other.x/16,(other.y+ground)/16,other.z/16).yRot(angle));
    }

    public static void sampleFarmer(EventPlayerActorEntity actor, PlayerModel<EventPlayerActorEntity> model, float partial) {
        if (actor != farmer) return;
        var local = new PoseStack();
        local.mulPose(Axis.YP.rotationDegrees(180-Mth.rotLerp(partial,actor.yBodyRotO,actor.yBodyRot)));
        local.scale(-.9375f,-.9375f,.9375f);
        local.translate(0,-1.501,0);
        leftHand = palm(actor,model,local,HumanoidArm.LEFT,partial);
        rightHand = palm(actor,model,local,HumanoidArm.RIGHT,partial);
    }

    private static Vec3 palm(EventPlayerActorEntity actor, PlayerModel<EventPlayerActorEntity> model, PoseStack local,
                             HumanoidArm side, float partial) {
        local.pushPose();
        model.translateToHand(side,local);
        var p = local.last().pose().transformPosition(new Vector3f(0,.56f,0));
        local.popPose();
        return actor.getPosition(partial).add(p.x,p.y,p.z);
    }

    @SubscribeEvent public static void render(RenderLevelStageEvent event) {
        if (event.getStage()!=RenderLevelStageEvent.Stage.AFTER_ENTITIES || haley==null) return;
        var scene=EventPlayer.get();
        if (!scene.isRunning() || scene.getActor("haley")!=haley) {
            haley=null;
            farmer=null;
            return;
        }
        float partial=event.getPartialTick().getGameTimeDeltaPartialTick(false);
        float age=progress(partial);
        float weight=farmerGrip(age);
        Vec3 base=haleyGrip.lerp(leftHand,weight).add(0,-.045,0);
        Vec3 closed=base.add(0,7*SCALE/16,0);
        float opened=phase==Phase.OPEN ? ease(age/5) : phase==Phase.RETURN ? 1-ease(age/6) : 0;
        Vec3 cap=phase==Phase.RETURN ? rightHand.lerp(haleyOtherHand,1-weight) : closed.lerp(rightHand,opened);
        float rotation=phase==Phase.TWIST ? Mth.sin(age*.59f)*12 : 0;
        var buffers=Minecraft.getInstance().renderBuffers().bufferSource();
        var stack=event.getPoseStack();
        var camera=event.getCamera().getPosition();
        int light=LevelRenderer.getLightColor(haley.level(),BlockPos.containing(base));
        draw(GLASS,base.subtract(camera),0,0,stack,buffers,light);
        draw(LID,cap.subtract(camera),7,rotation+opened*27,stack,buffers,light);
        buffers.endBatch(Sheets.cutoutBlockSheet());
    }

    private static void draw(ModelResourceLocation model, Vec3 at, float pivotY, float yaw, PoseStack stack,
                             MultiBufferSource buffers, int light) {
        var mc=Minecraft.getInstance();
        stack.pushPose();
        stack.translate(at.x,at.y,at.z);
        stack.mulPose(Axis.YP.rotationDegrees(yaw));
        stack.scale(SCALE,SCALE,SCALE);
        stack.translate(-.5,-pivotY/16,-.5);
        mc.getBlockRenderer().getModelRenderer().renderModel(stack.last(),buffers.getBuffer(Sheets.cutoutBlockSheet()),
                null,mc.getModelManager().getModel(model),1,1,1,light,OverlayTexture.NO_OVERLAY);
        stack.popPose();
    }
}
