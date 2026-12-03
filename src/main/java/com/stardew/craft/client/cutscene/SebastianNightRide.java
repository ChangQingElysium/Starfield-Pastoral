package com.stardew.craft.client.cutscene;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.stardew.craft.cutscene.command.EventCommand;
import com.stardew.craft.cutscene.command.TemporaryBlockCommand;
import com.stardew.craft.cutscene.runtime.EventPlayer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Mob;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import com.stardew.craft.port.net.neoforged.fml.common.EventBusSubscriber;
import net.minecraftforge.client.event.RenderLevelStageEvent;

import com.stardew.craft.port.PortVertex;
/** The two temporary maps in Mountain/384882. Only the horizon is painted at the overlook. */
@EventBusSubscriber(modid = "stardewcraft", value = Dist.CLIENT)
public final class SebastianNightRide implements EventCommand {
    private static final RenderType ROAD = layer("road");
    private static final RenderType RIDERS = layer("riders");
    private static final RenderType CITY = layer("city");
    private static Mob rider;
    private static boolean onRoad;
    private static int started;
    private final boolean road;

    public SebastianNightRide(boolean road) {
        this.road = road;
    }

    @Override public void start(EventPlayer scene) {
        rider = scene.getActor("sebastian");
        onRoad = road;
        started = scene.presentationTick();
        if (!road) buildOverlook(scene);
    }

    @Override public void tick(EventPlayer scene) {}
    @Override public boolean isComplete() { return true; }

    private static void buildOverlook(EventPlayer scene) {
        // The ledge projects to the northwest and broadens into the approach on the east.
        int[] rim = {-109,-110,-111,-112,-112,-112,-111,-111,-111,-110,-110,-109,-109,-108,-107,-106,-105,-105};
        for (int i = 0; i < rim.length; i++) {
            int x = 32 + i;
            for (int z = rim[i]; z < -99; z++) {
                int depth = z - rim[i];
                boolean edge = depth == 0 || i == 0 || i == rim.length - 1;
                String surface = depth > 1 && i > 6 && Math.abs(z + 109 - (i - 7) / 3) <= 1
                        ? "minecraft:gravel" : "minecraft:andesite";
                rock(scene,x,149,z,surface);
                if (edge) {
                    rock(scene,x,148,z,"minecraft:stone");
                    rock(scene,x,147,z,"minecraft:tuff");
                }
            }
        }
    }

    private static void rock(EventPlayer scene,int x,int y,int z,String block) {
        new TemporaryBlockCommand("ride_cliff/"+x+"/"+y+"/"+z,block,x,y,z,null).start(scene);
    }

    private static RenderType layer(String name) {
        return RenderType.entityCutoutNoCull(new ResourceLocation("stardewcraft",
                "textures/event/sebastian/"+name+".png"));
    }

    public static boolean active() {
        var scene = EventPlayer.get();
        return rider != null && scene.isRunning() && scene.getActor("sebastian") == rider;
    }

    @SubscribeEvent public static void draw(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_ENTITIES || rider == null) return;
        var scene = EventPlayer.get();
        if (!active()) {
            rider = null;
            return;
        }
        var buffers = Minecraft.getInstance().renderBuffers().bufferSource();
        var pose = event.getPoseStack().last();
        if (onRoad) {
            float depth = 8;
            float unit = Math.max(2*depth/(480*Math.abs(event.getProjectionMatrix().m00())),
                    2*depth/(256*Math.abs(event.getProjectionMatrix().m11())));
            float left = -240*unit, top = 128*unit;
            quad(buffers.getBuffer(ROAD),pose,left,top,-left,-top,-depth,0,1);
            buffers.endBatch(ROAD);
            float age = scene.presentationTick()-started+event.getPartialTick();
            float x = left+(304-age*1.5F)*unit, y = top-135*unit;
            float u = ((int)(age*1.25F)%4)*.25F;
            quad(buffers.getBuffer(RIDERS),pose,x,y,x+14*unit,y-9*unit,-depth+.005F,u,u+.25F);
            buffers.endBatch(RIDERS);
        } else {
            var sky = buffers.getBuffer(CITY);
            // Wrap the distant painting around the overlook. The reverse side mirrors at the
            // image edges so side-on conversations and the final upward pan have no visible seam.
            for (int i = -18; i < 18; i++) {
                double left = Math.toRadians(i * 10), right = Math.toRadians((i+1) * 10);
                float u = horizonU(i*10), u2 = horizonU((i+1)*10);
                skyStrip(sky,pose,left,right,512,20,u,u2,0,0);
                skyStrip(sky,pose,left,right,20,-18,u,u2,0,1);
                skyStrip(sky,pose,left,right,-18,-512,u,u2,1,1);
            }
            buffers.endBatch(CITY);
        }
    }

    private static float horizonU(int bearing) {
        float u = (bearing+60)/120f;
        float cycle = u-2*(float)Math.floor(u/2);
        return cycle<=1 ? cycle : 2-cycle;
    }

    private static void skyStrip(VertexConsumer v,PoseStack.Pose pose,double a,double b,
                                 float top,float bottom,float u,float u2,float t,float t2) {
        float x1=(float)Math.sin(a)*30, z1=(float)-Math.cos(a)*30;
        float x2=(float)Math.sin(b)*30, z2=(float)-Math.cos(b)*30;
        vertex(v,pose,x1,bottom,z1,u,t2);
        vertex(v,pose,x2,bottom,z2,u2,t2);
        vertex(v,pose,x2,top,z2,u2,t);
        vertex(v,pose,x1,top,z1,u,t);
    }

    private static void quad(VertexConsumer v,PoseStack.Pose pose,float l,float t,float r,float b,float z,float u,float u2) {
        vertex(v,pose,l,b,z,u,1);
        vertex(v,pose,r,b,z,u2,1);
        vertex(v,pose,r,t,z,u2,0);
        vertex(v,pose,l,t,z,u,0);
    }

    private static void vertex(VertexConsumer v,PoseStack.Pose pose,float x,float y,float z,float u,float t) {
        PortVertex.of(v).addVertex(pose,x,y,z).setColor(-1).setUv(u,t).setOverlay(OverlayTexture.NO_OVERLAY)
                .setLight(LightTexture.FULL_BRIGHT).setNormal(pose,0,0,1).endVertex();
    }
}
