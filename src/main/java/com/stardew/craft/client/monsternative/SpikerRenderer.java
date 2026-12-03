package com.stardew.craft.client.monsternative;

import com.google.gson.Gson;
import com.mojang.blaze3d.vertex.PoseStack;
import com.stardew.craft.client.npcnative.*;
import com.stardew.craft.entity.ModEntities;
import com.stardew.craft.entity.monster.SpikerEntity;
import net.minecraft.client.renderer.*;
import net.minecraft.client.renderer.entity.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManagerReloadListener;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import com.stardew.craft.port.net.neoforged.fml.common.EventBusSubscriber;
import net.minecraftforge.client.event.*;

@EventBusSubscriber(modid="stardewcraft",bus=EventBusSubscriber.Bus.MOD,value=Dist.CLIENT)
public final class SpikerRenderer extends EntityRenderer<SpikerEntity> {
    private static final ResourceLocation TEXTURE=new ResourceLocation("stardewcraft:textures/entity/monster_native/spiker.png");
    private static NativeNpcModel model;
    private static NativeNpcPose pose;
    private final NativeNpcPoseRenderer geometry=new NativeNpcPoseRenderer();
    public SpikerRenderer(EntityRendererProvider.Context context) { super(context); shadowRadius=.4F; }
    @SubscribeEvent public static void register(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(ModEntities.SPIKER.get(),SpikerRenderer::new);
    }
    @SubscribeEvent public static void reload(RegisterClientReloadListenersEvent event) {
        event.registerReloadListener((ResourceManagerReloadListener)resources->{
            try(var reader=resources.openAsReader(new ResourceLocation("stardewcraft:monster_native/spiker.json"))) {
                var loaded=new Gson().fromJson(reader,NativeNpcModel.class);
                resources.getResourceOrThrow(TEXTURE);
                model=loaded; pose=new NativeNpcPose(loaded);
            } catch(Exception ex){throw new IllegalStateException("Loading Spiker",ex);}
        });
    }
    @Override public ResourceLocation getTextureLocation(SpikerEntity entity){return TEXTURE;}
    @Override public void render(SpikerEntity entity,float yaw,float partial,PoseStack stack,MultiBufferSource buffers,int light) {
        if (model == null || entity.isInvisible()) return;
        stack.pushPose();
        stack.scale(1/16F,1/16F,1/16F);
        pose.reset();
        geometry.renderGeometry(stack,buffers,light,model,pose);
        stack.popPose();
        super.render(entity,yaw,partial,stack,buffers,light);
    }
}
