package com.stardew.craft.client.monsternative;

import com.google.gson.Gson;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.stardew.craft.client.npcnative.*;
import com.stardew.craft.entity.ModEntities;
import com.stardew.craft.entity.monster.DwarvishSentryEntity;
import net.minecraft.client.renderer.*;
import net.minecraft.client.renderer.entity.*;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManagerReloadListener;
import net.minecraft.util.Mth;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import com.stardew.craft.port.net.neoforged.fml.common.EventBusSubscriber;
import net.minecraftforge.client.event.*;

import com.stardew.craft.port.PortVertex;
@EventBusSubscriber(modid="stardewcraft",bus=EventBusSubscriber.Bus.MOD,value=Dist.CLIENT)
public final class DwarvishSentryRenderer extends EntityRenderer<DwarvishSentryEntity> {
    private static final ResourceLocation TEXTURE=new ResourceLocation("stardewcraft:textures/entity/monster_native/dwarvish_sentry.png");
    private static final ResourceLocation JET=strip("thruster"), BURST=strip("death");
    private static NativeNpcModel model;
    private static NativeNpcPose pose;
    private final NativeNpcPoseRenderer geometry=new NativeNpcPoseRenderer();
    private static ResourceLocation strip(String name) {
        return new ResourceLocation("stardewcraft:textures/block/ginger_island/dwarvish_sentry_"+name+".png");
    }
    public DwarvishSentryRenderer(EntityRendererProvider.Context context) { super(context); shadowRadius=.4F; }
    @SubscribeEvent public static void register(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(ModEntities.DWARVISH_SENTRY.get(),DwarvishSentryRenderer::new);
    }
    @SubscribeEvent public static void reload(RegisterClientReloadListenersEvent event) {
        event.registerReloadListener((ResourceManagerReloadListener)resources->{
            try(var reader=resources.openAsReader(new ResourceLocation("stardewcraft:monster_native/dwarvish_sentry.json"))) {
                var loaded=new Gson().fromJson(reader,NativeNpcModel.class);
                resources.getResourceOrThrow(TEXTURE); resources.getResourceOrThrow(JET); resources.getResourceOrThrow(BURST);
                model=loaded; pose=new NativeNpcPose(loaded);
            } catch(Exception ex){throw new IllegalStateException("Loading Dwarvish Sentry",ex);}
        });
    }
    @Override public ResourceLocation getTextureLocation(DwarvishSentryEntity entity){return TEXTURE;}
    @Override public void render(DwarvishSentryEntity entity,float yaw,float partial,PoseStack stack,MultiBufferSource buffers,int light) {
        if(model==null || entity.isInvisible() || entity.deathTime>=10)return;
        double seconds=(entity.tickCount+partial)/20.;
        stack.pushPose();
        stack.translate(0,-10.75/16,0);
        stack.mulPose(Axis.YP.rotationDegrees(180-Mth.rotLerp(partial,entity.yRotO,entity.getYRot())));
        stack.scale(1/16F,1/16F,1/16F);
        pose.reset();
        boolean dead=entity.deathTime>0;
        pose.apply("animation.dwarvish_sentry."+ (dead?"death":entity.phase()==1?"move":"idle"),
                dead?(entity.deathTime+partial)/20.:seconds);
        if(!dead && entity.hurtTime>0)pose.blend("animation.dwarvish_sentry.hit",(10-entity.hurtTime+partial)/20.,1);
        geometry.renderGeometry(stack,buffers,light,model,pose);
        int frames=dead?7:5;
        int frame=dead?Math.min(6,(int)((entity.deathTime+partial)*50/70)):(int)(seconds/.07)%5;
        float half=dead?8:4, lower=dead?9.75F:2.75F;
        var consumer=buffers.getBuffer(RenderType.entityCutoutNoCull(dead?BURST:JET));
        for(int axis=0;axis<2;axis++) {
            for(int k=0;k<4;k++) {
                boolean right=k==1 || k==2, top=k>=2;
                PortVertex.of(consumer).addVertex(stack.last().pose(),right?half:-half,lower+(top?2*half:0),0)
                        .setColor(-1).setUv((frame+(right?1F:0F))/frames,top?0:1)
                        .setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(stack.last(),0,0,1).endVertex();
            }
            stack.mulPose(Axis.YP.rotationDegrees(90));
        }
        stack.popPose();
        super.render(entity,yaw,partial,stack,buffers,light);
    }
}
