package com.stardew.craft.client.cutscene;

import com.stardew.craft.port.PortCamera;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.stardew.craft.StardewCraft;
import com.stardew.craft.cutscene.command.TemporaryBlockCommand;
import com.stardew.craft.cutscene.runtime.EventPlayer;
import com.stardew.craft.sound.ModSounds;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.Sheets;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Blocks;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import com.stardew.craft.port.net.neoforged.fml.common.EventBusSubscriber;
import net.minecraftforge.client.event.ModelEvent;
import net.minecraftforge.client.event.RenderGuiEvent;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.client.model.data.ModelData;

import com.stardew.craft.port.PortVertex;
/** The temporary map in HaleyHouse 471942. Source tile (21,11) is centered at (.5,181,29.5). */
@EventBusSubscriber(modid=StardewCraft.MODID,value=Dist.CLIENT)
public final class EmilyDreamscape {
    public static final String ID = "emily_two_hearts_dream";
    private static final ModelResourceLocation TRUNK = model("event/emily_dream/trunk");
    private static final ModelResourceLocation CROWN = model("block/ginger_island/pirate_palm_crown");
    private static final ResourceLocation SKY = texture("horizon"), CLOUD = texture("cloud"),
            DAIS = texture("dais_top"), EDGE = texture("dais_front"), SIGN = texture("rainbow");
    private static final ResourceLocation[] STARS = {texture("stars_2"),texture("stars_10"),texture("stars_50"),texture("stars_58")};
    private static final int[] STAR_FRAME_MS = {275,250,225,250};
    private static final int[][] PALMS = {{15,10},{18,10},{25,10},{28,10},{15,13},{28,13},{16,15},{27,15}};
    private static final float[] rainbowRows = new float[10];
    private static long start = -1, signStart = -1;
    private static int sounded;

    private EmilyDreamscape() {}
    private static ResourceLocation texture(String name) {
        return new ResourceLocation(StardewCraft.MODID,"textures/event/emily_dream/"+name+".png");
    }
    private static ModelResourceLocation model(String path) {
        return new ModelResourceLocation(new ResourceLocation(StardewCraft.MODID,path),"standalone");
    }
    public static boolean active() { return start >= 0; }

    public static void enter(EventPlayer story) {
        start=story.presentationTick();
        for (int x=-7;x<=8;x++) for (int z=27;z<=34;z++) {
            support(story,x,179,z);
            if (x>=-2 && x<=2 && z>=28 && z<=29) support(story,x,180,z);
        }
    }
    private static void support(EventPlayer story,int x,int y,int z) {
        new TemporaryBlockCommand(supportId(x,y,z),"minecraft:barrier",x,y,z,Direction.NORTH,"minecraft:air").start(story);
    }
    private static String supportId(int x,int y,int z) { return "emily_dream/"+x+"/"+y+"/"+z; }
    public static void sign(EventPlayer story) {
        var level=Minecraft.getInstance().level;
        if (level==null) return;
        for (int i=0;i<rainbowRows.length;i++) rainbowRows[i]=level.random.nextFloat();
        signStart=story.presentationTick(); sounded=0;
    }
    public static void clear() {
        if (start>=0) for (int x=-7;x<=8;x++) for (int z=27;z<=34;z++) {
            TemporaryBlockCommand.restore(supportId(x,179,z));
            if (x>=-2 && x<=2 && z>=28 && z<=29) TemporaryBlockCommand.restore(supportId(x,180,z));
        }
        start=signStart=-1;
    }

    @SubscribeEvent public static void world(RenderLevelStageEvent event) {
        if (start<0 || event.getStage()!=RenderLevelStageEvent.Stage.AFTER_ENTITIES) return;
        var mc=Minecraft.getInstance();
        var pose=event.getPoseStack(); var cam=event.getCamera().getPosition();
        var buffers=mc.renderBuffers().bufferSource();
        pose.pushPose();
        pose.translate(-cam.x,-cam.y,-cam.z);
        // Make the distant painted sky fill the actual projection at every FOV and aspect.
        // The near cloud and palms remain in world space and move in parallax during the pan.
        var projection = event.getProjectionMatrix();
        float depth = 46;
        float halfHeight = depth / Math.abs(projection.m11()), halfWidth = depth / Math.abs(projection.m00());
        float skyWidth = Math.max(halfWidth * 2, halfHeight * 3) * 1.08F;
        float skyHeight = skyWidth * 2 / 3;
        var look = event.getCamera().getLookVector();
        pose.pushPose();
        pose.translate(cam.x + look.x * depth, cam.y + look.y * depth, cam.z + look.z * depth);
        pose.mulPose(PortCamera.rotation(event.getCamera()));
        double left = -skyWidth * .5 - (cam.x - .7) * .14;
        double bottom = -skyHeight * .5 - (cam.y - 184.7) * .12;
        card(pose,buffers,SKY,left,bottom,0,skyWidth,skyHeight,0,1);
        double ms=(EventPlayer.get().presentationTick()-start+event.getPartialTick())*50;
        for (int i=0;i<STARS.length;i++) {
            int frame=(int)(ms/STAR_FRAME_MS[i])%4;
            card(pose,buffers,STARS[i],left,bottom,.015+i*.002,skyWidth,skyHeight,frame*.25F,(frame+1)*.25F);
        }
        pose.popPose();
        // The lower cloud rim has depth even when the camera glides up from below it.
        horizontal(pose,buffers,CLOUD,-7,179.54,27,16,8);
        horizontal(pose,buffers,CLOUD,-7,179.77,27,16,8);
        horizontal(pose,buffers,CLOUD,-7,180,27,16,8);
        card(pose,buffers,EDGE,-2,180,30,5,1,0,1);
        for (int side=0;side<2;side++) {
            pose.pushPose();pose.translate(side==0?-2:3,180,28);pose.mulPose(Axis.YP.rotationDegrees(-90));
            card(pose,buffers,EDGE,0,0,0,2,1,0,1);pose.popPose();
        }
        horizontal(pose,buffers,DAIS,-2,181,28,5,2);
        for (var palm:PALMS) {
            pose.pushPose();pose.translate(palm[0]-20.5,180,palm[1]+18.5);
            drawPalm(pose,buffers,palm[0]*17+palm[1]*11);
            pose.popPose();
        }
        pose.popPose();
    }

