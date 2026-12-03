package com.stardew.craft.client.monsternative;

import com.google.gson.Gson;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.stardew.craft.client.npcnative.*;
import com.stardew.craft.entity.ModEntities;
import com.stardew.craft.entity.monster.MagmaSpriteEntity;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManagerReloadListener;
import net.minecraft.util.Mth;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import com.stardew.craft.port.net.neoforged.fml.common.EventBusSubscriber;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.client.event.RegisterClientReloadListenersEvent;

@EventBusSubscriber(modid = "stardewcraft", bus = EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class MagmaSpriteRenderer extends EntityRenderer<MagmaSpriteEntity> {
    private record Actor(NativeNpcModel model, NativeNpcPose pose, ResourceLocation texture, String prefix) {}
    private static java.util.Map<String, Actor> actors = java.util.Map.of();
    private final NativeNpcPoseRenderer geometry = new NativeNpcPoseRenderer();

    public MagmaSpriteRenderer(EntityRendererProvider.Context context) { super(context); }
    @SubscribeEvent public static void register(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(ModEntities.MAGMA_SPRITE.get(), MagmaSpriteRenderer::new);
        event.registerEntityRenderer(ModEntities.MAGMA_SPARKER.get(), MagmaSpriteRenderer::new);
    }
    @SubscribeEvent public static void reload(RegisterClientReloadListenersEvent event) {
        event.registerReloadListener((ResourceManagerReloadListener) resources -> {
            var loaded = new java.util.HashMap<String, Actor>();
            for (var name : java.util.List.of("magma_sprite", "magma_sparker")) {
                var id = new ResourceLocation("stardewcraft:monster_native/" + name + ".json");
                try (var reader = resources.getResourceOrThrow(id).openAsReader()) {
                    var model = new Gson().fromJson(reader, NativeNpcModel.class);
                    var texture = new ResourceLocation(model.texture());
                    resources.getResourceOrThrow(texture);
                    loaded.put(name, new Actor(model, new NativeNpcPose(model), texture, "animation." + name + "."));
                } catch (Exception ex) { throw new IllegalStateException("Cannot load " + id, ex); }
            }
            actors = java.util.Map.copyOf(loaded);
        });
    }
    private static Actor actor(MagmaSpriteEntity entity) {
        return actors.get(entity.sparker() ? "magma_sparker" : "magma_sprite");
    }
    @Override public ResourceLocation getTextureLocation(MagmaSpriteEntity entity) { return actor(entity).texture; }
    @Override public void render(MagmaSpriteEntity entity, float yaw, float partial, PoseStack stack,
                                 MultiBufferSource buffers, int light) {
        var actor = actor(entity);
        if (actor == null || entity.isInvisible() || entity.deathTime >= 15) return;
        double time = (entity.tickCount + partial) / 20.0;
        double weight = Math.min(1, entity.animationTime(partial) / .22);
        var pose = actor.pose;
        var clip = actor.prefix;
        pose.reset();
        pose.apply(clip + "idle", time);
        pose.blend(clip + "fly", time, entity.phase() == 1 ? weight : 1 - weight);
        double elapsed = entity.animationTime(partial);
        switch (entity.phase()) {
            case 2 -> pose.apply(clip + "charge", elapsed);
            case 3 -> {
                pose.apply(clip + "lunge", elapsed);
                if (elapsed < .08) pose.apply(clip + "launch", elapsed);
            }
            case 4 -> pose.apply(clip + "recover", elapsed);
        }
        pose.apply(clip + "hover", time);
        if (entity.hurtTime > 0) {
            double reaction = Math.max(0, (10 - entity.hurtTime + partial) / 20.0);
            pose.blend(clip + "hit", reaction, Math.min(1, (.5 - reaction) / .12));
        }
        if (entity.deathTime > 0) pose.apply(clip + "death", (entity.deathTime + partial) / 20.0);
        float rotation = 180 - Mth.rotLerp(partial, entity.yRotO, entity.getYRot());
        float scale = entity.getScale() / 16;
        drawBody(actor, stack, buffers, rotation, scale, 1, 0xffffff);
        if (entity.isAlive()) {
            for (int age = 7; age > 0; age -= 2) {
                var offset = entity.trailOffset(partial, age);
                if (offset.lengthSqr() < 1.0 / (64 * 64)) continue;
                stack.pushPose();
                stack.translate(offset.x, offset.y, offset.z);
                drawBody(actor, stack, buffers, rotation, scale, (8 - age) / 8F, 0xffffff);
                stack.popPose();
            }
            // The two displaced flame silhouettes quiver in the plane facing the camera.
            // Seed by source frame so a portal and its main view agree within a frame.
            int frame = entity.tickCount * 3 + (int) (partial * 3);
            var left = entityRenderDispatcher.camera.getLeftVector();
            var vertical = entityRenderDispatcher.camera.getUpVector();
            for (int i = 0; i < 2; i++) {
                int bits = Mth.murmurHash3Mixer(entity.getId() * 31 + frame * 2 + i);
                double across = (Math.floorMod(bits, 13) - 6) / 64.0;
                double up = (Math.floorMod(bits >>> 8, 13) - 6) / 64.0;
                stack.pushPose();
                stack.translate(left.x() * across + vertical.x() * up, left.y() * across + vertical.y() * up,
                        left.z() * across + vertical.z() * up);
                drawBody(actor, stack, buffers, rotation, scale, .44F, i == 0 ? 0xff0000 : 0xffff00);
                stack.popPose();
            }
        }
        super.render(entity, yaw, partial, stack, buffers, light);
    }

    private void drawBody(Actor actor, PoseStack stack, MultiBufferSource buffers, float rotation, float scale,
                          float opacity, int tint) {
        stack.pushPose();
        stack.mulPose(Axis.YP.rotationDegrees(rotation));
        stack.scale(scale, scale, scale);
        stack.translate(0, -2.5, 0);
        geometry.renderGeometry(stack, buffers, LightTexture.FULL_BRIGHT, actor.model, actor.pose, opacity, tint);
        stack.popPose();
    }
}
