package com.stardew.craft.client.cutscene;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.stardew.craft.cutscene.runtime.EventPlayer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.client.event.RenderLevelStageEvent;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;

import com.stardew.craft.port.PortVertex;
/** Project the posed models onto the level ranch floor using a single afternoon key light. */
final class RanchSunShadow {
    private static final int SIZE=192;
    private static final int BLOCKS=12;
    private static final int LEFT=-86, NORTH=20;
    private static final ResourceLocation ID=new ResourceLocation("stardewcraft","dynamic/haley_ranch_shadows");
    private static DynamicTexture texture;
    private static int lastTick=-1;

    private RanchSunShadow() {}

    static void clear() {
        if (texture!=null) Minecraft.getInstance().getTextureManager().release(ID);
        texture=null;
        lastTick=-1;
    }

    static void render(RenderLevelStageEvent event,EventPlayer scene,String[] subjects,int age,int floor) {
        var mc=Minecraft.getInstance();
        if (texture==null) {
            texture=new DynamicTexture(SIZE,SIZE,true);
            mc.getTextureManager().register(ID,texture);
            texture.setFilter(true,false);
        }
        if (age!=lastTick && age%100<=21) {
            lastTick=age;
            update(mc,scene,subjects,event.getPartialTick(),floor);
        }
        var camera=event.getCamera().getPosition();
        var stack=event.getPoseStack();
        stack.pushPose();
        stack.translate(LEFT-camera.x,floor+.016-camera.y,NORTH-camera.z);
        var pose=stack.last();
        var type=RenderType.entityTranslucent(ID);
        var buffers=mc.renderBuffers().bufferSource();
        var quad=buffers.getBuffer(type);
        vertex(quad,pose,0,0,0,0);
        vertex(quad,pose,0,BLOCKS,0,1);
        vertex(quad,pose,BLOCKS,BLOCKS,1,1);
        vertex(quad,pose,BLOCKS,0,1,0);
        buffers.endBatch(type);
        stack.popPose();
    }

    private static void vertex(VertexConsumer out,PoseStack.Pose pose,int x,int z,int u,int v) {
        PortVertex.of(out).addVertex(pose,x,0,z).setColor(255,255,255,255).setUv(u,v)
                .setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(pose,0,1,0).endVertex();
    }

    private static void update(Minecraft mc,EventPlayer scene,String[] subjects,float partial,int floor) {
        var mask=new BufferedImage(SIZE,SIZE,BufferedImage.TYPE_BYTE_GRAY);
        var graphics=mask.createGraphics();
        graphics.setColor(Color.WHITE);
        try {
            for (String tag:subjects) {
                var actor=scene.getActor(tag);
                if (actor==null || actor.isInvisible()) continue;
                var stack=new PoseStack();
                var pos=actor.getPosition(partial);
                stack.translate(pos.x-LEFT,pos.y-floor,pos.z-NORTH);
                var silhouette=new ProjectedFaces(graphics);
                mc.getEntityRenderDispatcher().getRenderer(actor).render(actor,actor.getYRot(),partial,
                        stack,layer->silhouette,LightTexture.FULL_BRIGHT);
            }
        } finally {
            graphics.dispose();
        }
        // The penumbra is filtered only at the silhouette edge; overlapping limbs cast one shadow.
        var raster=mask.getRaster();
        var pixels=texture.getPixels();
        for (int z=1;z<SIZE-1;z++) for (int x=1;x<SIZE-1;x++) {
            int center=raster.getSample(x,z,0);
            int adjacent=raster.getSample(x-1,z,0)+raster.getSample(x+1,z,0)
                    +raster.getSample(x,z-1,0)+raster.getSample(x,z+1,0);
            double shadow=(center*4+adjacent)/(8.0*255)*.43;
            // Daylight enters through the open side of the barn. The roof shades the rear stalls.
            double floorX=LEFT+(double)x*BLOCKS/SIZE, floorZ=NORTH+(double)z*BLOCKS/SIZE;
            double sun=net.minecraft.util.Mth.smoothstep(com.stardew.craft.port.PortJava.clamp(
                    (floorZ-22.4-(floorX+84)*.33)/1.1,0,1))*.22;
            double lit=sun*(1-shadow), alpha=shadow+lit;
            if (alpha==0) {pixels.setPixelRGBA(x,z,0);continue;}
            int r=(int)((255*lit+44*shadow)/alpha), g=(int)((196*lit+39*shadow)/alpha);
            int b=(int)((107*lit+50*shadow)/alpha);
            pixels.setPixelRGBA(x,z,((int)(alpha*255)<<24)|b<<16|g<<8|r);
        }
        texture.upload();
    }

    private static final class ProjectedFaces implements VertexConsumer {
        private final Graphics2D mask;
        private final int[] xs=new int[4], zs=new int[4];
        private int n;
        ProjectedFaces(Graphics2D mask) {this.mask=mask;}
        @Override public VertexConsumer vertex(double x,double y,double z) {
            xs[n]=(int)Math.round((x+.72f*y)*SIZE/BLOCKS);
            zs[n]=(int)Math.round((z+.33f*y)*SIZE/BLOCKS);
            if (++n==4) {mask.fillPolygon(xs,zs,4);n=0;}
            return this;
        }
        @Override public void endVertex() {}
        @Override public void defaultColor(int r, int g, int b, int a) {}
        @Override public void unsetDefaultColor() {}
        @Override public VertexConsumer color(int r,int g,int b,int a) {return this;}
        @Override public VertexConsumer uv(float u,float v) {return this;}
        @Override public VertexConsumer overlayCoords(int u,int v) {return this;}
        @Override public VertexConsumer uv2(int u,int v) {return this;}
        @Override public VertexConsumer normal(float x,float y,float z) {return this;}
    }
}
