package com.stardew.craft.client.gingerisland;

import com.stardew.craft.port.PortCamera;
import com.mojang.blaze3d.vertex.PoseStack;
import com.stardew.craft.client.npcnative.NativeNpcAssets;
import com.stardew.craft.client.npcnative.NativeNpcModel;
import com.stardew.craft.client.npcnative.NativeNpcPose;
import com.stardew.craft.client.npcnative.NativeNpcPoseRenderer;
import com.stardew.craft.cutscene.runtime.EventPlayer;
import com.stardew.craft.entity.ModEntities;
import com.stardew.craft.gingerisland.FieldOffice;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import com.stardew.craft.port.net.neoforged.fml.common.EventBusSubscriber;
import net.minecraftforge.client.event.EntityRenderersEvent;

import com.stardew.craft.port.PortVertex;
@EventBusSubscriber(modid = "stardewcraft", bus = EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class ProfessorRenderer extends EntityRenderer<FieldOffice> {
    private static final ResourceLocation TEXTURE = new ResourceLocation("stardewcraft","textures/entity/npc_native/safariguy.png");
    private final NativeNpcPoseRenderer geometry = new NativeNpcPoseRenderer();
    private NativeNpcModel model;
    private NativeNpcPose pose;
    private static java.lang.ref.WeakReference<FieldOffice> greetingActor = new java.lang.ref.WeakReference<>(null);
    private static int greetingEnd;
    private static net.minecraft.network.chat.Component greeting;
    public static void welcome(int actor, int index) {
        var level=net.minecraft.client.Minecraft.getInstance().level;
        if(level!=null && level.getEntity(actor) instanceof FieldOffice professor && index>=0 && index<4) {
            greetingActor=new java.lang.ref.WeakReference<>(professor);
            greetingEnd=professor.tickCount+60;
            greeting=net.minecraft.network.chat.Component.translatable("stardewcraft.snail.welcome."+index);
        }
    }
    private final java.util.Map<FieldOffice, com.stardew.craft.client.npcnative.IdleBlinkClock> blinkClocks = new java.util.WeakHashMap<>();

    private ProfessorRenderer(EntityRendererProvider.Context context) { super(context); }

    @SubscribeEvent public static void register(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(ModEntities.FIELD_PROFESSOR.get(),ProfessorRenderer::new);
    }

    @Override public ResourceLocation getTextureLocation(FieldOffice actor) { return TEXTURE; }

    @Override public boolean shouldRender(FieldOffice actor, Frustum view, double x, double y, double z) {
        var story = EventPlayer.get();
        if (story.isRunning() && story.currentEvent() != null
                && (FieldOffice.INTRO.equals(story.currentEvent().id()) || "ginger_field_office_finale".equals(story.currentEvent().id()))) return false;
        return actor.shouldRender(x,y,z) && view.isVisible(actor.getBoundingBox().expandTowards(-5,1,-5).inflate(2));
    }

    private static final ResourceLocation CURSORS = new ResourceLocation("stardewcraft", "textures/gui/cursors2.png");

    private void surveyMark(FieldOffice entity, float partial, PoseStack stack, MultiBufferSource buffers, int light) {
        stack.pushPose();
        stack.translate(180.52-entity.getX(),47.12-entity.getY()+.04*Math.sin((entity.tickCount+partial)/5),1813.88-entity.getZ());
        stack.mulPose(PortCamera.cameraOrientation(entityRenderDispatcher));
        var vertices = buffers.getBuffer(net.minecraft.client.renderer.RenderType.entityCutoutNoCull(CURSORS));
        var pose = stack.last().pose();
        float u = 220f/256, v = 160f/320, right = 223f/256, bottom = 168f/320;
        int overlay = net.minecraft.client.renderer.texture.OverlayTexture.NO_OVERLAY;
        PortVertex.of(vertices).addVertex(pose,-.09375f,.25f,0).setColor(-1).setUv(u,v).setOverlay(overlay).setLight(light).setNormal(0,0,1).endVertex();
        PortVertex.of(vertices).addVertex(pose,.09375f,.25f,0).setColor(-1).setUv(right,v).setOverlay(overlay).setLight(light).setNormal(0,0,1).endVertex();
        PortVertex.of(vertices).addVertex(pose,.09375f,-.25f,0).setColor(-1).setUv(right,bottom).setOverlay(overlay).setLight(light).setNormal(0,0,1).endVertex();
        PortVertex.of(vertices).addVertex(pose,-.09375f,-.25f,0).setColor(-1).setUv(u,bottom).setOverlay(overlay).setLight(light).setNormal(0,0,1).endVertex();
        stack.popPose();
    }

    @Override public void render(FieldOffice actor, float yaw, float partialTick, PoseStack stack, MultiBufferSource buffers, int light) {
        var current = NativeNpcAssets.model("safariguy");
        if (current == null) return;
        if (current != model) { model = current; pose = new NativeNpcPose(current); blinkClocks.clear(); }
        pose.reset();
        double seconds = (actor.tickCount + partialTick) / 20.0;
        pose.apply("animation.safariguy.idle",seconds);
        double blink = blinkClocks.computeIfAbsent(actor,
                npc -> new com.stardew.craft.client.npcnative.IdleBlinkClock(npc.getUUID(), current.profile())).sample(seconds);
        if (blink >= 0) pose.apply("animation.safariguy.blink", blink);
        geometry.render(actor,stack,buffers,light,model,pose,actor.getYRot());
        if (actor.surveyAvailable()) surveyMark(actor,partialTick,stack,buffers,light);
        if (actor==greetingActor.get() && actor.tickCount<greetingEnd && buffers instanceof MultiBufferSource.BufferSource batch) {
            stack.pushPose();
            stack.translate(0,2.15,0);
            stack.mulPose(PortCamera.cameraOrientation(entityRenderDispatcher));
            stack.scale(.0125f,-.0125f,.0125f);
            com.stardew.craft.client.render.CutsceneTextAboveHeadRenderer.renderBubble(stack,batch,greeting,Math.min(1,(greetingEnd-actor.tickCount)/5f));
            stack.popPose();
        }
    }
}
