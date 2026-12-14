package com.stardew.craft.client.gingerisland;

import com.mojang.blaze3d.vertex.PoseStack;
import com.stardew.craft.client.gui.common.StardewConfirmDialogScreen;
import com.stardew.craft.client.gui.common.StardewQuestionDialogSpec;
import com.stardew.craft.gingerisland.ParrotExpress;
import java.lang.ref.WeakReference;
import java.util.ArrayList;
import java.util.Locale;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import com.stardew.craft.port.net.neoforged.fml.common.EventBusSubscriber;
import com.stardew.craft.port.net.neoforged.neoforge.client.event.ClientTickEvent;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.client.event.RenderPlayerEvent;
import com.stardew.craft.port.net.neoforged.neoforge.network.PacketDistributor;

import com.stardew.craft.port.PortVertex;
@EventBusSubscriber(modid="stardewcraft", value=Dist.CLIENT)
public final class ParrotExpressView {
    private static WeakReference<ClientLevel> world = new WeakReference<>(null);
    private static long expires;
    private static volatile ParrotExpress.Stop origin;
    private static long start;
    private ParrotExpressView() {}

    public static void service(boolean operating) {
        var level = Minecraft.getInstance().level;
        world = new WeakReference<>(operating ? level : null);
        if (level != null) expires = level.getGameTime() + 45;
    }

    public static void menu(ParrotExpress.Menu offer) {
        var mc=Minecraft.getInstance();
        if (mc.screen!=null || mc.player==null) return;
        var stops=new ArrayList<ParrotExpress.Stop>();
        var labels=new ArrayList<Component>();
        for (var stop:ParrotExpress.Stop.values()) if ((offer.routes() & (1<<stop.ordinal()))!=0) {
            stops.add(stop);
            labels.add(Component.translatable("ginger.express."+stop.name().toLowerCase(Locale.ROOT)));
        }
        labels.add(Component.translatable("stardewcraft.minecart.cancel"));
        mc.setScreen(StardewConfirmDialogScreen.createQuestionDialog(StardewQuestionDialogSpec.of(
                Component.translatable("ginger.express.question"),labels,index -> {
                    if (index>=0 && index<stops.size()) PacketDistributor.sendToServer(new ParrotExpress.Choice(offer.token(),stops.get(index)));
                },-1)).withTypedQuestion());
    }

    /** Stations on an island instance are shifted by the site of the local player. */
    private static BlockPos root(ParrotExpress.Stop stop) {
        var mc=Minecraft.getInstance();
        if (mc.level==null || mc.player==null) return stop.root;
        return stop.root.offset(com.stardew.craft.gingerisland.IslandInstanceSlots.translation(mc.level,mc.player.blockPosition()));
    }

    public static void departure(ParrotExpress.Departure p) {
        var level=Minecraft.getInstance().level;
        if (level==null) return;
        if (p.start()<0) { end(); return; }
        service(true);
        start=p.start();
        origin=p.from();
        refresh(level,root(origin));
        VolcanoShortcutInput.setLocked(true,ParrotExpress.ARRIVAL+10);
    }

    private static void refresh(ClientLevel level,BlockPos pos) {
        if (level.hasChunkAt(pos)) {
            Minecraft.getInstance().levelRenderer.setSectionDirty(pos.getX()>>4,pos.getY()>>4,pos.getZ()>>4);
        }
    }
    private static void end() {
        var previous=origin;
        origin=null;
        var level=Minecraft.getInstance().level;
        if (previous!=null && level!=null && level==world.get()) refresh(level,root(previous));
        VolcanoShortcutInput.setLocked(false);
    }
    static boolean departingAt(BlockPos pos) {
        var stop=origin;
        return stop!=null && root(stop).equals(pos);
    }

    @SubscribeEvent public static void tick(ClientTickEvent.Post event) {
        var level=Minecraft.getInstance().level;
        if (origin!=null && (level==null || level!=world.get() || level.getGameTime()>start+ParrotExpress.ARRIVAL+10)) end();
    }

