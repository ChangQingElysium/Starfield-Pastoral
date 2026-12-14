package com.stardew.craft.client.gingerisland;

import com.stardew.craft.port.PortCamera;
import com.mojang.blaze3d.vertex.PoseStack;
import com.stardew.craft.client.gui.common.StardewConfirmDialogScreen;
import com.stardew.craft.client.gui.common.StardewQuestionDialogSpec;
import com.stardew.craft.gingerisland.GoldenJojaParrot;
import com.stardew.craft.gingerisland.WillyDockNetwork;
import java.lang.ref.WeakReference;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import com.stardew.craft.port.net.neoforged.fml.common.EventBusSubscriber;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import com.stardew.craft.port.net.neoforged.neoforge.network.PacketDistributor;

import com.stardew.craft.port.PortVertex;
@EventBusSubscriber(modid="stardewcraft",value=Dist.CLIENT)
public final class GoldenParrotView {
    static HutActors.Actor bird;
    private static WeakReference<ClientLevel> world=new WeakReference<>(null);
    private static long expires,squawk=-100;
    private static boolean ordered;
    private static final ResourceLocation BUBBLE=new ResourceLocation("stardewcraft:textures/gui/cursors.png");
    private static final ResourceLocation GOLD=new ResourceLocation("stardewcraft:textures/gui/cursors_1_6.png");
    private GoldenParrotView() {}

    public static void open(GoldenJojaParrot.Question q) {
        var mc=Minecraft.getInstance();
        if (mc.player==null) return;
        char separator=switch(mc.getLanguageManager().getSelected().split("_")[0]) {
            case "es","pt","de","hu" -> '.';
            case "ru" -> ' ';
            default -> ',';
        };
        String amount=String.format(Locale.US,"%,d",q.price()).replace(',',separator);
        mc.setScreen(StardewConfirmDialogScreen.createQuestionDialog(StardewQuestionDialogSpec.of(
                Component.translatable(q.confirm() ? "ginger.joja_parrot.sure":"ginger.joja_parrot.ask"),
                List.of(Component.translatable("ginger.joja_parrot.yes",amount),Component.translatable("gui.no")),
                i->{ if (i==0) PacketDistributor.sendToServer(new WillyDockNetwork.Accept(q.token())); },-1)).withTypedQuestion());
    }

    public static void sync(GoldenJojaParrot.Presence p) {
        var level=Minecraft.getInstance().level;
        world=new WeakReference<>(p.visible() ? level : null);
        if (level==null) return;
        ordered=p.ordered();
        expires=level.getGameTime()+40;
        if (p.squawk()) squawk=level.getGameTime();
    }
    static boolean aims(Player player) {
        return world.get()==player.level() && expires>=player.level().getGameTime() && GoldenJojaParrot.aims(player);
    }

    @SubscribeEvent public static void draw(RenderLevelStageEvent event) {
        if (event.getStage()!=RenderLevelStageEvent.Stage.AFTER_ENTITIES || bird==null) return;
        var mc=Minecraft.getInstance();
        var level=mc.level;
        if (level==null || mc.player==null) return;
        // Island instances hold the perch shifted by the local player's site.
        var offset=com.stardew.craft.gingerisland.IslandInstanceSlots.translation(level,mc.player.blockPosition());
        var perch=GoldenJojaParrot.PERCH.offset(offset);
        var camera=event.getCamera().getPosition();
        if (world.get()!=level || expires<level.getGameTime()
                || !perch.closerToCenterThan(camera,40) || !GoldenJojaParrot.intact(level,offset)) return;
        var pose=event.getPoseStack();
        var buffers=mc.renderBuffers().bufferSource();
        double time=level.getGameTime()+event.getPartialTick();
        double age=time-squawk;
        int light=LevelRenderer.getLightColor(level,perch.above(2));
        pose.pushPose();
        pose.translate(perch.getX()+.5-camera.x,perch.getY()-camera.y,perch.getZ()+.5-camera.z);
        boolean calling=age>=0 && age<10;
        ParrotConstruction.drawBird(bird,pose,buffers,light,0,26/16d,0,180,
                calling ? "squawk":"perched_idle",calling ? age/20:time/20,1);
        if (!ordered && mc.player!=null && perch.closerToCenterThan(mc.player.position(),4)) {
            pose.translate(0,2.84+.025*Math.sin(time/5),0);
            pose.mulPose(PortCamera.rotation(event.getCamera()));
            sprite(pose,buffers,BUBBLE,.36f,.432f,0,141/704f,465/2256f,161/704f,489/2256f,192,light);
            pose.translate(0,.05,.012);
            sprite(pose,buffers,GOLD,.288f,.288f,0,131/512f,0,147/512f,16/512f,255,light);
        }
        pose.popPose();
    }
    private static void sprite(PoseStack pose,MultiBufferSource buffers,ResourceLocation tex,float w,float h,float z,
                               float u,float v,float u1,float v1,int alpha,int light) {
        var vertices=buffers.getBuffer(RenderType.entityTranslucent(tex));
        var matrix=pose.last().pose();
        for (int i=0;i<4;i++) {
            boolean right=i==1 || i==2, bottom=i>=2;
            PortVertex.of(vertices).addVertex(matrix,right?w:-w,bottom?-h:h,z).setColor(255,255,255,alpha)
                    .setUv(right?u1:u,bottom?v1:v).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(0,0,1).endVertex();
        }
    }
}
