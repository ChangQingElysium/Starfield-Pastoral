package com.stardew.craft.client.gingerisland;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.stardew.craft.client.npcnative.NativeNpcAssets;
import com.stardew.craft.client.npcnative.NativeNpcModel;
import com.stardew.craft.client.npcnative.NativeNpcPose;
import com.stardew.craft.client.npcnative.NativeNpcPoseRenderer;
import com.stardew.craft.entity.ModEntities;
import com.stardew.craft.gingerisland.PirateGuest;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import com.stardew.craft.port.net.neoforged.fml.common.EventBusSubscriber;
import net.minecraftforge.client.event.EntityRenderersEvent;

@EventBusSubscriber(modid = "stardewcraft", bus = EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class PirateGuestRenderer<T extends PirateGuest> extends EntityRenderer<T> {
    private final NativeNpcPoseRenderer renderer = new NativeNpcPoseRenderer();
    private NativeNpcModel model;
    private NativeNpcPose pose;

    private final String modelId;
    private final String gesture;
    private final float rotation;
    private final ResourceLocation texture;

    private PirateGuestRenderer(EntityRendererProvider.Context context, String modelId, String gesture, float rotation) {
        super(context);
        this.modelId = modelId;
        this.gesture = gesture;
        this.rotation = rotation;
        this.texture = new ResourceLocation("stardewcraft", "textures/entity/npc_native/" + modelId + ".png");
        shadowRadius = .27F;
    }

    @SubscribeEvent
    public static void register(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(ModEntities.PIRATE_DARTMAN.get(), ctx -> new PirateGuestRenderer<>(ctx, "pirate_dartman", "source_host_gesture", -147));
        event.registerEntityRenderer(ModEntities.PIRATE_BARTENDER.get(), ctx -> new PirateGuestRenderer<>(ctx, "pirate_bartender", "source_bartender_idle", 90));
        event.registerEntityRenderer(ModEntities.PIRATE_GREEN.get(), ctx -> new PirateGuestRenderer<>(ctx, "pirate_green", "source_exchange", -103));
        event.registerEntityRenderer(ModEntities.PIRATE_RED.get(), ctx -> new PirateGuestRenderer<>(ctx, "pirate_red", "source_exchange", 106));
        event.registerEntityRenderer(ModEntities.PIRATE_WELL_DRESSED.get(), ctx -> new PirateGuestRenderer<>(ctx, "pirate_well_dressed", null, 180));
        event.registerEntityRenderer(ModEntities.PIRATE_BLACKGULL.get(), ctx -> new PirateGuestRenderer<>(ctx, "pirate_blackgull", "source_head_dip", 167));
        event.registerEntityRenderer(ModEntities.PIRATE_GRIM.get(), ctx -> new PirateGuestRenderer<>(ctx, "pirate_grim", "source_blink", 172));
        event.registerEntityRenderer(ModEntities.PIRATE_STUPOR.get(), ctx -> new PirateGuestRenderer<>(ctx, "pirate_stupor", "source_drink_and_sway", -153));
    }

    @Override public ResourceLocation getTextureLocation(T entity) {
        return texture;
    }

    @Override public boolean shouldRender(T entity, net.minecraft.client.renderer.culling.Frustum frustum,
                                          double x, double y, double z) {
        return !PirateDartsView.obscuresBoard(entity) && super.shouldRender(entity, frustum, x, y, z);
    }

    @Override public void render(T entity, float yaw, float partialTick, PoseStack stack,
            MultiBufferSource buffers, int light) {
        var current = NativeNpcAssets.model(modelId);
        if (current == null) return;
        if (current != model) {
            model = current;
            pose = new NativeNpcPose(model);
        }
        pose.reset();
        if (gesture != null) pose.apply(gesture, (entity.tickCount + partialTick) / 20.0);
        stack.pushPose();
        stack.mulPose(Axis.YP.rotationDegrees(rotation));
        stack.scale(1F / 16, 1F / 16, 1F / 16);
        renderer.renderGeometry(stack, buffers, light, model, pose);
        stack.popPose();
        super.render(entity, yaw, partialTick, stack, buffers, light);
    }
}
