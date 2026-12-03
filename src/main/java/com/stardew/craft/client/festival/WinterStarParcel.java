package com.stardew.craft.client.festival;

import com.google.gson.Gson;
import com.stardew.craft.StardewCraft;
import com.stardew.craft.client.npcnative.NativeNpcModel;
import com.stardew.craft.client.npcnative.NativeNpcPose;
import com.stardew.craft.client.npcnative.NativeNpcPoseRenderer;
import com.stardew.craft.cutscene.runtime.EventPlayer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManagerReloadListener;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterClientReloadListenersEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;

/** The parcel and its animated lid belong to one viewer's gift exchange. */
@EventBusSubscriber(modid = StardewCraft.MODID, value = Dist.CLIENT)
public final class WinterStarParcel {
    public static final Vec3 CENTER = new Vec3(2.5, 64, 11.5);
    private static final NativeNpcPoseRenderer RENDERER = new NativeNpcPoseRenderer();
    private static NativeNpcModel model;
    private static NativeNpcPose pose;
    private static boolean visible;
    private static int openedAt = -1;

    private WinterStarParcel() {}

    @EventBusSubscriber(modid = StardewCraft.MODID, bus = EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
    public static final class Assets {
        @SubscribeEvent public static void register(RegisterClientReloadListenersEvent event) {
            event.registerReloadListener((ResourceManagerReloadListener) resources -> {
                var id = ResourceLocation.fromNamespaceAndPath(StardewCraft.MODID, "event_native/winter_star/parcel.json");
                try (var reader = resources.getResourceOrThrow(id).openAsReader()) {
                    model = new Gson().fromJson(reader, NativeNpcModel.class);
                    resources.getResourceOrThrow(ResourceLocation.parse(model.texture()));
                    pose = new NativeNpcPose(model);
                } catch (java.io.IOException e) {
                    throw new IllegalStateException("Cannot load Winter Star exchange parcel", e);
                }
            });
        }
    }

    public static void place() { visible = true; openedAt = -1; }
    public static void open(int tick) { openedAt = tick; }
    public static void clear() { visible = false; openedAt = -1; }

    @SubscribeEvent public static void render(RenderLevelStageEvent event) {
        if (!visible || model == null || event.getStage() != RenderLevelStageEvent.Stage.AFTER_ENTITIES) return;
        var mc = Minecraft.getInstance();
        if (mc.level == null) return;
        var camera = event.getCamera().getPosition();
        var stack = event.getPoseStack();
        var buffers = mc.renderBuffers().bufferSource();
        pose.reset();
        if (openedAt >= 0) {
            double elapsed = EventPlayer.get().presentationTick() - openedAt
                    + event.getPartialTick().getGameTimeDeltaPartialTick(false);
            pose.apply("open", elapsed / 20);
        }
        stack.pushPose();
        stack.translate(CENTER.x - .5 - camera.x, CENTER.y - camera.y, CENTER.z - .5 - camera.z);
        stack.scale(1F / 16, 1F / 16, 1F / 16);
        RENDERER.renderGeometry(stack, buffers, LevelRenderer.getLightColor(mc.level, BlockPos.containing(CENTER)), model, pose);
        stack.popPose();
    }
}
