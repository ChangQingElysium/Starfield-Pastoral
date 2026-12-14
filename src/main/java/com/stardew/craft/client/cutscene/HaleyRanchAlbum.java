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
    // Taken inside the open bay of Marnie's barn, behind the two arches: fenced windows on the north wall.
    private static final Shot[] SHOTS = {
            new Shot("group",new Mark(-77.65,14.46,-88),new Mark(-75.64,14.52,6),new Mark(-74.45,14.45,4),
                    new Mark(-78.35,12.30,10),-76.01,67.80,19.70,180f,9f,68),
            new Shot("nuzzle",new Mark(-77.05,14.32,-78),new Mark(-75.58,14.46,72),new Mark(-74.19,14.12,75),
                    new Mark(-78.05,12.75,-21),-75.89,67.80,19.70,180f,9f,68),
            new Shot("ride",new Mark(-76.14,14.72,3),new Mark(-76.14,14.62,3),new Mark(-74.63,14.37,68),
                    new Mark(-79.92,12.60,-12),-75.83,67.80,19.70,180f,9f,68),
            new Shot("toss",new Mark(-77.65,14.52,-70),new Mark(-76.24,14.56,26),new Mark(-73.60,14.26,35),
                    new Mark(-71.78,12.60,83),-75.98,67.80,19.70,180f,9f,68)
    };
    private static final double ALBUM_COW_SCALE=1.05;
    private static final Print[] prints = new Print[4];
    private static int age, index = -1;
    private static boolean active;
    private static final int FLOOR=64;
    private static final String[] SUBJECTS = {"haley","fake_player","near_cow","far_cow","ranch_right_cow"};

    private HaleyRanchAlbum() {}

    static void start() {
        clear();
        new com.stardew.craft.cutscene.command.SpawnActorCommand("ranch_right_cow","ranch_cow",
                -72.78,FLOOR,13.52,false,8).start(EventPlayer.get());
        for (String tag:SUBJECTS) {
            Mob actor=EventPlayer.get().getActor(tag);
            actor.setNoGravity(true);
            // The v2 cow is larger than the rig these prints were staged for. Keep it about Haley's chest height.
            if (tag.endsWith("cow")) {
                var scale=actor.getAttribute(com.stardew.craft.port.PortAttributes.SCALE.get());
                if (scale!=null) scale.setBaseValue(ALBUM_COW_SCALE);
            }
        }
        // The farmer poses empty-handed in every original print.
        EventPlayer.get().getActor("fake_player").setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND,net.minecraft.world.item.ItemStack.EMPTY);
        active = true;
        tick(0);
    }

    static void clear() {
        active = false;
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
            scene.getActor("far_cow").setInvisible(index>=1);
            scene.getActor("ranch_right_cow").setInvisible(index>=2);
            if (index<2) {
                Mark edge=index==0 ? new Mark(-72.65,13.22,17) : new Mark(-72.15,15.05,58);
                seat(scene,"ranch_right_cow",edge,edge.x,FLOOR);
            }
            EventCameraController.setPosition(shot.cameraX,shot.cameraY,shot.cameraZ,shot.yaw,shot.pitch);
            ((EventActorEntity)scene.getActor("haley")).setCustomAnimation("ranch_"+shot.clip,false);
        }
        int take=now-index*100;
        if (take>21) return;
        double progress=Mth.smoothstep(com.stardew.craft.port.PortJava.clamp(take/19.0,0,1));
        double haleyX=shot.haley.x, haleyY=FLOOR, cowX=shot.cow.x;
        if (index==1) cowX-=.34*(1-progress);
        if (index==2) haleyY+=.39;
        if (index==3) {
            double kick=Mth.smoothstep(com.stardew.craft.port.PortJava.clamp((take-5)/14.0,0,1));
            haleyX+=.47*kick;
            haleyY+=.64*kick;
            cowX-=.19*kick;
        }
        seat(scene,"near_cow",shot.cow,cowX,FLOOR);
        seat(scene,"far_cow",shot.extra,shot.extra.x,FLOOR);
        seat(scene,"haley",shot.haley,haleyX,haleyY);
        seat(scene,"fake_player",shot.farmer,shot.farmer.x,FLOOR);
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
            RanchSunShadow.render(event,EventPlayer.get(),SUBJECTS,age,FLOOR);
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
            // Looking across at Haley.
            case 0 -> {
                turn(pose,0,-14*t,0,"neck");
                turn(pose,4*t,-10*t,-4*t,"head");
            }
            // Head lowered into Haley's hand.
            case 1 -> {
                turn(pose,22*t,-6*t,0,"neck");
                turn(pose,10*t,-8*t,10*t,"head");
                turn(pose,0,0,22*t,"earr","ear_right");
                turn(pose,0,0,-14*t,"earl","ear_left");
            }
            // Standing square to the camera under its rider.
            case 2 -> {
                turn(pose,-6*t,0,0,"neck");
                turn(pose,-6*t,-4*t,0,"head");
            }
            // Bucking: weight on the forelegs, hind legs kicked up and back.
            case 3 -> {
                turn(pose,-16*t,0,0,"body");
                turn(pose,26*t,-12*t,0,"neck");
                turn(pose,-10*t,0,0,"head");
                turn(pose,22*t,0,0,"forel","leg_left");
                turn(pose,18*t,0,0,"forer","leg_right");
                turn(pose,-38*t,0,0,"hindl","leg2_left");
                turn(pose,-30*t,0,0,"hindr","leg2_right");
                turn(pose,-48*t,0,0,"tail");
            }
        }
    }

    /** The v2 cow renamed its ears and legs; accept either rig and never fail a frame over a missing bone. */
    private static void turn(com.stardew.craft.client.npcnative.NativeNpcPose pose,double x,double y,double z,String... bones) {
        for (String bone:bones) {
            if (pose.hasBone(bone)) {
                pose.addRotation(bone,x,y,z);
                return;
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
            model.head.xRot=-.06f*reach;
            model.rightArm.xRot=-2.75f*reach;
            model.leftArm.xRot=-2.75f*reach;
            model.rightArm.zRot=.38f*reach;
            model.leftArm.zRot=-.38f*reach;
            model.rightLeg.zRot=.24f*reach;
            model.leftLeg.zRot=-.24f*reach;
        }
        model.hat.copyFrom(model.head);
        model.leftSleeve.copyFrom(model.leftArm);
        model.rightSleeve.copyFrom(model.rightArm);
        model.leftPants.copyFrom(model.leftLeg);
        model.rightPants.copyFrom(model.rightLeg);
    }
}
