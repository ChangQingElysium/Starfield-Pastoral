package com.stardew.craft.client.gingerisland;

import com.google.gson.Gson;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.stardew.craft.client.npcnative.NativeNpcModel;
import com.stardew.craft.client.npcnative.NativeNpcPose;
import com.stardew.craft.client.npcnative.NativeNpcPoseRenderer;
import com.stardew.craft.entity.ModEntities;
import com.stardew.craft.gingerisland.NorthMarsupial;
import java.io.IOException;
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

@SuppressWarnings("removal")
@EventBusSubscriber(modid = "stardewcraft", bus = EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class NorthMarsupialRenderer extends EntityRenderer<NorthMarsupial> {
    private static final ResourceLocation TEXTURE = new ResourceLocation("stardewcraft:textures/entity/island_actor_native/north_marsupial.png");
    private static NativeNpcModel model;
    private static NativeNpcPose pose;
    private final NativeNpcPoseRenderer geometry = new NativeNpcPoseRenderer();

    private NorthMarsupialRenderer(EntityRendererProvider.Context ctx) { super(ctx); }

    @SubscribeEvent public static void register(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(ModEntities.NORTH_MARSUPIAL.get(), NorthMarsupialRenderer::new);
    }

    @SubscribeEvent public static void reload(RegisterClientReloadListenersEvent event) {
        event.registerReloadListener((ResourceManagerReloadListener) resources -> {
            var id = new ResourceLocation("stardewcraft:island_actor_native/north_marsupial.json");
            try (var reader = resources.getResourceOrThrow(id).openAsReader()) {
                model = new Gson().fromJson(reader, NativeNpcModel.class);
                resources.getResourceOrThrow(TEXTURE);
                pose = new NativeNpcPose(model);
            } catch (IOException ex) { throw new IllegalStateException("Loading north island marsupial", ex); }
        });
    }

    @Override public ResourceLocation getTextureLocation(NorthMarsupial actor) { return TEXTURE; }

    @Override public void render(NorthMarsupial actor, float yaw, float partial, PoseStack stack, MultiBufferSource buffers, int light) {
        double age = actor.flightAge(partial);
        if (model == null || age >= NorthMarsupial.FLIGHT_TICKS) return;
        var offset = NorthMarsupial.offset(age);
        double turn = com.stardew.craft.port.PortJava.clamp(age / 4, 0, 1);
        double stretch = Math.sin(Math.PI * Math.max(age, 0) / NorthMarsupial.FLIGHT_TICKS);
        pose.reset();
        pose.apply("animation.island_north_marsupial.source_idle", (actor.tickCount + partial) / 20d);
        pose.addRotation("torso", -18 * stretch, 0, 0);
        pose.addRotation("tail", 25 * stretch, 0, 0);
        double shiver = age > 0 && age < 4 ? Math.sin(age * Math.PI) * (1 - age / 4) : 0;
        pose.addRotation("head", 8 * stretch, 0, 3 * shiver);
        stack.pushPose();
        stack.translate(offset.x, offset.y, offset.z);
        stack.mulPose(Axis.YP.rotationDegrees((float)(-140 - 130 * turn * turn * (3 - 2 * turn))));
        stack.scale(1/16F, 1/16F, 1/16F);
        geometry.renderGeometry(stack, buffers, light, model, pose);
        stack.popPose();
    }
}
