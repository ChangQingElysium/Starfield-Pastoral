package com.stardew.craft.client.monsternative;

import com.google.gson.Gson;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.stardew.craft.StardewCraft;
import com.stardew.craft.client.npcnative.NativeNpcModel;
import com.stardew.craft.client.npcnative.NativeNpcPose;
import com.stardew.craft.entity.ModEntities;
import com.stardew.craft.entity.monster.HauntedSkullEntity;
import java.util.WeakHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManagerReloadListener;
import net.minecraft.util.Mth;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import com.stardew.craft.port.net.neoforged.fml.common.EventBusSubscriber;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.client.event.RegisterClientReloadListenersEvent;
import org.joml.Matrix3f;
import org.joml.Vector3f;

import com.stardew.craft.port.PortVertex;
/** The core is opaque. Warm ghost echoes and the source motion history are translucent. */
@EventBusSubscriber(modid = StardewCraft.MODID, bus = EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class HauntedSkullRenderer extends EntityRenderer<HauntedSkullEntity> {
    private static final String ANIMATION = "animation.haunted_skull.";
    private static final ResourceLocation WARM = skin("haunted_skull");
    private static final ResourceLocation COLD = skin("haunted_skull_dangerous");
    private static volatile NativeNpcModel model;

    private final WeakHashMap<HauntedSkullEntity, Motion> motions = new WeakHashMap<>();
    private NativeNpcModel activeModel;
    private final Vector3f vertex = new Vector3f(), normal = new Vector3f();
    private final Matrix3f normalMatrix = new Matrix3f();

    public HauntedSkullRenderer(EntityRendererProvider.Context context) {
        super(context);
        shadowRadius = .23F;
    }

    @SubscribeEvent public static void register(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(ModEntities.HAUNTED_SKULL.get(), HauntedSkullRenderer::new);
    }

    @SubscribeEvent public static void reload(RegisterClientReloadListenersEvent event) {
        event.registerReloadListener((ResourceManagerReloadListener) resources -> {
            var id = new ResourceLocation(StardewCraft.MODID, "monster_native/haunted_skull.json");
            try (var reader = resources.getResourceOrThrow(id).openAsReader()) {
                var data = new Gson().fromJson(reader, NativeNpcModel.class);
                if (data == null || data.version() != 1 || !WARM.toString().equals(data.texture())
                        || data.bones().isEmpty() || data.quads().isEmpty()) throw new IllegalArgumentException("Invalid skull model");
                for (String clip : new String[]{"idle", "chase", "hit", "death"}) {
                    if (!data.clips().containsKey(ANIMATION + clip)) throw new IllegalArgumentException("Missing " + clip);
                }
                resources.getResourceOrThrow(WARM);
                resources.getResourceOrThrow(COLD);
                model = data;
            } catch (Exception error) {
                throw new IllegalStateException("Cannot load " + id, error);
            }
        });
    }

    private static ResourceLocation skin(String name) {
        return new ResourceLocation(StardewCraft.MODID, "textures/entity/monster_native/" + name + ".png");
    }

    @Override public ResourceLocation getTextureLocation(HauntedSkullEntity skull) { return skull.dangerous() ? COLD : WARM; }
    @Override protected boolean shouldShowName(HauntedSkullEntity skull) { return false; }

    @Override public void render(HauntedSkullEntity skull, float yaw, float partial, PoseStack stack,
                                 MultiBufferSource buffers, int light) {
        var data = model;
        if (data == null || skull.isInvisible() || skull.deathTime + partial >= 20) return;
        if (data != activeModel) { activeModel = data; motions.clear(); }
        var motion = motions.computeIfAbsent(skull, ignored -> new Motion(data));
        double clock = (skull.level().getGameTime() + (double) partial) / 20;
        motion.sample(skull, clock, partial);
        var texture = getTextureLocation(skull);
        float facing = 180 - Mth.rotLerp(partial, skull.yRotO, skull.getYRot());
        float scale = skull.getScale() / 16;
        int boneLight = LightTexture.pack(Math.max(6, LightTexture.block(light)), LightTexture.sky(light));
        float dying = skull.deathTime == 0 ? 0 : (skull.deathTime + partial) / 20;
        double bob = dying > 0 ? 0 : .11 * Math.sin(clock * 1000 / (60 * Math.PI));
        if (dying == 0) {
            for (int age = 7; age >= 1; age -= 2) {
                var offset = skull.trailOffset(partial, age);
                if (offset.lengthSqr() < .02) continue;
                stack.pushPose();
                stack.translate(offset.x, bob + offset.y, offset.z);
                orient(stack, facing, scale);
                draw(data, motion.pose, texture, stack, buffers, boneLight, OverlayTexture.NO_OVERLAY,
                        227, 240, 255, 105 - age * 10);
                stack.popPose();
            }
            double waver = clock * 37;
            // Source red/yellow echoes are painted behind the solid skull.
            // Offset away from the camera before translucent depth testing.
            var camera = Minecraft.getInstance().gameRenderer.getMainCamera().getPosition();
            var behind = skull.getPosition(partial).add(0, .32, 0).subtract(camera).normalize().scale(.23);
            stack.pushPose();
            stack.translate(behind.x + .064 * Math.cos(waver), bob + behind.y + .045 * Math.sin(waver),
                    behind.z + .045 * Math.sin(waver));
            orient(stack, facing, scale * 1.025F);
            draw(data, motion.pose, texture, stack, buffers, boneLight, OverlayTexture.NO_OVERLAY, 255, 73, 44, 56);
            stack.popPose();
            stack.pushPose();
            stack.translate(behind.x - .053 * Math.cos(waver), bob + behind.y - .037 * Math.sin(waver),
                    behind.z - .053 * Math.sin(waver));
            orient(stack, facing, scale * 1.025F);
            draw(data, motion.pose, texture, stack, buffers, boneLight, OverlayTexture.NO_OVERLAY, 255, 202, 57, 49);
            stack.popPose();
        }
        stack.pushPose();
        stack.translate(0, bob, 0);
        orient(stack, facing, scale);
        int alpha = dying <= .49F ? 255 : (int) (255 * Mth.clamp((1 - dying) / .51F, 0, 1));
        draw(data, motion.pose, texture, stack, buffers, boneLight,
                OverlayTexture.pack(0, OverlayTexture.v(skull.hurtTime > 0 && dying == 0)), 255, 255, 255, alpha);
        stack.popPose();
        super.render(skull, yaw, partial, stack, buffers, light);
    }

    private static void orient(PoseStack stack, float yaw, float scale) {
        stack.mulPose(Axis.YP.rotationDegrees(yaw));
        stack.scale(scale, scale, scale);
    }

    private void draw(NativeNpcModel data, NativeNpcPose pose, ResourceLocation texture, PoseStack stack,
                      MultiBufferSource buffers, int light, int overlay, int red, int green, int blue, int alpha) {
        var matrices = pose.matrices();
        var consumer = buffers.getBuffer(alpha == 255 ? RenderType.entityCutout(texture) : RenderType.entityTranslucentCull(texture));
        for (var quad : data.quads()) {
            var part = matrices[quad.bone()];
            part.normal(normalMatrix).transform(normal.set(quad.normal())).normalize();
            for (var v : quad.vertices()) {
                part.transformPosition(vertex.set(v[0], v[1], v[2]));
                PortVertex.of(consumer).addVertex(stack.last().pose(), vertex.x, vertex.y, vertex.z).setColor(red, green, blue, alpha)
                        .setUv(v[3], v[4]).setOverlay(overlay).setLight(light)
                        .setNormal(stack.last(), normal.x, normal.y, normal.z).endVertex();
            }
        }
    }

    private static final class Motion {
        private final NativeNpcModel model;
        private final NativeNpcPose pose, previousPose;
        private boolean chasing, dying;
        private double changed = Double.NEGATIVE_INFINITY;

        Motion(NativeNpcModel model) {
            this.model = model;
            pose = new NativeNpcPose(model);
            previousPose = new NativeNpcPose(model);
        }

        void sample(HauntedSkullEntity skull, double clock, float partial) {
            boolean chase = skull.seenPlayer(), death = skull.deathTime > 0;
            if (chase != chasing || death != dying) {
                previousPose.copyFrom(pose);
                changed = clock;
                chasing = chase;
                dying = death;
            }
            pose.reset();
            if (death) pose.apply(ANIMATION + "death", (skull.deathTime + partial) / 20);
            else {
                pose.apply(ANIMATION + (chase ? "chase" : "idle"), clock);
                double hit = (skull.hurtDuration - skull.hurtTime + partial) / 20;
                if (skull.hurtTime > 0 && hit < .27) NativeMonsterMotion.addRotationClip(model, pose, ANIMATION + "hit", hit);
            }
            double fade = NativeGrubMotion.smooth((clock - changed) / .10);
            if (fade < 1) pose.blendFrom(previousPose, 1 - fade);
        }
    }
}
