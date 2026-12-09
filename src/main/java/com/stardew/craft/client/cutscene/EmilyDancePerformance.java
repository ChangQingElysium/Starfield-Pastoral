package com.stardew.craft.client.cutscene;

import com.google.gson.Gson;
import com.google.gson.JsonObject;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.math.Axis;
import com.stardew.craft.StardewCraft;
import com.stardew.craft.cutscene.command.AnimateCommand;
import com.stardew.craft.cutscene.command.EventCommand;
import com.stardew.craft.cutscene.command.JumpCommand;
import com.stardew.craft.cutscene.runtime.EventPlayer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.Sheets;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ModelEvent;
import net.neoforged.neoforge.client.event.RenderGuiEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.client.model.data.ModelData;

import java.util.Random;
import java.util.UUID;

/** The original 917409 choreography, light cues and jump share a clock with EmilyDance. */
@EventBusSubscriber(modid=StardewCraft.MODID,value=Dist.CLIENT)
public final class EmilyDancePerformance implements EventCommand {
    public static final String ID="emily_six_hearts_dance";
    private static final ModelResourceLocation BOX=new ModelResourceLocation(id("event/emily_dance/boombox"),"standalone");
    private static final ResourceLocation LIGHT=texture("light"), ORB=texture("orb"), RAINBOW=texture("rainbow"), BURSTS=texture("bursts");
    private static final BlockPos STEREO = new BlockPos(10,24,23);
    private record Cue(int ms,String action,String pose,String glow,boolean hold) {}
    private record Flyer(float y,int speed,int period,int range,boolean pulse) {}
    private static EmilyDancePerformance current;
    private final int duration;
    private final Cue[] cues;
    private final Flyer[] flyers=new Flyer[27];
    private final float[] rainbows=new float[15], burstX=new float[120], burstY=new float[120];
    private int next, start, pulseAt=-1,lightsAt=-1,glowAt=-1,glowColor;
    private boolean holdGlow, finished;
    private UUID emily;

    public EmilyDancePerformance(JsonObject command) {
        duration=command.get("duration_ms").getAsInt();
        cues=new Gson().fromJson(command.get("cues"),Cue[].class);
    }
    private static ResourceLocation id(String path) {return ResourceLocation.fromNamespaceAndPath(StardewCraft.MODID,path);}
    private static ResourceLocation texture(String name) {return id("textures/event/emily_dance/"+name+".png");}

    @Override public void start(EventPlayer story) {
        current=this;
        start=story.presentationTick();
        emily=story.getActor("emily").getUUID();
        var rng=new Random(emily.getLeastSignificantBits());
        for(int i=0;i<flyers.length;i++)
            flyers[i]=new Flyer(rng.nextFloat(),rng.nextInt(3)-6,800+rng.nextInt(1200),32+rng.nextInt(32),rng.nextFloat()<.25);
        for(int i=0;i<rainbows.length;i++)rainbows[i]=rng.nextFloat();
        for(int i=0;i<burstX.length;i++){burstX[i]=rng.nextFloat();burstY[i]=rng.nextFloat();}
    }
    @Override public void tick(EventPlayer story) {
        int elapsed=(story.presentationTick()-start)*50;
        while(next<cues.length && cues[next].ms<=elapsed) execute(story,cues[next++]);
        if(elapsed>=duration) {
            new AnimateCommand("emily","idle",true).start(story);
            pulseAt=-1;
            finished=true;
        }
    }
    private void execute(EventPlayer story,Cue cue) {
        if(cue.pose!=null){new AnimateCommand("emily",cue.pose,true).start(story);return;}
        if(cue.glow!=null){glowColor=Integer.parseInt(cue.glow,16);glowAt=cue.ms;holdGlow=cue.hold;return;}
        switch(cue.action) {
            case "front" -> {
                var actor=story.getActor("emily");
                actor.setYRot(0);actor.setYHeadRot(0);actor.setYBodyRot(0);
            }
            case "jump" -> story.startActorMotion("emily",new JumpCommand("emily",.42));
            case "pulse" -> pulseAt=cue.ms;
            case "parrot" -> EmilyRescuedParrot.respond();
            case "lights" -> lightsAt=cue.ms;
            default -> throw new IllegalArgumentException("Unknown Emily dance cue "+cue.action);
        }
    }
    @Override public boolean isComplete(){return finished;}

    private static boolean visible(EventPlayer story) {
        return story.isRunning() && ID.equals(story.currentEvent().id()) && story.getActor("emily")!=null;
    }
    private static EmilyDancePerformance playing(EventPlayer story) {
        return current!=null && current.emily.equals(story.getActor("emily").getUUID())?current:null;
    }
    private double elapsed(EventPlayer story,float partial){return (story.presentationTick()+partial-start)*50;}

