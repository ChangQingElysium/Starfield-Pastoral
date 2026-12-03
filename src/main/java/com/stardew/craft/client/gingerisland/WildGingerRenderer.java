package com.stardew.craft.client.gingerisland;

import com.google.gson.Gson;
import com.mojang.blaze3d.vertex.PoseStack;
import com.stardew.craft.blockentity.ModBlockEntities;
import com.stardew.craft.client.npcnative.NativeNpcModel;
import com.stardew.craft.client.npcnative.NativeNpcPose;
import com.stardew.craft.client.npcnative.NativeNpcPoseRenderer;
import com.stardew.craft.gingerisland.WildGingerBlock.Plant;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManagerReloadListener;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import com.stardew.craft.port.net.neoforged.fml.common.EventBusSubscriber;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.client.event.RegisterClientReloadListenersEvent;

import java.io.IOException;

@EventBusSubscriber(modid = "stardewcraft", bus = EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class WildGingerRenderer implements BlockEntityRenderer<Plant> {
    private static final ResourceLocation MODEL = new ResourceLocation("stardewcraft",
            "island_actor_native/wild_ginger.json");
    private static volatile NativeNpcModel model;
    private final NativeNpcPoseRenderer geometry = new NativeNpcPoseRenderer();
    private NativeNpcModel currentModel;
    private NativeNpcPose pose;

    @SubscribeEvent
    public static void register(EntityRenderersEvent.RegisterRenderers event) {
        event.registerBlockEntityRenderer(ModBlockEntities.WILD_GINGER.get(), context -> new WildGingerRenderer());
    }

    @SubscribeEvent
    public static void reload(RegisterClientReloadListenersEvent event) {
        event.registerReloadListener((ResourceManagerReloadListener) resources -> {
            try (var reader = resources.getResourceOrThrow(MODEL).openAsReader()) {
                var loaded = new Gson().fromJson(reader, NativeNpcModel.class);
                resources.getResourceOrThrow(new ResourceLocation(loaded.texture()));
                model = loaded;
            } catch (IOException error) {
                throw new IllegalStateException("Cannot load the wild ginger model", error);
            }
        });
    }

    @Override public void render(Plant plant, float partial, PoseStack stack, MultiBufferSource buffers, int light, int overlay) {
        var asset = model;
        var level = plant.getLevel();
        if (asset == null || level == null) return;
        if (asset != currentModel) {
            currentModel = asset;
            pose = new NativeNpcPose(asset);
        }
        double seconds = (Math.floorMod(level.getGameTime(), 16) + partial) / 20;
        pose.reset();
        pose.apply("animation.wild_ginger.sway", seconds);
        stack.pushPose();
        stack.translate(.5, 0, .5);
        stack.scale(1F / 16, 1F / 16, 1F / 16);
        geometry.renderGeometry(stack, buffers, light, asset, pose);
        stack.popPose();
    }
}
