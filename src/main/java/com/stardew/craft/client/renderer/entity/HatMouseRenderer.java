package com.stardew.craft.client.renderer.entity;

import com.google.gson.Gson;
import com.mojang.blaze3d.vertex.PoseStack;
import com.stardew.craft.client.ClientPlayerDataCache;
import com.stardew.craft.client.npcnative.NativeNpcModel;
import com.stardew.craft.client.npcnative.NativeNpcPose;
import com.stardew.craft.client.npcnative.NativeNpcPoseRenderer;
import com.stardew.craft.entity.ModEntities;
import com.stardew.craft.shop.HatMouseEntity;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManagerReloadListener;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import com.stardew.craft.port.net.neoforged.fml.common.EventBusSubscriber;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.client.event.RegisterClientReloadListenersEvent;

import java.io.IOException;
import java.io.UncheckedIOException;

@EventBusSubscriber(modid="stardewcraft", bus=EventBusSubscriber.Bus.MOD, value=Dist.CLIENT)
public final class HatMouseRenderer extends EntityRenderer<HatMouseEntity> {
    private static final ResourceLocation MODEL = new ResourceLocation("stardewcraft:native_models/entity/hat_mouse.json");
    private static final ResourceLocation TEXTURE = new ResourceLocation("stardewcraft:textures/entity/hat_mouse.png");
    private static volatile NativeNpcModel model;
    private final NativeNpcPoseRenderer geometry = new NativeNpcPoseRenderer();
    private NativeNpcModel current;
    private NativeNpcPose pose;

    public HatMouseRenderer(EntityRendererProvider.Context context) { super(context); }

    @SubscribeEvent public static void register(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(ModEntities.HAT_MOUSE.get(), HatMouseRenderer::new);
    }

    @SubscribeEvent public static void reload(RegisterClientReloadListenersEvent event) {
        event.registerReloadListener((ResourceManagerReloadListener) resources -> {
            try (var reader = resources.getResourceOrThrow(MODEL).openAsReader()) {
                model = new Gson().fromJson(reader, NativeNpcModel.class);
            } catch (IOException ex) { throw new UncheckedIOException(ex); }
        });
    }

    public static boolean visible() { return ClientPlayerDataCache.hasStat("hatShopUnlocked"); }
    @Override public ResourceLocation getTextureLocation(HatMouseEntity mouse) { return TEXTURE; }

    @Override public void render(HatMouseEntity mouse, float yaw, float partial, PoseStack stack,
                                 MultiBufferSource buffers, int light) {
        if (!visible() || model == null) return;
        if (current != model) { current = model; pose = new NativeNpcPose(current); }
        double seconds = (mouse.level().getGameTime() + partial) / 20.0;
        pose.reset();
        pose.apply("idle", seconds);
        double blink = seconds % 5.75;
        if (blink < .20) pose.apply("blink", blink);
        double twitch = (seconds + 2.3) % 9.8;
        if (twitch < .475) pose.apply("ear_twitch", twitch);
        stack.pushPose();
        float scale = HatMouseEntity.MODEL_SCALE;
        stack.scale(scale, scale, scale);
        geometry.render(mouse, stack, buffers, light, current, pose, 0);
        stack.popPose();
    }
}
