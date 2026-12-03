package com.stardew.craft.client.gui;

import com.stardew.craft.client.gui.common.sdv.SdvUi;
import com.stardew.craft.client.gui.common.StardewGuiViewport;
import com.stardew.craft.network.payload.RenovationChoicePayload;
import com.stardew.craft.network.payload.RenovationViewPayload;
import com.stardew.craft.network.payload.RenovationViewPayload.Status;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import com.stardew.craft.port.net.neoforged.fml.common.EventBusSubscriber;
import net.minecraftforge.client.event.RenderGuiEvent;
import net.minecraftforge.client.event.RenderHandEvent;
import net.minecraftforge.client.event.RenderHighlightEvent;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import com.stardew.craft.port.net.neoforged.neoforge.network.PacketDistributor;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.lwjgl.glfw.GLFW;

/** View the customer's actual room. Screen input never changes their physical position at the counter. */
@EventBusSubscriber(modid="stardewcraft",value=Dist.CLIENT)
public final class RenovationScreen extends Screen implements com.stardew.craft.port.PortScreen {
    private final RenovationViewPayload order;
    private final Component instruction;
    private final Component navigation=Component.translatable("stardewcraft.robin.renovation.navigation");
    private final float centerYaw, centerPitch;
    private final Matrix4f inverseView = new Matrix4f();
    private boolean projected, pending, finished, closing, returning, hover;
    private int openedTicks, returnTicks, staffWait, meshWait;
    private float panX, panY;
    private Vec3 viewpoint;
    private Component error;

    private RenovationScreen(RenovationViewPayload order) {
        super(Component.translatable(order.kind().textKey(order.flags())));
        this.order=order;
        viewpoint=order.site().eye();
        instruction=Component.translatable(order.kind().textKey(order.flags())+".placement");
        Vec3 direction=order.site().selection().getCenter().subtract(eye());
        centerYaw=(float)Math.toDegrees(Math.atan2(-direction.x,direction.z));
        centerPitch=(float)-Math.toDegrees(Math.atan2(direction.y,direction.horizontalDistance()));
    }

    public static void receive(RenovationViewPayload p) {
        var mc=Minecraft.getInstance();
        if (p.status()==Status.OPEN && mc.player!=null) {
            mc.setScreen(new RenovationScreen(p));
            return;
        }
        if (!(mc.screen instanceof RenovationScreen s) || !s.order.visit().equals(p.visit())) return;
        s.pending=false;
        switch (p.status()) {
            case RETURN -> { s.returning=true; s.closing=true; }
            case BUILT -> { s.finished=true; s.error=null; }
            case BUSY -> s.error=Component.translatable("stardewcraft.robin.renovation.obstructed");
            case MONEY -> s.error=Component.translatable("stardewcraft.robin.upgrade.money");
            default -> {}
        }
    }

    public boolean viewsHouse() { return !returning; }

    @Override public void tick() {
        if (minecraft.player==null || minecraft.level==null) return;
        if (returning) {
            var body=minecraft.player.blockPosition();
            if (minecraft.level.hasChunkAt(body) && minecraft.levelRenderer.isChunkCompiled(body)) {
                // The entity pairing follows the chunk batch. Give Robin time to appear before
                // revealing the counter, including when the customer never moves on return.
                if (returnTicks==0 && staffWait++<24 && minecraft.level.getEntitiesOfClass(
                        com.stardew.craft.entity.npc.StardewNpcEntity.class,minecraft.player.getBoundingBox().inflate(6),
                        npc -> "robin".equals(npc.getNpcId())).isEmpty()) return;
                if (++returnTicks>=7) minecraft.setScreen(null);
            } else returnTicks=0;
        } else if (projected && (openedTicks>0 || surroundingRoomReady())) {
            openedTicks=Math.min(6,openedTicks+1);
        }
    }

