package com.stardew.craft.client.gingerisland;

import com.mojang.blaze3d.vertex.PoseStack;
import com.stardew.craft.client.npcnative.*;
import com.stardew.craft.entity.ModEntities;
import com.stardew.craft.gingerisland.VolcanoMerchantEntity;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import com.stardew.craft.port.net.neoforged.fml.common.EventBusSubscriber;
import net.minecraftforge.client.event.EntityRenderersEvent;

@EventBusSubscriber(modid = "stardewcraft", bus = EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class VolcanoMerchantRenderer extends EntityRenderer<VolcanoMerchantEntity> {
    private final NativeNpcPoseRenderer geometry = new NativeNpcPoseRenderer();
    private NativeNpcModel model;
    private NativeNpcPose pose;
    private IdleBlinkClock blink;

    public VolcanoMerchantRenderer(EntityRendererProvider.Context context) {
        super(context);
        shadowRadius = .3F;
    }

    @SubscribeEvent public static void register(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(ModEntities.VOLCANO_MERCHANT.get(), VolcanoMerchantRenderer::new);
    }

    @Override public ResourceLocation getTextureLocation(VolcanoMerchantEntity merchant) {
        return new ResourceLocation(NativeNpcAssets.model("volcano_merchant").texture());
    }

    @Override public void render(VolcanoMerchantEntity merchant, float yaw, float partial, PoseStack stack,
                                 MultiBufferSource buffers, int light) {
        var current = NativeNpcAssets.model("volcano_merchant");
        if (model != current) {
            model = current;
            pose = new NativeNpcPose(model);
            blink = new IdleBlinkClock(merchant.getUUID(), model.profile());
        }
        double seconds = (merchant.tickCount + partial) / 20.0;
        pose.reset();
        pose.apply("animation.volcano_merchant.idle", seconds + blink.idleOffset());
        double clipTime = blink.sample(seconds);
        if (clipTime >= 0) pose.apply("animation.volcano_merchant.blink", clipTime);
        var limits = pose.lookLimits();
        float look = Mth.wrapDegrees(Mth.rotLerp(partial, merchant.yHeadRotO, merchant.yHeadRot));
        pose.addRotation("head", -Mth.clamp(merchant.getViewXRot(partial), -limits.pitch(), limits.pitch()),
                -Mth.clamp(look, -limits.yaw(), limits.yaw()), 0);
        geometry.render(merchant, stack, buffers, light, model, pose, 0);
        super.render(merchant, yaw, partial, stack, buffers, light);
    }
}
