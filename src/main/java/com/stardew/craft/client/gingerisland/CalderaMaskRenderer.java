package com.stardew.craft.client.gingerisland;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.stardew.craft.StardewCraft;
import com.stardew.craft.entity.ModEntities;
import com.stardew.craft.gingerisland.CalderaMaskEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import com.stardew.craft.port.net.neoforged.fml.common.EventBusSubscriber;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.client.event.ModelEvent;

@SuppressWarnings("removal")
@EventBusSubscriber(modid=StardewCraft.MODID, bus=EventBusSubscriber.Bus.MOD, value=Dist.CLIENT)
public final class CalderaMaskRenderer extends EntityRenderer<CalderaMaskEntity> {
    private static final ModelResourceLocation FACE = new ModelResourceLocation(new ResourceLocation(
            StardewCraft.MODID,"block/ginger_island/island_caldera_floating_face"), "standalone");

    public CalderaMaskRenderer(EntityRendererProvider.Context context) { super(context); }
    @SubscribeEvent public static void register(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(ModEntities.CALDERA_MASK.get(),CalderaMaskRenderer::new);
    }
    @SubscribeEvent public static void model(ModelEvent.RegisterAdditional event) { event.register(FACE); }

    @Override public ResourceLocation getTextureLocation(CalderaMaskEntity face) { return TextureAtlas.LOCATION_BLOCKS; }
    @Override public void render(CalderaMaskEntity face,float yaw,float partial,PoseStack pose,MultiBufferSource buffers,int light) {
        var client = Minecraft.getInstance();
        var model = client.getModelManager().getModel(FACE);
        double ticks = face.level().getGameTime() % 50 + partial;
        pose.pushPose();
        pose.mulPose(Axis.YP.rotationDegrees(180));
        pose.translate(-.5,Math.sin(ticks * Math.PI / 25) / 32 - 3.0/16,-.5);
        client.getBlockRenderer().getModelRenderer().renderModel(pose.last(),buffers.getBuffer(RenderType.entityCutout(TextureAtlas.LOCATION_BLOCKS)),
                null,model,1,1,1,light,OverlayTexture.NO_OVERLAY);
        pose.popPose();
        super.render(face,yaw,partial,pose,buffers,light);
    }
}