    private boolean surroundingRoomReady() {
        // The lens can compile before the next section through an open doorway arrives.
        // Wait for the nearest ring of room chunks and its visible geometry before fading in.
        var center=new net.minecraft.world.level.ChunkPos(order.site().lens());
        for (int dx=-1;dx<=1;dx++) for (int dz=-1;dz<=1;dz++) {
            if (!minecraft.level.getChunkSource().hasChunk(center.x+dx,center.z+dz)) return false;
        }
        // Animated or modded terrain can keep unrelated meshes queued continuously.
        return minecraft.levelRenderer.hasRenderedAllChunks() || ++meshWait>=40;
    }

    @Override public void onClose() {
        if (finished || closing) return;
        closing=true;
        PacketDistributor.sendToServer(new RenovationChoicePayload(order.visit(),false));
    }

    public Vec3 eye() { return viewpoint; }
    public float yaw() { return centerYaw+panX; }
    public float pitch() { return centerPitch+panY; }
    @Override public boolean isPauseScreen() { return false; }
    @Override public void renderBackground(GuiGraphics g,int x,int y,float partialTick) {}

    @SubscribeEvent public static void hand(RenderHandEvent event) {
        if (Minecraft.getInstance().screen instanceof RenovationScreen) event.setCanceled(true);
    }
    @SubscribeEvent public static void hud(RenderGuiEvent.Pre event) {
        if (Minecraft.getInstance().screen instanceof RenovationScreen) event.setCanceled(true);
    }
    @SubscribeEvent public static void outline(RenderHighlightEvent.Block event) {
        if (Minecraft.getInstance().screen instanceof RenovationScreen) event.setCanceled(true);
    }

    @SubscribeEvent public static void site(RenderLevelStageEvent event) {
        var mc=Minecraft.getInstance();
        if (event.getStage()!=RenderLevelStageEvent.Stage.AFTER_ENTITIES || !(mc.screen instanceof RenovationScreen s)
                || s.returning || mc.level==null || s.eye().distanceToSqr(event.getCamera().getPosition())>.01) return;
        BlockPos cameraPos=BlockPos.containing(s.eye());
        s.projected=mc.level.getChunkSource().hasChunk(cameraPos.getX() >> 4,cameraPos.getZ() >> 4)
                && mc.levelRenderer.isChunkCompiled(cameraPos);
        if (!s.projected) return;
        s.inverseView.set(event.getProjectionMatrix()).mul(event.getPoseStack().last().pose()).invert();
        if (s.finished) return;
        var buffer=mc.renderBuffers().bufferSource();
        var box=s.order.site().selection().inflate(.025).move(s.eye().scale(-1));
        LevelRenderer.renderLineBox(event.getPoseStack(),buffer.getBuffer(RenderType.lines()),box,
                1,s.hover ? 1 : .76f,s.hover ? .65f : .12f,1);
        buffer.endBatch(RenderType.lines());
    }

    private boolean hits(double x,double y) {
        if (!projected || width==0 || height==0) return false;
        var v=StardewGuiViewport.forScreen(this,minecraft.getWindow());
        float nx=(float)(2*(v.x()+x*v.scale())/v.projectedWidth()-1);
        float ny=(float)(1-2*(v.y()+y*v.scale())/v.projectedHeight());
        var far=inverseView.transformProject(new Vector3f(nx,ny,.9f)).normalize();
        var entry=order.site().selection().clip(eye(),eye().add(128*far.x,128*far.y,128*far.z));
        return entry.isPresent() && minecraft.level!=null && minecraft.player!=null
                && clearView(entry.get().subtract(new Vec3(far.x,far.y,far.z).scale(.01)));
    }

    @Override public void render(GuiGraphics g,int mx,int my,float partialTick) {
        if (returning || closing) {
            SdvUi.fade(g,width,height,returning ? 1-returnTicks/7f : 1);
            return;
        }
        if (openedTicks<6) {
            SdvUi.fade(g,width,height,projected ? 1-openedTicks/6f : 1);
            return;
        }
        hover=hits(mx,my);
        if (finished) return;
        var heading=title.copy();
        if (order.price()!=0) heading.append("  ").append(Component.translatable(order.price()>0
                ? "stardewcraft.robin.renovation.price" : "stardewcraft.robin.renovation.refund",Math.abs(order.price())));
        SdvUi.scrollTitle(g,heading,width/2,10,width-24);
        var detail=Component.translatable(order.kind().textKey(order.flags())+".description");
        var small=SdvUi.small();
        var lines=small.split(detail,width-36);
        int y=30;
        for (var line:lines) {
            g.drawString(small,line,(width-small.width(line))/2,y,0xffffffff,true);
            y+=SdvUi.line(small);
        }
        SdvUi.scrollTitle(g,navigation,width/2,height-44,width-24);
        SdvUi.scrollTitle(g,error==null ? instruction : error,width/2,height-22,width-85);
        SdvUi.tile(g,width-32,height-32,47,1);
    }

