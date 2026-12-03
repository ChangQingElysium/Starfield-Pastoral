package com.stardew.craft.client.cutscene;

import com.mojang.blaze3d.platform.GlStateManager;
import com.stardew.craft.StardewCraft;
import com.stardew.craft.cutscene.runtime.EventActorEntity;
import com.stardew.craft.cutscene.runtime.EventCameraController;
import com.stardew.craft.cutscene.runtime.EventPlayer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Mob;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import com.stardew.craft.port.net.neoforged.fml.common.EventBusSubscriber;
import net.minecraftforge.client.event.RenderGuiEvent;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.client.event.ViewportEvent;
import org.lwjgl.opengl.GL11;

/** Four timed exposures of the actual client world, with an independent negative for each print. */
@EventBusSubscriber(modid = StardewCraft.MODID, value = Dist.CLIENT)
public final class HaleyRanchAlbum {
    private record Mark(double x, double z, float yaw) {}
    private record Shot(String clip, Mark cow, Mark haley, Mark farmer, Mark extra,
                        double cameraX, double cameraY, double cameraZ, float yaw, float pitch, float fov) {}
    private static final Shot[] SHOTS = {
            new Shot("group", new Mark(-82.05,25.96,63),new Mark(-80.34,26.02,6),new Mark(-79.15,25.95,4),
                    new Mark(-85.14,23.39,-22),-80.71,67.80,32.01,178.8f,15.6f,52),
            new Shot("nuzzle",new Mark(-81.56,25.82,-47),new Mark(-80.28,25.96,72),new Mark(-78.89,25.62,75),
                    new Mark(-85.05,23.40,-21),-80.59,67.47,31.48,178.5f,15.2f,50),
            new Shot("ride",new Mark(-80.84,26.22,3),new Mark(-80.84,26.12,3),new Mark(-79.33,25.87,68),
                    new Mark(-84.62,22.81,-12),-80.53,67.78,31.81,179.4f,15.8f,50),
            new Shot("toss",new Mark(-82.00,26.02,69),new Mark(-80.94,26.06,26),new Mark(-78.30,25.76,35),
                    new Mark(-76.48,22.85,83),-80.68,67.73,31.94,179.2f,15.4f,51)
    };
    private static final Print[] prints = new Print[4];
    private static int age, index = -1;
    private static boolean active;
    private static HaleyPhotoBarn barn;
    private static final String[] SUBJECTS = {"haley","fake_player","near_cow","far_cow","ranch_right_cow"};

    private HaleyRanchAlbum() {}

    static void start() {
        clear();
        barn=new HaleyPhotoBarn(Minecraft.getInstance().level);
        new com.stardew.craft.cutscene.command.SpawnActorCommand("ranch_right_cow","ranch_cow",
                -77.48,barn.floor,25.02,false,8).start(EventPlayer.get());
        for (String tag:SUBJECTS) EventPlayer.get().getActor(tag).setNoGravity(true);
        active = true;
        tick(0);
    }

    static void clear() {
        active = false;
        if (barn!=null) {
            barn.close();
            barn=null;
        }
        index = -1;
        var textures = Minecraft.getInstance().getTextureManager();
        for (int i=0;i<prints.length;i++) {
            if (prints[i]!=null) textures.release(prints[i].id);
            prints[i]=null;
        }
        RanchSunShadow.clear();
    }

    static boolean waitingForShutter() {
        return active && index>=0 && age==index*100+20 && (prints[index]==null || !prints[index].fixed);
    }

    static void tick(int now) {
        age=now;
        if (!active || now>=420) return;
        int next = Math.min(3,now/100);
        var scene=EventPlayer.get();
        Shot shot=SHOTS[next];
        if (index!=next) {
            index=next;
            scene.getActor("far_cow").setInvisible(index>=2);
            scene.getActor("ranch_right_cow").setInvisible(index>=2);
            if (index<2) {
                Mark edge=index==0 ? new Mark(-77.35,24.72,17) : new Mark(-78.55,28.05,32);
                seat(scene,"ranch_right_cow",edge,edge.x,barn.floor);
            }
            EventCameraController.setPosition(shot.cameraX,shot.cameraY+barn.floor-64,shot.cameraZ,shot.yaw,shot.pitch);
            ((EventActorEntity)scene.getActor("haley")).setCustomAnimation("ranch_"+shot.clip,false);
        }
        int take=now-index*100;
        if (take>21) return;
        double progress=Mth.smoothstep(com.stardew.craft.port.PortJava.clamp(take/19.0,0,1));
        double haleyX=shot.haley.x, haleyY=barn.floor, cowX=shot.cow.x;
        if (index==1) cowX-=.34*(1-progress);
        if (index==2) haleyY+=.39;
        if (index==3) {
            double kick=Mth.smoothstep(com.stardew.craft.port.PortJava.clamp((take-5)/14.0,0,1));
            haleyX+=.47*kick;
            haleyY+=.64*kick;
            cowX-=.19*kick;
        }
        seat(scene,"near_cow",shot.cow,cowX,barn.floor);
        seat(scene,"far_cow",shot.extra,shot.extra.x,barn.floor);
        seat(scene,"haley",shot.haley,haleyX,haleyY);
        seat(scene,"fake_player",shot.farmer,shot.farmer.x,barn.floor);
    }

