package com.stardew.craft.client.cutscene;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.stardew.craft.StardewCraft;
import com.stardew.craft.cutscene.command.EventCommand;
import com.stardew.craft.cutscene.runtime.EventCameraController;
import com.stardew.craft.cutscene.runtime.EventPlayer;
import com.stardew.craft.cutscene.runtime.EventScreenFade;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.Sheets;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Mob;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import com.stardew.craft.port.net.neoforged.fml.common.EventBusSubscriber;
import net.minecraftforge.client.event.RenderLevelStageEvent;

import com.stardew.craft.port.PortVertex;
/** HarveyRoom 571102. The receiver rests on the upstairs table. The flyby uses its own camera. */
@EventBusSubscriber(modid = StardewCraft.MODID, value = Dist.CLIENT)
public final class HarveyRadioScene implements EventCommand {
    private static final ModelResourceLocation PLANE = model("plane");
    private static final ModelResourceLocation PROPELLER = model("propeller");
    private static final ResourceLocation SKY = texture("flyby_sky");
    private static final ResourceLocation SMOKE = texture("flyby_smoke");
    private static final int CANVAS_HEIGHT = 720;
    private static final int FADE_TICKS = 34;
    private static HarveyRadioScene flying;
    private Mob pilotContact;
    private int start, acrossTicks, elapsed;
    private float canvasWidth;

    private static ModelResourceLocation model(String name) {
        return new ModelResourceLocation(new ResourceLocation(StardewCraft.MODID,"event/harvey/"+name), "standalone");
    }

    private static ResourceLocation texture(String name) {
        return new ResourceLocation(StardewCraft.MODID,"textures/event/harvey/"+name+".png");
    }

    @Override public void start(EventPlayer story) {
        var target = Minecraft.getInstance().getMainRenderTarget();
        canvasWidth = CANVAS_HEIGHT * (float)target.viewWidth / Math.max(1,target.viewHeight);
        // Source travels one logical pixel per 4 ms, and fades after passing x = -128.
        acrossTicks = (int)Math.ceil((canvasWidth + 128) / 12.5);
        pilotContact = story.getActor("harvey");
        start = story.presentationTick();
        flying = this;
        EventCameraController.setPosition(8,175,-32,180,0);
        EventScreenFade.startFadeFromBlack(8);
    }

    @Override public void tick(EventPlayer story) {
        int age = story.presentationTick() - start;
        if (elapsed < acrossTicks && age >= acrossTicks) EventScreenFade.startFadeToBlack(FADE_TICKS);
        elapsed = age;
        if (isComplete()) {
            EventScreenFade.holdBlack();
            flying = null;
        }
    }

    @Override public boolean isComplete() { return elapsed >= acrossTicks + FADE_TICKS; }

    public static void clear() { flying = null; }

    @SubscribeEvent public static void draw(RenderLevelStageEvent event) {
        if (event.getStage()!=RenderLevelStageEvent.Stage.AFTER_ENTITIES) return;
        var story = EventPlayer.get();
        if (flying == null || !story.isRunning() || !"harvey_radio".equals(story.currentEvent().id())
                || flying.pilotContact != story.getActor("harvey")) return;
        var pose = event.getPoseStack();
        var buffers = Minecraft.getInstance().renderBuffers().bufferSource();
        pose.pushPose();
        flying.sky(event, pose, buffers);
        pose.popPose();
        buffers.endBatch(Sheets.cutoutBlockSheet());
    }

    private void sky(RenderLevelStageEvent event,PoseStack pose,MultiBufferSource.BufferSource buffers) {
        float t = elapsed + event.getPartialTick();
        float depth = 16, halfHeight = depth / Math.abs(event.getProjectionMatrix().m11());
        float halfWidth = depth / Math.abs(event.getProjectionMatrix().m00());
        float unit = 2*halfHeight / CANVAS_HEIGHT;
        // The source sky is a 2560-pixel-tall gradient viewed at its lower edge.
        quad(pose,buffers,SKY,-halfWidth*2,-halfHeight*2,-depth*2,4*halfWidth,4*halfHeight,
                0,1,1-CANVAS_HEIGHT/2560f,1,1,false);
        buffers.endBatch(RenderType.entityTranslucent(SKY));
        // Release one puff every 100 ms after the first half-second. They linger behind the tail.
        for (int tick=10; tick<=Math.min(acrossTicks,t); tick+=2) {
            float age=t-tick, alpha=Math.max(0,1-age*.0075f);
            if (alpha <= 0) continue;
            float x=(canvasWidth*.5f-12.5f*tick+68)*unit;
            float u=age<30?0:.5f;
            quad(pose,buffers,SMOKE,x,-(16+age*.3f)*unit,-depth-.03f,(80+age*.10f)*unit,60*unit,
                    u,u+.5f,0,1,alpha,true);
        }
        buffers.endBatch(RenderType.entityTranslucent(SMOKE));
        pose.pushPose();
        pose.translate((canvasWidth*.5-12.5*t+40)*unit,-16*unit,-depth);
        // A mild bank exposes the near wing in the same silhouette as the source's two frames.
        pose.mulPose(Axis.XP.rotationDegrees(17));
        float scale=64*unit;
        pose.scale(scale,scale,scale);
        plane(pose,buffers,LightTexture.FULL_BRIGHT,t*100,1,1,1);
        pose.popPose();
    }

    private static void plane(PoseStack pose,MultiBufferSource buffers,int light,float spin,float r,float g,float b) {
        pose.translate(-.5,-.5,-.5);
        baked(pose,buffers,PLANE,light,r,g,b);
        pose.translate(0,.5,.5);
        pose.mulPose(Axis.XP.rotationDegrees(spin));
        pose.translate(0,-.5,-.5);
        baked(pose,buffers,PROPELLER,light,1,1,1);
    }

    private static void baked(PoseStack pose,MultiBufferSource buffers,ModelResourceLocation model,int light,float r,float g,float b) {
        var mc=Minecraft.getInstance();
        mc.getBlockRenderer().getModelRenderer().renderModel(pose.last(),buffers.getBuffer(Sheets.cutoutBlockSheet()),
                null,mc.getModelManager().getModel(model),r,g,b,light,OverlayTexture.NO_OVERLAY);
    }

    private static void quad(PoseStack pose,MultiBufferSource buffers,ResourceLocation texture,float x,float y,float z,
                             float width,float height,float u0,float u1,float v0,float v1,float alpha,boolean rotate) {
        var v=buffers.getBuffer(RenderType.entityTranslucent(texture));
        var p=pose.last();
        vertex(v,p,x,y,z,rotate?u1:u0,v1,alpha);
        vertex(v,p,x+width,y,z,u1,rotate?v0:v1,alpha);
        vertex(v,p,x+width,y+height,z,rotate?u0:u1,v0,alpha);
        vertex(v,p,x,y+height,z,u0,rotate?v1:v0,alpha);
    }

    private static void vertex(com.mojang.blaze3d.vertex.VertexConsumer v,PoseStack.Pose p,float x,float y,float z,
                               float u,float t,float alpha) {
        PortVertex.of(v).addVertex(p,x,y,z).setColor(1f,1f,1f,alpha).setUv(u,t).setOverlay(OverlayTexture.NO_OVERLAY)
                .setLight(LightTexture.FULL_BRIGHT).setNormal(p,0,0,1).endVertex();
    }
}