    private void confirm() {
        if (pending || finished || closing || !projected || openedTicks<6) return;
        pending=true;
        error=null;
        PacketDistributor.sendToServer(new RenovationChoicePayload(order.visit(),true));
    }

    @Override public boolean mouseClicked(double x,double y,int button) {
        if (button!=0 || finished || closing) return false;
        if (SdvUi.inside(x,y,width-32,height-32,16,16)) { onClose(); return true; }
        if (hits(x,y)) { confirm(); return true; }
        return false;
    }

    @Override public boolean mouseDragged(double x,double y,int button,double dx,double dy) {
        if (button!=1 || finished || closing) return false;
        look((float)dx*.25f,(float)dy*.25f);
        return true;
    }

    private void look(float dx,float dy) {
        panX=Mth.wrapDegrees(panX+dx);
        panY=Mth.clamp(centerPitch+panY+dy,-80,80)-centerPitch;
        projected=false;
    }

    private void move(double forward,double right,double vertical) {
        if (openedTicks<6 || minecraft.level==null || minecraft.player==null) return;
        double radians=Math.toRadians(yaw());
        double sin=Math.sin(radians);
        double cos=Math.cos(radians);
        Vec3 target=eye().add(-sin*forward-cos*right,vertical,cos*forward-sin*right);
        if (!order.site().previewBox().deflate(.15).contains(target)) return;
        BlockPos pos=BlockPos.containing(target);
        if (!minecraft.level.getChunkSource().hasChunk(pos.getX() >> 4,pos.getZ() >> 4)) return;
        if (!clearView(target)) return;
        viewpoint=target;
        projected=false;
    }

    private boolean clearView(Vec3 target) {
        return minecraft.level.clip(new ClipContext(eye(),target,ClipContext.Block.COLLIDER,
                ClipContext.Fluid.NONE,minecraft.player)).getType()==HitResult.Type.MISS;
    }

    @Override public boolean keyPressed(int key,int scan,int modifiers) {
        if (finished || closing) return true;
        if (key==GLFW.GLFW_KEY_ENTER || key==GLFW.GLFW_KEY_KP_ENTER) {
            if (hits(width*.5,height*.5)) confirm();
            return true;
        }
        switch(key) {
            case GLFW.GLFW_KEY_LEFT -> look(-3,0);
            case GLFW.GLFW_KEY_RIGHT -> look(3,0);
            case GLFW.GLFW_KEY_UP -> look(0,-3);
            case GLFW.GLFW_KEY_DOWN -> look(0,3);
            case GLFW.GLFW_KEY_W -> move(.5,0,0);
            case GLFW.GLFW_KEY_S -> move(-.5,0,0);
            case GLFW.GLFW_KEY_A -> move(0,-.5,0);
            case GLFW.GLFW_KEY_D -> move(0,.5,0);
            case GLFW.GLFW_KEY_PAGE_UP -> move(0,0,.5);
            case GLFW.GLFW_KEY_PAGE_DOWN -> move(0,0,-.5);
            case GLFW.GLFW_KEY_HOME -> {
                viewpoint=order.site().eye();
                panX=panY=0;
                projected=false;
            }
            default -> { return super.keyPressed(key,scan,modifiers); }
        }
        return true;
    }

    @Override public void removed() {
        if (!closing && !finished && minecraft!=null && minecraft.getConnection()!=null)
            PacketDistributor.sendToServer(new RenovationChoicePayload(order.visit(),false));
    }
}