    @EventBusSubscriber(modid=StardewCraft.MODID,bus=EventBusSubscriber.Bus.MOD,value=Dist.CLIENT)
    public static final class Assets {
        @SubscribeEvent public static void register(ModelEvent.RegisterAdditional e) { e.register(BOX); }
    }
    @SubscribeEvent public static void renderDeck(RenderLevelStageEvent e) {
        var story=EventPlayer.get();
        if(e.getStage()!=RenderLevelStageEvent.Stage.AFTER_ENTITIES || !visible(story))return;
        var mc=Minecraft.getInstance();var cam=e.getCamera().getPosition();var p=e.getPoseStack();
        var show=playing(story);
        double pulse=1;
        if(show!=null && show.pulseAt>=0) {
            double ms=show.elapsed(story,e.getPartialTick().getGameTimeDeltaPartialTick(false))-show.pulseAt;
            pulse+=.065*(.5-.5*Math.cos(2*Math.PI*ms/420));
        }
        p.pushPose();p.translate(10.3-cam.x,24-cam.y,23.8-cam.z); // clear of bed_2 foot (z<=23.575) and Emily at x 9.14
        p.mulPose(Axis.YP.rotationDegrees(180));p.scale((float)pulse,(float)pulse,(float)pulse);p.translate(-.5,0,-.5);
        var buffers=mc.renderBuffers().bufferSource();
        mc.getBlockRenderer().getModelRenderer().renderModel(p.last(),buffers.getBuffer(Sheets.cutoutBlockSheet()),
                Blocks.AIR.defaultBlockState(),mc.getModelManager().getModel(BOX),1,1,1,LevelRenderer.getLightColor(mc.level,STEREO),
                OverlayTexture.NO_OVERLAY,ModelData.EMPTY,RenderType.cutout());
        p.popPose();buffers.endBatch();
    }

    @SubscribeEvent public static void lights(RenderGuiEvent.Post e) {
        var story=EventPlayer.get();
        if(!visible(story))return;
        var show=playing(story);
        if(show==null || show.lightsAt<0)return;
        var g=e.getGuiGraphics();
        double ms=show.elapsed(story,e.getPartialTick().getGameTimeDeltaPartialTick(false));
        double age=ms-show.lightsAt;
        if(age<0 || age>45000)return;
        int w=Math.round(g.guiWidth()*720F/g.guiHeight());
        g.pose().pushPose();
        float scale=g.guiHeight()/720F;
        g.pose().scale(scale,scale,1);
        try {
            if(show.glowAt>=0) {
                double frames=(ms-show.glowAt)*.06;
                double alpha=show.holdGlow?Math.min(.3,frames*.005):frames<20?frames*.03:Math.max(0,.6-(frames-20)*.01);
                if(alpha>0)g.fill(0,0,w,720,((int)(alpha*255)<<24)|show.glowColor);
            }
            RenderSystem.enableBlend();RenderSystem.defaultBlendFunc();
            show.drawLights(g,w,age);
        } finally {g.flush();RenderSystem.setShaderColor(1,1,1,1);RenderSystem.disableBlend();g.pose().popPose();}
    }
    private void drawLights(GuiGraphics g,int w,double age) {
        for(int col=0;col<5;col++)for(int y=0;y<768;y+=48) {
            double t=age-col*100-y/4.0;
            if(t<0 || t>=42241)continue;
            double x=(col+1)*w/5.-w/7.+Math.sin(2*Math.PI*t/1760)*(128+y/12*4);
            g.blit(LIGHT,(int)x,y-24,72,48,0,0,18,12,18,12);
        }
        for(int i=0;i<flyers.length;i++) {
            Flyer f=flyers[i];
            for(int tail=0;tail<8;tail++) {
                double t=age-14000-i*900-tail*100;
                if(t<0)break;
                int x=(int)(w+f.speed*t*.06);
                if(x < -80)continue;
                int y=(int)(64+f.y*(720-128)+f.range*Math.sin(2*Math.PI*t/f.period));
                int size=(int)(40+(f.pulse?7*(1-Math.cos(2*Math.PI*t/440)):0));
                g.setColor(1,1,1,1-tail*.11F);g.blit(ORB,x,y,size,size,0,0,10,10,10,10);
            }
        }
        g.setColor(1,1,1,1);
        for(int i=0;i<rainbows.length;i++)for(int j=0;j<=16;j++) {
            double t=age-27500-i*880-j*25;
            if(t<0 || t>=834)continue;
            g.setColor(1,1,1,(float)(1-t*.0012));
            g.pose().pushPose();g.pose().translate(rainbows[i]*(w-128),720-j*48,0);g.pose().mulPose(Axis.ZP.rotationDegrees(-90));
            g.blit(RAINBOW,0,0,64,64,0,0,16,16,16,16);g.pose().popPose();
        }
        for(int i=0;i<120;i++) {
            double t=age-27500-i*110;
            if(t<0 || t>=2000)continue;
            double frames=t*.06;
            int size=Math.max(1,(int)(10*(.1+.5*frames-.0085*frames*(frames-1)/2)));
            g.setColor(1,1,1,(float)(1-.002*frames));
            g.blit(BURSTS,(int)(burstX[i]*w),(int)(burstY[i]*720-2*frames),size,size,(i/28)*10,0,10,10,50,10);
        }
        g.setColor(1,1,1,1);
    }
}
