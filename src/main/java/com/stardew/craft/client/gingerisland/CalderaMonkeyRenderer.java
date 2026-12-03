package com.stardew.craft.client.gingerisland;

import com.google.gson.Gson;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.stardew.craft.StardewCraft;
import com.stardew.craft.client.model.nativebb.BlockbenchPlayback;
import com.stardew.craft.client.npcnative.NativeNpcModel;
import com.stardew.craft.client.npcnative.NativeNpcPose;
import com.stardew.craft.client.npcnative.NativeNpcPoseRenderer;
import com.stardew.craft.entity.ModEntities;
import com.stardew.craft.gingerisland.CalderaMonkeyEntity;
import com.stardew.craft.model.ModelAnimation;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManagerReloadListener;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.RegisterClientReloadListenersEvent;

/** Existing cuboid models stand in the opaque lava. Buddies bob independently around the main actor. */
@SuppressWarnings("removal")
@EventBusSubscriber(modid=StardewCraft.MODID, bus=EventBusSubscriber.Bus.MOD, value=Dist.CLIENT)
public final class CalderaMonkeyRenderer extends EntityRenderer<CalderaMonkeyEntity> {
    private static final String[] NAMES = {"caldera_monkey", "caldera_monkey_buddy_smile",
            "caldera_monkey_buddy_crowned", "caldera_monkey_buddy_profile"};
    private static volatile NativeNpcModel[] models;
    private final NativeNpcPoseRenderer geometry = new NativeNpcPoseRenderer();
    private final Map<CalderaMonkeyEntity, BlockbenchPlayback> motions = new WeakHashMap<>();

    public CalderaMonkeyRenderer(EntityRendererProvider.Context ctx) { super(ctx); }

    @SubscribeEvent public static void register(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(ModEntities.CALDERA_MONKEY.get(), CalderaMonkeyRenderer::new);
    }

    @SubscribeEvent public static void reload(RegisterClientReloadListenersEvent event) {
        event.registerReloadListener((ResourceManagerReloadListener) resources -> {
            var loaded = new NativeNpcModel[NAMES.length];
            for (int i = 0; i < loaded.length; i++) {
                var id = ResourceLocation.fromNamespaceAndPath(StardewCraft.MODID, "island_actor_native/" + NAMES[i] + ".json");
                try (var reader = resources.getResourceOrThrow(id).openAsReader()) {
                    loaded[i] = new Gson().fromJson(reader, NativeNpcModel.class);
                    resources.getResourceOrThrow(ResourceLocation.parse(loaded[i].texture()));
                } catch (Exception e) { throw new IllegalStateException("Cannot load " + id, e); }
            }
            models = loaded;
        });
    }

    @Override public ResourceLocation getTextureLocation(CalderaMonkeyEntity entity) {
        return ResourceLocation.fromNamespaceAndPath(StardewCraft.MODID, "textures/entity/island_actor_native/caldera_monkey.png");
    }

    @Override public void render(CalderaMonkeyEntity entity, float yaw, float partial, PoseStack stack,
                                 MultiBufferSource buffers, int light) {
        var assets = models;
        if (assets == null || entity.isInvisible()) return;
        double tick = entity.level().getGameTime() + (double)partial;
        double elapsed = entity.phaseTime(tick);
        var clip = switch (entity.phase()) {
            case 1 -> ModelAnimation.loop("foot_paddle").withTime(elapsed * 600 / entity.frameMs());
            case 2 -> ModelAnimation.hold("relax").withTime(elapsed);
            case 3 -> ModelAnimation.hold("scream").withTime(elapsed);
            default -> ModelAnimation.loop("tail_bob").withTime(elapsed * 450 / entity.frameMs());
        };
        var motion = motions.compute(entity, (e, old) -> old != null && old.model() == assets[0]
                ? old : new BlockbenchPlayback(assets[0]));
        var pose = motion.sample(clip, tick / 20, 3);
        double blink = entity.blinkTime(tick);
        if (entity.phase() == 0 && blink >= 0 && blink < .2) pose.applyAt("blink", blink);
        float shore = (float)Math.toDegrees(Math.atan2(entity.getX()-22,entity.getZ()-29));
        stack.pushPose();
        stack.translate(0,-.2,0);
        draw(stack, buffers, light, assets[0], pose, shore);
        stack.popPose();
        int active = 0;
        for (int slot = 0; slot < 3; slot++) {
            if (!entity.hasBuddy(slot)) continue;
            var offset = entity.buddyOffset(slot);
            var model = assets[active + 1];
            var buddy = new NativeNpcPose(model);
            double period = model.clips().get("float").length();
            buddy.applyAt("float", (tick / 20 + active * 50) % period);
            stack.pushPose();
            stack.translate(offset.x, offset.y, offset.z);
            draw(stack, buffers, light, model, buddy, shore + (slot == 2 ? -15 : 12));
            stack.popPose();
            active++;
        }
    }

    private void draw(PoseStack stack, MultiBufferSource buffers, int light, NativeNpcModel model, NativeNpcPose pose, float rotation) {
        stack.pushPose();
        stack.mulPose(Axis.YP.rotationDegrees(rotation));
        stack.scale(1F/16, 1F/16, 1F/16);
        geometry.renderGeometry(stack, buffers, light, model, pose);
        stack.popPose();
    }
}