    private static void seat(EventPlayer scene,String tag,Mark mark,double x,double y) {
        Mob actor=scene.getActor(tag);
        if (actor==null) return;
        actor.moveTo(x,y,mark.z,mark.yaw,0);
        actor.yBodyRotO=actor.yBodyRot=actor.yHeadRotO=actor.yHeadRot=mark.yaw;
    }

    @SubscribeEvent public static void lens(ViewportEvent.ComputeFov event) {
        if (!active || index<0 || !event.usedConfiguredFov()) return;
        var target=Minecraft.getInstance().getMainRenderTarget();
        double portraitCompensation=Math.max(1,.96*target.viewHeight/Math.max(1,target.viewWidth));
        double halfAngle=Math.toRadians(SHOTS[index].fov*.5);
        event.setFOV(Math.toDegrees(2*Math.atan(Math.tan(halfAngle)*portraitCompensation)));
    }

    @SubscribeEvent public static void shadows(RenderLevelStageEvent event) {
        if (active && index>=0 && age<420 && event.getStage()==RenderLevelStageEvent.Stage.AFTER_ENTITIES) {
            RanchSunShadow.render(event,EventPlayer.get(),SUBJECTS,age,barn.floor);
            barn.water(event);
        }
    }

    // Read before the HUD, paper, fades and letterbox are drawn. No disk I/O during playback.
    @SubscribeEvent public static void expose(RenderGuiEvent.Pre event) {
        if (!active || index<0 || age>=420) return;
        Print print=prints[index];
        if (print!=null && print.fixed) return;
        var mc=Minecraft.getInstance();
        var target=mc.getMainRenderTarget();
        int height=Math.max(1,Math.min(target.viewHeight,target.viewWidth*100/96));
        int width=Math.max(1,height*96/100);
        if (print==null || print.width!=width || print.height!=height) {
            if (print!=null) mc.getTextureManager().release(print.id);
            print=new Print(index,width,height);
            prints[index]=print;
        }
        int bound=GL11.glGetInteger(GL11.GL_TEXTURE_BINDING_2D);
        target.bindWrite(false);
        print.texture.bind();
        GL11.glCopyTexSubImage2D(GL11.GL_TEXTURE_2D,0,0,0,(target.viewWidth-width)/2,(target.viewHeight-height)/2,width,height);
        print.fixed=age>=index*100+20;
        if (print.fixed) print.develop();
        GlStateManager._bindTexture(bound);
    }

    private static final class Print {
        final DynamicTexture texture;
        final ResourceLocation id;
        final int width,height;
        boolean fixed;
        private static final int[][] FILM_CURVE=filmCurve();

        // A gentle warm print curve preserves the real lighting and texture of the captured scene.
        private static int[][] filmCurve() {
            int[][] rgb=new int[3][256];
            for (int v=0;v<256;v++) {
                double mid=Math.sin(Math.PI*v/255);
                rgb[0][v]=Mth.clamp((int)Math.round(v+17*mid),0,255);
                rgb[1][v]=Mth.clamp((int)Math.round(v+8*mid),0,255);
                rgb[2][v]=Mth.clamp((int)Math.round(v-3*mid),0,255);
            }
            return rgb;
        }