    private static void drawPalm(PoseStack pose,MultiBufferSource buffers,int turn) {
        pose.mulPose(Axis.YP.rotationDegrees(turn));
        pose.pushPose();pose.scale(1.75F,2.15F,1.75F);pose.translate(-.5,0,-.5);
        baked(pose,buffers,TRUNK);pose.popPose();
        pose.translate(0,2.0,0);pose.scale(2.55F,2.1F,2.55F);pose.translate(-.5,-.35,-.5);
        baked(pose,buffers,CROWN);
    }
    private static void baked(PoseStack pose,MultiBufferSource buffers,ModelResourceLocation model) {
        var mc=Minecraft.getInstance();
        mc.getBlockRenderer().getModelRenderer().renderModel(pose.last(),buffers.getBuffer(Sheets.cutoutBlockSheet()),
                Blocks.AIR.defaultBlockState(),mc.getModelManager().getModel(model),1,1,1,LightTexture.FULL_BRIGHT,
                OverlayTexture.NO_OVERLAY,ModelData.EMPTY,RenderType.cutout());
    }
    private static void horizontal(PoseStack pose,MultiBufferSource buffers,ResourceLocation image,
                                   double x,double y,double z,float w,float h) {
        pose.pushPose();pose.translate(x,y,z+h);pose.mulPose(Axis.XP.rotationDegrees(-90));
        card(pose,buffers,image,0,0,0,w,h,0,1);pose.popPose();
    }
    private static void card(PoseStack pose,MultiBufferSource buffers,ResourceLocation image,
                             double x,double y,double z,float w,float h,float top,float bottom) {
        pose.pushPose();pose.translate(x,y,z);
        var v=buffers.getBuffer(RenderType.entityCutoutNoCull(image));var mat=pose.last();
        vertex(v,mat,0,0,0,bottom);vertex(v,mat,w,0,1,bottom);
        vertex(v,mat,w,h,1,top);vertex(v,mat,0,h,0,top);pose.popPose();
    }
    private static void vertex(com.mojang.blaze3d.vertex.VertexConsumer v,PoseStack.Pose p,float x,float y,float u,float t) {
        PortVertex.of(v).addVertex(p,x,y,0).setColor(-1).setUv(u,t).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(p,0,0,1).endVertex();
    }

    @SubscribeEvent public static void rainbow(RenderGuiEvent.Post e) {
        if (signStart<0) return;
        var mc=Minecraft.getInstance();var g=e.getGuiGraphics();
        double ticks=EventPlayer.get().presentationTick()-signStart+e.getPartialTick();
        int w=g.guiWidth(),h=g.guiHeight();
        float size=Math.max(10,h/12F), spacing=size*.75F;
        RenderSystem.enableBlend();RenderSystem.defaultBlendFunc();
        for (int row=0;row<10;row++) {
            double ms=(ticks-row*12)*50;
            if (ms<0) break;
            if (sounded<=row) { mc.getSoundManager().play(SimpleSoundInstance.forUI(ModSounds.DWOP.get(),1)); sounded=row+1; }
            for (int i=0;w-i*spacing>=-size;i++) {
                double age=ms-i*25;
                if (age<0) break;
                float alpha=(float)Math.max(0,1-age*.0012);
                if (alpha==0) continue;
                RenderSystem.setShaderColor(1,1,1,alpha);
                g.blit(SIGN,(int)(w-i*spacing),(int)(rainbowRows[row]*(h-size*2)),(int)size,(int)size,0,0,16,16,16,16);
            }
        }
        RenderSystem.setShaderColor(1,1,1,1);RenderSystem.disableBlend();
    }
    @EventBusSubscriber(modid=StardewCraft.MODID,bus=EventBusSubscriber.Bus.MOD,value=Dist.CLIENT)
    public static final class Models {
        @SubscribeEvent public static void register(ModelEvent.RegisterAdditional e) {e.register(TRUNK);e.register(CROWN);}
    }
}
