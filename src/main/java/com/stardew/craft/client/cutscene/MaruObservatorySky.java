package com.stardew.craft.client.cutscene;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.stardew.craft.cutscene.command.EventCommand;
import com.stardew.craft.cutscene.runtime.EventPlayer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import com.stardew.craft.port.net.neoforged.fml.common.EventBusSubscriber;
import net.minecraftforge.client.event.RenderLevelStageEvent;

import com.stardew.craft.port.PortVertex;
/** NightSceneMaruMap's star field and the five-frame cursor meteors in Mountain/8. */
@EventBusSubscriber(modid = "stardewcraft", value = Dist.CLIENT)
public final class MaruObservatorySky implements EventCommand {
    private static final RenderType STARS = layer("observatory_stars");
    private static final RenderType METEOR = layer("meteor");
    private static final RenderType FLYBY = layer("night_flyby");
    private static boolean cometDate;
    private record Meteor(float bearing, float altitude, float delay) {}
    private static final Meteor[] shower = new Meteor[9];
    private static Mob owner;
    private static int started;

    private static RenderType layer(String name) {
        return RenderType.entityTranslucentEmissive(new ResourceLocation("stardewcraft:textures/event/maru/"+name+".png"));
    }

    @Override public void start(EventPlayer scene) {
        owner=scene.getActor("maru");
        if(owner==null) return;
        started=scene.presentationTick();
        cometDate = "maru_comet_watch".equals(scene.currentEvent().id());
        var random=RandomSource.create(owner.getRandom().nextLong());
        for(int i=0;i<shower.length;i++)
            shower[i]=new Meteor(94+random.nextFloat()*48,26+random.nextFloat()*37,160+i*random.nextInt(40));
    }
    @Override public void tick(EventPlayer scene) {}
    @Override public boolean isComplete() { return true; }

    private static Vec3 sky(double bearing,double altitude) {
        return Vec3.directionFromRotation((float)-altitude,(float)bearing).scale(63);
    }

    @SubscribeEvent public static void draw(RenderLevelStageEvent event) {
        if(event.getStage()!=RenderLevelStageEvent.Stage.AFTER_ENTITIES || owner==null) return;
        var scene=EventPlayer.get();
        if(!scene.isRunning() || scene.getActor("maru")!=owner) { owner=null; return; }
        var now=scene.presentationTick()-started+event.getPartialTick();
        var buffers=Minecraft.getInstance().renderBuffers().bufferSource();
        var stars=buffers.getBuffer(STARS);
        var pose=event.getPoseStack().last();
        for(int row=0;row<6;row++) for(int col=0;col<12;col++) {
            float l=col/12F,r=(col+1)/12F,t=row/6F,b=(row+1)/6F;
            quad(stars,pose,61+115*l,61+115*r,83-79*t,83-79*b,l,r,t,b);
        }
        buffers.endBatch(STARS);
        var streaks=buffers.getBuffer(METEOR);
        for(var star:shower) {
            float age=now-star.delay();
            if(age<0 || age>=8) continue;
            int frame=(int)(age/1.6F);
            float yaw=star.bearing()+age*.36F,alt=star.altitude()-age*.26F;
            quad(streaks,pose,yaw,yaw+4,alt,alt-2.6F,frame/5F,(frame+1)/5F,0,1);
        }
        buffers.endBatch(METEOR);
        if (cometDate && now >= 140) {
            float age = now - 140;
            float bearing = 83 + age * .28F, altitude = 49 + age * .06F;
            int frame = (int)(age / 1.6F) % 4;
            int color = (Math.min(255, Math.round(255 * (.01F + age * .015F))) << 24) | 0xFFFFFF;
            var sprite = buffers.getBuffer(FLYBY);
            // The source rotates the 15 by 27 sprite clockwise by 1.2 radians.
            for (int corner = 0; corner < 4; corner++) {
                boolean right = corner == 1 || corner == 2, bottom = corner < 2;
                double x = right ? 1.2 : -1.2, y = bottom ? 2.16 : -2.16;
                var pos = sky(bearing + (x * Math.cos(1.2) - y * Math.sin(1.2)) / Math.cos(Math.toRadians(altitude)),
                        altitude - x * Math.sin(1.2) - y * Math.cos(1.2));
                vertex(sprite,pose,pos,(frame + (right ? 1 : 0)) / 4F,bottom ? 1 : 0,color);
            }
            buffers.endBatch(FLYBY);
        }
    }

    private static void quad(VertexConsumer v,PoseStack.Pose pose,double left,double right,double top,double bottom,
                             float u0,float u1,float v0,float v1) {
        vertex(v,pose,sky(left,bottom),u0,v1);
        vertex(v,pose,sky(right,bottom),u1,v1);
        vertex(v,pose,sky(right,top),u1,v0);
        vertex(v,pose,sky(left,top),u0,v0);
    }
    private static void vertex(VertexConsumer v,PoseStack.Pose pose,Vec3 pos,float u,float t) {
        vertex(v,pose,pos,u,t,-1);
    }
    private static void vertex(VertexConsumer v,PoseStack.Pose pose,Vec3 pos,float u,float t,int color) {
        PortVertex.of(v).addVertex(pose,(float)pos.x,(float)pos.y,(float)pos.z).setColor(color).setUv(u,t)
                .setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(pose,0,1,0).endVertex();
    }
}
