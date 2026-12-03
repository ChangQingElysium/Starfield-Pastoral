package com.stardew.craft.client.gingerisland;

import com.google.gson.Gson;
import com.mojang.blaze3d.vertex.PoseStack;
import com.stardew.craft.client.npcnative.NativeNpcModel;
import com.stardew.craft.client.npcnative.NativeNpcPose;
import com.stardew.craft.client.npcnative.NativeNpcPoseRenderer;
import com.stardew.craft.entity.ModEntities;
import com.stardew.craft.gingerisland.GemBird;
import com.stardew.craft.gingerisland.GingerIslandStateDecorBlock.Gem;
import java.io.IOException;
import java.util.EnumMap;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.culling.Frustum;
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
public final class GemBirdRenderer extends EntityRenderer<GemBird> {
    private record Plumage(NativeNpcModel model, NativeNpcPose pose) {}
    private static final EnumMap<Gem, Plumage> birds = new EnumMap<>(Gem.class);
    private final NativeNpcPoseRenderer geometry = new NativeNpcPoseRenderer();
    private GemBirdRenderer(EntityRendererProvider.Context context) { super(context); }

    @SubscribeEvent public static void register(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(ModEntities.GEM_BIRD.get(), GemBirdRenderer::new);
    }
    @SubscribeEvent public static void reload(RegisterClientReloadListenersEvent event) {
        event.registerReloadListener((ResourceManagerReloadListener) resources -> {
            try (var reader = resources.getResourceOrThrow(new ResourceLocation("stardewcraft:island_actor_native/gem_bird.json")).openAsReader()) {
                var common = new Gson().fromJson(reader, NativeNpcModel.class);
                for (var color : Gem.values()) {
                    if (color == Gem.EMPTY) continue;
                    var texture = texture(color);
                    resources.getResourceOrThrow(texture);
                    var model = new NativeNpcModel(common.version(), texture.toString(), common.bones(), common.quads(), common.clips(), null);
                    birds.put(color, new Plumage(model, new NativeNpcPose(model)));
                }
            } catch (IOException e) { throw new IllegalStateException("Loading island gem bird", e); }
        });
    }

    private static ResourceLocation texture(Gem gem) {
        return new ResourceLocation("stardewcraft:textures/entity/island_actor_native/gem_bird_" + gem.getSerializedName() + ".png");
    }
    @Override public ResourceLocation getTextureLocation(GemBird bird) { return texture(bird.gem()); }

    @Override public boolean shouldRender(GemBird bird, Frustum view, double x, double y, double z) {
        return bird.shouldRender(x,y,z) && view.isVisible(bird.getBoundingBox().inflate(.7).expandTowards(-10, 13, 0));
    }

    @Override public void render(GemBird bird, float yaw, float partial, PoseStack stack, MultiBufferSource buffers, int light) {
        var appearance = birds.get(bird.gem());
        if (appearance == null) return;
        double time = bird.age(partial);
        double elapsed = time;
        var motion = bird.motion();
        String clip = switch (motion) {
            case LOOK_BACK -> "look_back";
            case PREEN -> "preen";
            case IDLE -> "idle";
            case FLY -> time < .25 ? "startle" : time < .8 ? "takeoff" : "flight";
        };
        float opacity = 1;
        stack.pushPose();
        if (motion == GemBird.Motion.FLY) {
            double flight = Math.max(0, time - .25);
            stack.translate(-2.8125 * flight, 3.75 * flight, 0);
            float turn = (float)com.stardew.craft.port.PortJava.clamp(time / .25, 0, 1);
            stack.mulPose(com.mojang.math.Axis.YP.rotationDegrees(90 * turn * turn * (3 - 2 * turn)));
            elapsed -= time < .25 ? 0 : time < .8 ? .25 : .8;
            opacity = (float)com.stardew.craft.port.PortJava.clamp(1 - (flight - 1.25) * .6, 0, 1);
        }
        if (opacity > 0) {
            stack.scale(1/16F, 1/16F, 1/16F);
            appearance.pose.reset();
            appearance.pose.apply("animation.gem_bird." + clip, elapsed);
            geometry.renderGeometry(stack, buffers, light, appearance.model, appearance.pose, opacity);
        }
        stack.popPose();
    }
}
