package com.stardew.craft.client.cutscene;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.stardew.craft.StardewCraft;
import com.stardew.craft.client.npcnative.NativeNpcPose;
import com.stardew.craft.cutscene.command.EventCommand;
import com.stardew.craft.cutscene.runtime.CutsceneAnchorRegistry;
import com.stardew.craft.cutscene.runtime.EventActorEntity;
import com.stardew.craft.cutscene.runtime.EventPlayer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.Sheets;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import com.stardew.craft.port.net.neoforged.fml.common.EventBusSubscriber;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import com.stardew.craft.port.PortVertex;
@EventBusSubscriber(modid=StardewCraft.MODID, value=Dist.CLIENT)
public final class GusSauceScene {
    private static final String EVENT = "gus_mini_jukebox_wake_up";
    private static final ModelResourceLocation POT = model("pot"), SPOON = model("spoon");
    private static final RenderType FIRE = RenderType.entityCutoutNoCull(new ResourceLocation(
            StardewCraft.MODID, "textures/event/gus/sauce_fire.png"));
    private static EventActorEntity cook;
    private static Vec3 centre, restGrip, palm;
    private static float yaw, gripWeight;
    private static int ignition = -1;
    private GusSauceScene() {}
    private static ModelResourceLocation model(String name) {
        return new ModelResourceLocation(new ResourceLocation(StardewCraft.MODID,"event/gus/"+name), "standalone");
    }

    public record Cue(String action) implements EventCommand {
        @Override public void start(EventPlayer story) {
            if ("place".equals(action)) {
                if (!(story.getActor("gus") instanceof EventActorEntity actor) || story.getActor("fake_player")==null) return;
                cook=actor;
                Vec3 outward=actor.position().subtract(story.getActor("fake_player").position()).multiply(1,0,1).normalize();
                yaw=(float)Math.atan2(-outward.x,-outward.z);
                centre=actor.position().add(outward.scale(8.2/16));
                restGrip=centre.add(new Vec3(2.9696/16,12.7693/16,.08/16).yRot(yaw));
                palm=restGrip;
                gripWeight=0;
                ignition=-1;
                var camera=CutsceneAnchorRegistry.get("farm_visit_camera");
                if (camera!=null) {
                    var focus=centre.add(0,.99,0);
                    Vec3 lens=camera.add(outward.scale(1.75));
                    CutsceneAnchorRegistry.set("gus_sauce_camera",lens.x,lens.y,lens.z);
                    CutsceneAnchorRegistry.set("gus_sauce_focus",focus.x,focus.y,focus.z);
                }
            } else if (centre!=null && story.getActor("gus")==cook) {
                var level=Minecraft.getInstance().level;
                if (level==null) return;
                if ("fire".equals(action)) {
                    ignition=story.presentationTick();
                    for (int i=0;i<8;i++) level.addParticle(ParticleTypes.SMOKE,centre.x+(level.random.nextDouble()-.5)*.29,
                            centre.y+.5,centre.z+(level.random.nextDouble()-.5)*.29,0,.035+i*.004,0);
                } else if ("ready".equals(action)) {
                    for (int i=0;i<8;i++) level.addParticle(ParticleTypes.END_ROD,centre.x+(level.random.nextDouble()-.5)*.48,
                            centre.y+.44,centre.z+(level.random.nextDouble()-.5)*.48,0,.014,0);
                }
            }
        }
        @Override public void tick(EventPlayer story) {}
        @Override public boolean isComplete() { return true; }
    }

    public static void samplePalm(EventActorEntity actor, NativeNpcPose pose, float bodyYaw, float groundOffset,
                                  double seconds,float partial) {
        if (actor!=cook) return;
        String clip=actor.getCustomAnimationName();
        gripWeight=switch (clip) {
            case "sauce_stir" -> 1;
            case "sauce_reach","sauce_recover" -> Mth.clamp((float)(seconds-.32)/.08F,0,1);
            case "sauce_release" -> Mth.clamp(1-(float)seconds/.08F,0,1);
            default -> 0;
        };
        if (gripWeight==0) return;
        var p=pose.boneMatrix("forearm_left").transformPosition(new Vector3f(6.45F,11.05F,-.25F));
        palm=actor.getPosition(partial).add(new Vec3(p.x/16,(p.y+groundOffset)/16,p.z/16)
                .yRot((float)Math.toRadians(180-bodyYaw)));
    }

    @SubscribeEvent public static void render(RenderLevelStageEvent event) {
        if (event.getStage()!=RenderLevelStageEvent.Stage.AFTER_ENTITIES) return;
        var story=EventPlayer.get();
        if (!story.isRunning() || !EVENT.equals(story.currentEvent().id()) || cook==null || story.getActor("gus")!=cook) {
            cook=null; return;
        }
        var mc=Minecraft.getInstance();
        if (mc.level==null) return;
        var buffers=mc.renderBuffers().bufferSource();
        var pose=event.getPoseStack();
        Vec3 offset=centre.subtract(event.getCamera().getPosition());
        int light=LevelRenderer.getLightColor(mc.level,BlockPos.containing(centre));
        pose.pushPose();pose.translate(offset.x,offset.y,offset.z);
        pose.pushPose();pose.mulPose(Axis.YP.rotation(yaw));pose.translate(-.5,0,-.5);
        draw(POT,pose,buffers,light);pose.popPose();

        // Drive the handle from the final skinned palm. The bowl sweeps through the sauce on the opposite arc.
        Vec3 grip=restGrip.lerp(palm,gripWeight);
        Vec3 shift=grip.subtract(restGrip);
        Vec3 tip=centre.add(0,5.6/16,0).subtract(shift.x*.6,0,shift.z*.6);
        Vec3 localGrip=grip.subtract(centre);
        pose.pushPose();pose.translate(localGrip.x,localGrip.y,localGrip.z);
        pose.mulPose(Axis.YP.rotation(yaw));
        var axis=grip.subtract(tip).normalize().yRot(-yaw);
        pose.mulPose(new Quaternionf().rotationTo(0,1,0,(float)axis.x,(float)axis.y,(float)axis.z));
        pose.translate(-.5,-13.36/16,-8.08/16);
        draw(SPOON,pose,buffers,light);pose.popPose();
        buffers.endBatch(Sheets.cutoutBlockSheet());
        float age=story.presentationTick()+event.getPartialTick()-ignition;
        if (ignition>=0 && age>=0 && age<40) {
            pose.translate(0,6.4/16,0);pose.mulPose(Axis.YP.rotation((float)Math.atan2(-offset.x,-offset.z)));
            var vertices=buffers.getBuffer(FIRE);int frame=(int)(age/2)%4;
            for (int i=0;i<4;i++) {
                int u=i==1||i==2?1:0,v=i<2?1:0;
                PortVertex.of(vertices).addVertex(pose.last(),(u-.5f)*.65f,(1-v)*.64f,0).setColor(-1)
                    .setUv((frame+u)/4f,v).setOverlay(OverlayTexture.NO_OVERLAY)
                    .setLight(LightTexture.FULL_BRIGHT).setNormal(pose.last(),0,1,0).endVertex();
            }
            buffers.endBatch(FIRE);
        }
        pose.popPose();
    }
    private static void draw(ModelResourceLocation model,PoseStack pose,MultiBufferSource buffers,int light) {
        var mc=Minecraft.getInstance();
        mc.getBlockRenderer().getModelRenderer().renderModel(pose.last(),buffers.getBuffer(Sheets.cutoutBlockSheet()),
                null,mc.getModelManager().getModel(model),1,1,1,light,OverlayTexture.NO_OVERLAY);
    }
}
