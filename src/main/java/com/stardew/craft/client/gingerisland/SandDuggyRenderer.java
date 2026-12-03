package com.stardew.craft.client.gingerisland;

import com.google.gson.Gson;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.stardew.craft.client.npcnative.NativeNpcModel;
import com.stardew.craft.client.npcnative.NativeNpcPose;
import com.stardew.craft.client.npcnative.NativeNpcPoseRenderer;
import com.stardew.craft.entity.ModEntities;
import com.stardew.craft.gingerisland.SandDuggy;
import java.io.IOException;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.ResourceManagerReloadListener;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import com.stardew.craft.port.net.neoforged.fml.common.EventBusSubscriber;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.client.event.RegisterClientReloadListenersEvent;

@EventBusSubscriber(modid="stardewcraft", bus=EventBusSubscriber.Bus.MOD, value=Dist.CLIENT)
public final class SandDuggyRenderer extends EntityRenderer<SandDuggy> {
    private record Appearance(NativeNpcModel model, NativeNpcPose pose, ResourceLocation texture) {
        static Appearance load(ResourceManager resources, String name) throws IOException {
            var id = new ResourceLocation("stardewcraft:island_actor_native/" + name + ".json");
            try (var reader = resources.getResourceOrThrow(id).openAsReader()) {
                var model = new Gson().fromJson(reader, NativeNpcModel.class);
                var texture = new ResourceLocation(model.texture());
                resources.getResourceOrThrow(texture);
                return new Appearance(model, new NativeNpcPose(model), texture);
            }
        }
    }
    private static Appearance regular, startled;
    private final NativeNpcPoseRenderer geometry = new NativeNpcPoseRenderer();
    private SandDuggyRenderer(EntityRendererProvider.Context context) { super(context); }

    @SubscribeEvent public static void register(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(ModEntities.SAND_DUGGY.get(), SandDuggyRenderer::new);
    }
    @SubscribeEvent public static void reload(RegisterClientReloadListenersEvent event) {
        event.registerReloadListener((ResourceManagerReloadListener) resources -> {
            try {
                regular = Appearance.load(resources, "sand_duggy");
                startled = Appearance.load(resources, "sand_duggy_whacked");
            } catch (IOException e) { throw new IllegalStateException("Loading beach Sand Duggy", e); }
        });
    }
    @Override public ResourceLocation getTextureLocation(SandDuggy actor) {
        return (actor.motion() == SandDuggy.Motion.HIT ? startled : regular).texture();
    }
    @Override public boolean shouldRender(SandDuggy actor, Frustum frustum, double x, double y, double z) {
        return actor.shouldRender(x,y,z) && frustum.isVisible(new AABB(actor.hole().above()).inflate(2));
    }
    @Override public void render(SandDuggy actor, float yaw, float partial, PoseStack stack, MultiBufferSource buffers, int light) {
        var motion = actor.motion();
        if (motion == SandDuggy.Motion.HIDDEN) return;
        var asset = motion == SandDuggy.Motion.HIT ? startled : regular;
        if (asset == null) return;
        var pose = asset.pose();
        var pos = actor.hole().above();
        var age = actor.age(partial);
        float opacity = 1;
        pose.reset();
        stack.pushPose();
        stack.translate(pos.getX()+.5-actor.getX(), pos.getY()-actor.getY(), pos.getZ()+.5-actor.getZ());
        stack.scale(1/16F, 1/16F, 1/16F);
        switch (motion) {
            case RISE -> pose.apply("dig_up", age);
            case IDLE -> pose.apply("source_idle", age);
            case DIVE -> {
                if (age < actor.lead()) pose.apply("source_idle", actor.lead() - age);
                else pose.apply("dig_down", age - actor.lead());
            }
            case HIT -> {
                pose.apply("whacked_bounce", age);
                // Turn around the translated root at each bounce; the trajectory keeps travelling east.
                if ((int)(age / .4) % 2 == 1) {
                    double x = 30 * age;
                    stack.translate(x, 0, 0);
                    stack.mulPose(Axis.YP.rotationDegrees(180));
                    stack.translate(-x, 0, 0);
                }
                opacity = (float)Math.max(0, 1 - age * 1.2);
            }
        }
        geometry.renderGeometry(stack, buffers, LevelRenderer.getLightColor(actor.level(), pos), asset.model(), pose, opacity);
        stack.popPose();
    }
}
