package com.stardew.craft.client.monsternative;

import com.google.gson.Gson;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.stardew.craft.StardewCraft;
import com.stardew.craft.client.npcnative.NativeNpcModel;
import com.stardew.craft.client.npcnative.NativeNpcPose;
import com.stardew.craft.entity.ModEntities;
import com.stardew.craft.entity.monster.MineShadowSniperEntity;
import com.stardew.craft.entity.projectile.ShadowBoltEntity;
import java.util.WeakHashMap;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.ResourceManagerReloadListener;
import net.minecraft.util.Mth;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import com.stardew.craft.port.net.neoforged.fml.common.EventBusSubscriber;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.client.event.RegisterClientReloadListenersEvent;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Vector3f;

import com.stardew.craft.port.PortVertex;
@SuppressWarnings({"null", "removal"})
@EventBusSubscriber(modid = StardewCraft.MODID, bus = EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class NativeShadowSniperRenderer extends EntityRenderer<MineShadowSniperEntity> {
    private static final String ANIMATION = "animation.shadow_sniper.";
    private static final ResourceLocation SKIN = texture("shadow_sniper");
    private static final ResourceLocation BOLT_SKIN = texture("shadow_bolt");
    private record Models(NativeNpcModel sniper, NativeNpcModel bolt) {}
    private static volatile Models models;
    private NativeNpcModel active;
    private final WeakHashMap<MineShadowSniperEntity, Motion> motionByEntity = new WeakHashMap<>();
    private final Geometry geometry = new Geometry();

    public NativeShadowSniperRenderer(EntityRendererProvider.Context context) {
        super(context);
        shadowRadius = .23F;
    }

    @SubscribeEvent public static void register(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(ModEntities.SHADOW_SNIPER.get(), NativeShadowSniperRenderer::new);
        event.registerEntityRenderer(ModEntities.SHADOW_BOLT.get(), BoltRenderer::new);
    }

    @SubscribeEvent public static void reload(RegisterClientReloadListenersEvent event) {
        event.registerReloadListener((ResourceManagerReloadListener) manager -> models = new Models(
                load(manager, "shadow_sniper", SKIN, "idle", "walk", "aim", "recover", "hit", "death"),
                load(manager, "shadow_bolt", BOLT_SKIN)));
    }

    private static NativeNpcModel load(ResourceManager manager, String id, ResourceLocation texture, String... clips) {
        var resource = new ResourceLocation(StardewCraft.MODID, "monster_native/" + id + ".json");
        try (var reader = manager.getResourceOrThrow(resource).openAsReader()) {
            var model = new Gson().fromJson(reader, NativeNpcModel.class);
            if (model == null || model.version() != 1 || !texture.toString().equals(model.texture())
                    || model.bones().isEmpty() || model.quads().isEmpty()) throw new IllegalArgumentException("Invalid model");
            for (String clip : clips) {
                if (!model.clips().containsKey(ANIMATION + clip)) throw new IllegalArgumentException("Missing clip " + clip);
            }
            manager.getResourceOrThrow(texture);
            return model;
        } catch (Exception error) {
            throw new IllegalStateException("Cannot load " + resource, error);
        }
    }

    private static ResourceLocation texture(String name) {
        return new ResourceLocation(StardewCraft.MODID, "textures/entity/monster_native/" + name + ".png");
    }

    @Override public ResourceLocation getTextureLocation(MineShadowSniperEntity entity) { return SKIN; }
    @Override protected boolean shouldShowName(MineShadowSniperEntity entity) { return false; }

    @Override public void render(MineShadowSniperEntity mob, float yaw, float partial, PoseStack stack,
                                 MultiBufferSource buffers, int light) {
        if (models == null || mob.isInvisible() || mob.deathTime + partial >= 14) return;
        var model = models.sniper();
        if (model != active) { active = model; motionByEntity.clear(); }
        var motion = motionByEntity.computeIfAbsent(mob, entity -> new Motion(model));
        motion.sample(mob, partial);
        var matrices = motion.pose.matrices();
        float scale = mob.getScale() / 16;
        float lift = NativeMonsterPresentation.groundLift(model, matrices, new Matrix4f(), scale);
        int lighting = LightTexture.pack(Math.max(6, LightTexture.block(light)), LightTexture.sky(light));
        stack.pushPose();
        stack.translate(0, lift, 0);
        stack.mulPose(Axis.YP.rotationDegrees(180 - Mth.rotLerp(partial, mob.yRotO, mob.getYRot())));
        stack.scale(scale, scale, scale);
        geometry.draw(model, matrices, SKIN, stack, buffers, lighting,
                OverlayTexture.pack(0, OverlayTexture.v(mob.hurtTime > 0 || mob.deathTime > 0)));
        stack.popPose();
        super.render(mob, yaw, partial, stack, buffers, light);
    }

    private static final class Motion {
        private final NativeNpcModel model;
        private final NativeNpcPose pose, outgoing;
        private double previous = Double.NaN, changed, walkSeconds, walkWeight;
        private int phase = -1;

        Motion(NativeNpcModel model) {
            this.model = model;
            pose = new NativeNpcPose(model);
            outgoing = new NativeNpcPose(model);
        }

        void sample(MineShadowSniperEntity mob, float partial) {
            double clock = (mob.level().getGameTime() + (double) partial) / 20;
            double step = Double.isNaN(previous) ? 0 : com.stardew.craft.port.PortJava.clamp(clock - previous, 0, .1);
            int next = mob.deathTime > 0 ? 3 : mob.phase();
            if (phase != next) {
                outgoing.copyFrom(pose);
                changed = phase == -1 ? clock - .1 : clock;
                phase = next;
            }
            pose.reset();
            if (phase == 3) pose.apply(ANIMATION + "death", (mob.deathTime + partial) / 20);
            else if (phase == MineShadowSniperEntity.AIM) pose.apply(ANIMATION + "aim", mob.animationTime(partial));
            else if (phase == MineShadowSniperEntity.RECOVER) pose.apply(ANIMATION + "recover", mob.animationTime(partial));
            else {
                boolean moving = Math.abs(mob.getX() - mob.xo) + Math.abs(mob.getZ() - mob.zo) > .001;
                walkWeight += com.stardew.craft.port.PortJava.clamp((moving ? 1 : 0) - walkWeight, -step / .1, step / .1);
                walkSeconds += step * walkWeight;
                pose.apply(ANIMATION + "idle", clock);
                pose.blend(ANIMATION + "walk", walkSeconds, NativeGrubMotion.smooth(walkWeight));
                if (mob.hurtTime > 0) {
                    double hit = (mob.hurtDuration - mob.hurtTime + partial) / 20;
                    if (hit < .28) NativeMonsterMotion.addRotationClip(model, pose, ANIMATION + "hit", hit);
                }
            }
            double fade = com.stardew.craft.port.PortJava.clamp((clock - changed) / .075, 0, 1);
            if (fade < 1) pose.blendFrom(outgoing, 1 - NativeGrubMotion.smooth(fade));
            previous = clock;
        }
    }

    private static final class BoltRenderer extends EntityRenderer<ShadowBoltEntity> {
        private final Geometry geometry = new Geometry();
        private NativeNpcModel active;
        private Matrix4f[] pose;

        BoltRenderer(EntityRendererProvider.Context context) { super(context); }
        @Override public ResourceLocation getTextureLocation(ShadowBoltEntity bolt) { return BOLT_SKIN; }

        @Override public void render(ShadowBoltEntity bolt, float yaw, float partial, PoseStack stack,
                                     MultiBufferSource buffers, int light) {
            if (models == null) return;
            var model = models.bolt();
            if (model != active) { active = model; pose = new NativeNpcPose(model).matrices(); }
            var direction = bolt.getDeltaMovement();
            stack.pushPose();
            stack.translate(0, bolt.getBbHeight() / 2, 0);
            stack.mulPose(Axis.YP.rotation((float) Math.atan2(-direction.x, -direction.z)));
            stack.scale(1F / 16, 1F / 16, 1F / 16);
            int lighting = LightTexture.pack(Math.max(9, LightTexture.block(light)), LightTexture.sky(light));
            geometry.draw(model, pose, BOLT_SKIN, stack, buffers, lighting, OverlayTexture.NO_OVERLAY);
            stack.popPose();
            super.render(bolt, yaw, partial, stack, buffers, light);
        }
    }

    private static final class Geometry {
        private final Vector3f vertex = new Vector3f(), normal = new Vector3f();
        private final Matrix3f normalMatrix = new Matrix3f();

        void draw(NativeNpcModel model, Matrix4f[] matrices, ResourceLocation texture, PoseStack stack,
                  MultiBufferSource buffers, int light, int overlay) {
            var consumer = buffers.getBuffer(RenderType.entityCutout(texture));
            for (var quad : model.quads()) {
                var transform = matrices[quad.bone()];
                normal.set(quad.normal());
                transform.normal(normalMatrix).transform(normal).normalize();
                for (var v : quad.vertices()) {
                    transform.transformPosition(vertex.set(v[0], v[1], v[2]));
                    PortVertex.of(consumer).addVertex(stack.last().pose(), vertex.x, vertex.y, vertex.z)
                            .setColor(255, 255, 255, 255).setUv(v[3], v[4]).setLight(light).setOverlay(overlay)
                            .setNormal(stack.last(), normal.x, normal.y, normal.z).endVertex();
                }
            }
        }
    }
}