        void develop() {
            var pixels=texture.getPixels();
            pixels.downloadTexture(0,true);
            for (int y=0;y<height;y++) for (int x=0;x<width;x++) {
                int p=pixels.getPixelRGBA(x,y);
                pixels.setPixelRGBA(x,y,0xff000000 | FILM_CURVE[2][(p>>16)&255]<<16
                        | FILM_CURVE[1][(p>>8)&255]<<8 | FILM_CURVE[0][p&255]);
            }
            texture.upload();
        }
        Print(int index,int width,int height) {
            this.width=width;
            this.height=height;
            id=new ResourceLocation(StardewCraft.MODID,"dynamic/haley_ranch_print_"+index);
            texture=new DynamicTexture(width,height,false);
            Minecraft.getInstance().getTextureManager().register(id,texture);
            texture.setFilter(true,false);
        }
    }

    static void draw(GuiGraphics g) {
        int width=g.guiWidth(),height=g.guiHeight();
        g.fill(0,0,width,height,0xff100e10);
        if (age>=470) { g.fill(0,0,width,height,0xff000000); return; }
        float scale=Math.min(width/119f,height/138f);
        g.pose().pushPose();
        g.pose().translate(width*.5f-52*scale,height*.5f-62*scale,0);
        g.pose().scale(scale,scale,1);
        for (int i=0;i<=index;i++) {
            Print p=prints[i];
            if (p==null) continue;
            int x=i==1 ? 4 : i==2 ? -6 : 0, y=i==1 ? 4 : i==2 ? -2 : 0;
            g.pose().pushPose();
            g.pose().translate(x,y,i*5);
            g.fill(1,1,105,125,0x770f0c0d);
            g.fill(0,0,104,124,0xfff9f5ea);
            // Framebuffer rows run bottom-up. Flip the UVs while keeping the paper front-facing.
            g.blit(p.id,4,4,96,100,0,p.height,p.width,-p.height,p.width,p.height);
            int flash=age-(i*100+20);
            if (flash>=0 && flash<4) g.fill(4,4,100,104,((4-flash)*22<<24)|0xfff3db);
            g.pose().popPose();
        }
        g.pose().popPose();
        if (age>=420) {
            g.pose().pushPose();
            g.pose().translate(0,0,100);
            g.fill(0,0,width,height,Math.min(255,(age-420)*255/49)<<24);
            g.pose().popPose();
        }
    }

    public static void poseCow(com.stardew.craft.entity.animal.BaseCoopAnimalEntity cow,
                               com.stardew.craft.client.npcnative.NativeNpcPose pose,float partial) {
        if (!active || index<0 || cow!=EventPlayer.get().getActor("near_cow")) return;
        float t=(float)Mth.smoothstep(com.stardew.craft.port.PortJava.clamp((age-index*100+partial)/18,0,1));
        switch (index) {
            case 0 -> pose.addRotation("head",0,-12*t,-3*t);
            case 1 -> {
                pose.addRotation("head",-18*t,7*t,8*t);
                pose.addRotation("ear_right",3*t,0,13*t);
            }
            case 2 -> pose.addRotation("head",-6*t,-5*t,2*t);
            case 3 -> {
                pose.addRotation("body",9*t,0,0);
                pose.addRotation("head",-14*t,6*t,0);
                pose.addRotation("leg_left",24*t,0,0);
                pose.addRotation("leg_right",-17*t,0,0);
                pose.addRotation("leg2_left",-19*t,0,0);
                pose.addRotation("leg2_right",32*t,0,0);
                pose.addRotation("tail",-30*t,0,0);
            }
        }
    }

    static void poseFarmer(PlayerModel<?> model) {
        if (!active || index<0) return;
        float reach=(float)Mth.smoothstep(com.stardew.craft.port.PortJava.clamp((age-index*100)/17.0,0,1));
        model.head.yRot=0;
        if (index==1) model.head.xRot=.16f*reach;
        if (index==2) {
            model.head.xRot=-.10f*reach;
            model.rightArm.xRot=-1.05f*reach;
            model.rightArm.yRot=-.27f*reach;
            model.leftArm.xRot=-.49f*reach;
        } else if (index==3) {
            model.head.xRot=-.10f*reach;
            model.rightArm.xRot=-.52f*reach;
            model.leftArm.xRot=-.32f*reach;
            model.rightArm.zRot=.52f*reach;
            model.leftArm.zRot=-.48f*reach;
            model.rightLeg.zRot=.15f*reach;
            model.leftLeg.zRot=-.15f*reach;
        }
        model.hat.copyFrom(model.head);
        model.leftSleeve.copyFrom(model.leftArm);
        model.rightSleeve.copyFrom(model.rightArm);
        model.leftPants.copyFrom(model.leftLeg);
        model.rightPants.copyFrom(model.rightLeg);
    }
}