    // The original accelerates by .025 source pixels per frame at 60 fps; one MC block is 16 pixels.
    private static double rise(double ticks,double limit) {
        double frames=Math.max(0,ticks)*3;
        return Math.min(limit, .025*frames*Math.max(0,frames-1)/32.0);
    }
    public static double riderHeight(float partial) {
        var level=Minecraft.getInstance().level;
        return origin!=null && level!=null && level==world.get() ? rise(level.getGameTime()+partial-start-40,8) : 0;
    }
    @SubscribeEvent public static void rider(RenderPlayerEvent.Pre event) {
        if (origin!=null && event.getEntity()==Minecraft.getInstance().player) {
            event.getPoseStack().pushPose();
            event.getPoseStack().translate(0,riderHeight(event.getPartialTick()),0);
        }
    }
    @SubscribeEvent public static void afterRider(RenderPlayerEvent.Post event) {
        if (origin!=null && event.getEntity()==Minecraft.getInstance().player) event.getPoseStack().popPose();
    }

    @SubscribeEvent public static void draw(RenderLevelStageEvent event) {
        if (event.getStage()!=RenderLevelStageEvent.Stage.AFTER_ENTITIES) return;
        var mc=Minecraft.getInstance();
        var level=mc.level;
        if (level==null || world.get()!=level || origin==null && level.getGameTime()>expires) return;
        var bird=ParrotConstruction.parrot(0);
        if (bird==null) return;
        var camera=event.getCamera().getPosition();
        var stack=event.getPoseStack();
        var buffers=mc.renderBuffers().bufferSource();
        float partial=event.getPartialTick();
        double time=level.getGameTime()+partial;
        var offset=mc.player==null ? BlockPos.ZERO
                : com.stardew.craft.gingerisland.IslandInstanceSlots.translation(level,mc.player.blockPosition());
        for (var stop:ParrotExpress.Stop.values()) {
            var root=stop.root.offset(offset);
            if (!root.closerToCenterThan(camera,48) || !stop.present(level,offset)) continue;
            int light=LevelRenderer.getLightColor(level,root.above(4));
            stack.pushPose();
            stack.translate(root.getX()-camera.x,root.getY()-camera.y,root.getZ()-camera.z);
            double age=stop==origin ? time-start : 0;
            if (stop==origin) {
                double shake=age>=30 && age<40 ? .03*Math.sin(age*4) : 0;
                stack.translate(shake,riderHeight(partial),0);
                mc.getBlockRenderer().renderSingleBlock(level.getBlockState(root),stack,buffers,light,OverlayTexture.NO_OVERLAY);
            }
            for (int i=0;i<2;i++) {
                double x=i==0 ? 1-15/16d : 1-33/16d, z=1-23.5/16, y=59/16d;
                double spread=Mth.clamp((age-10)/20,0,1)*(i==0 ? .55 : -.55);
                double h=rise(age-10,43/16d);
                if (h>0) tether(stack,buffers,light,x,y,z,spread,h);
                ParrotConstruction.drawBird(bird,stack,buffers,light,x+spread,y+h,z+Math.abs(spread)*.3,
                        i==0 ? 145 : -145,age>=10 ? "fly_fast":"perched_idle",time/20+i*.71,1);
            }
            stack.popPose();
        }
    }

    private static void tether(PoseStack pose,MultiBufferSource.BufferSource buffers,int light,double x,double y,double z,double dx,double h) {
        var matrix=pose.last().pose();
        for (int axis=0;axis<2;axis++) {
            var vertices=buffers.getBuffer(RenderType.leash());
            for (int k=0;k<=6;k++) {
                float t=k/6f;
                float px=(float)(x+t*dx), pz=(float)(z+t*Math.abs(dx)*.3);
                float py=(float)(y+h*t-.18*Math.sin(Math.PI*t)*(1-h/(43/16d)));
                for (int side=-1;side<=1;side+=2)
                    PortVertex.of(vertices).addVertex(matrix,px+(axis==0 ? side*.017f : 0),py,pz+(axis==1 ? side*.017f : 0))
                            .setColor(145,105,60,255).setLight(light).endVertex();
            }
            buffers.endBatch(RenderType.leash());
        }
    }
}
