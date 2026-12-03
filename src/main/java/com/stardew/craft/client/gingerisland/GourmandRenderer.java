package com.stardew.craft.client.gingerisland;

import com.stardew.craft.port.PortCamera;
import com.google.gson.Gson;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.stardew.craft.StardewCraft;
import com.stardew.craft.client.model.nativebb.BlockbenchPlayback;
import com.stardew.craft.client.npcnative.NativeNpcModel;
import com.stardew.craft.client.npcnative.NativeNpcPoseRenderer;
import com.stardew.craft.entity.ModEntities;
import com.stardew.craft.gingerisland.GourmandEntity;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.ResourceManagerReloadListener;
import net.minecraft.util.Mth;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import com.stardew.craft.port.net.neoforged.fml.common.EventBusSubscriber;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.client.event.RegisterClientReloadListenersEvent;

import com.stardew.craft.port.PortVertex;
/** Approved cave cuboids and atlas, through the existing native geometry/animation pipeline. */
@SuppressWarnings("removal")
@EventBusSubscriber(modid = StardewCraft.MODID, bus = EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class GourmandRenderer extends EntityRenderer<GourmandEntity> {
    private static final ResourceLocation MODEL = new ResourceLocation(StardewCraft.MODID,
            "island_actor_native/gourmand.json");
    private static final ResourceLocation TEXTURE = new ResourceLocation(StardewCraft.MODID,
            "textures/entity/island_actor_native/gourmand.png");
    private static final ResourceLocation FIELD_MODEL = MODEL.withPath("island_actor_native/gourmand_field.json");
    private static final ResourceLocation FIELD_TEXTURE = TEXTURE.withPath("textures/entity/island_actor_native/gourmand_field.png");
    private static volatile NativeNpcModel loaded, field;
    private final NativeNpcPoseRenderer geometry = new NativeNpcPoseRenderer();
    private final java.util.Map<GourmandEntity, BlockbenchPlayback> motions = new java.util.WeakHashMap<>();

    public GourmandRenderer(EntityRendererProvider.Context context) {
        super(context);
        shadowRadius = .7F;
    }

    @SubscribeEvent public static void register(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(ModEntities.GINGER_GOURMAND.get(), GourmandRenderer::new);
    }

    @SubscribeEvent public static void reload(RegisterClientReloadListenersEvent event) {
        event.registerReloadListener((ResourceManagerReloadListener) GourmandRenderer::load);
    }

    private static void load(ResourceManager resources) {
        loaded = load(resources, MODEL, TEXTURE, "source_cave_idle", "source_cave_react");
        field = load(resources, FIELD_MODEL, FIELD_TEXTURE, "source_field_idle");
    }

    private static NativeNpcModel load(ResourceManager resources, ResourceLocation path, ResourceLocation texture, String... clips) {
        try (var reader = resources.getResourceOrThrow(path).openAsReader()) {
            NativeNpcModel model = new Gson().fromJson(reader, NativeNpcModel.class);
            validate(model, texture, clips);
            resources.getResourceOrThrow(texture);
            return model;
        } catch (Exception error) {
            throw new IllegalStateException("Cannot load native Gourmand " + path, error);
        }
    }

    private static void validate(NativeNpcModel model, ResourceLocation texture, String... clips) {
        if (model == null || model.version() != 1 || !texture.toString().equals(model.texture())
                || model.bones() == null || model.bones().isEmpty() || model.quads() == null || model.quads().isEmpty()
                || model.clips() == null) throw new IllegalArgumentException("Invalid Gourmand model");
        for (int i = 0; i < model.bones().size(); i++) {
            var bone = model.bones().get(i);
            if (bone.parent() < -1 || bone.parent() >= i) throw new IllegalArgumentException("Bone hierarchy");
            finite(bone.origin(), 3); finite(bone.rotation(), 3);
        }
        for (var quad : model.quads()) {
            if (quad.bone() < 0 || quad.bone() >= model.bones().size() || quad.vertices().length != 4)
                throw new IllegalArgumentException("Invalid quad");
            finite(quad.normal(), 3);
            for (var vertex : quad.vertices()) finite(vertex, 5);
        }
        for (String name : clips) {
            var clip = model.clips().get(name);
            if (clip == null || (clip.loop() != name.endsWith("_idle")) || !Double.isFinite(clip.length()) || clip.length() <= 0
                    || clip.tracks().isEmpty()) throw new IllegalArgumentException("Invalid " + name + " clip");
            for (var track : clip.tracks()) {
                if (track.bone() < 0 || track.bone() >= model.bones().size() || track.keys().isEmpty()
                        || !java.util.Set.of("position", "rotation", "scale").contains(track.channel()))
                    throw new IllegalArgumentException("Invalid animation track");
                double previous = -1;
                for (var key : track.keys()) {
                    if (!Double.isFinite(key.time()) || key.time() < 0 || key.time() <= previous
                            || key.time() > clip.length()) throw new IllegalArgumentException("Key time");
                    finite(key.before(), 3); finite(key.after(), 3);
                    if (track.channel().equals("scale")) for (int axis = 0; axis < 3; axis++)
                        if (key.before()[axis] <= 0 || key.after()[axis] <= 0)
                            throw new IllegalArgumentException("Singular scale");
                    previous = key.time();
                }
            }
        }
    }

    private static void finite(float[] values, int size) {
        if (values == null || values.length != size) throw new IllegalArgumentException("Vector size");
        for (float value : values) if (!Float.isFinite(value)) throw new IllegalArgumentException("Non-finite vector");
    }

    @Override protected boolean shouldShowName(GourmandEntity entity) { return false; }
    @Override public ResourceLocation getTextureLocation(GourmandEntity entity) { return entity.isFieldActor() ? FIELD_TEXTURE : TEXTURE; }

    private static final ResourceLocation CURSORS = new ResourceLocation("stardewcraft", "textures/gui/cursors2.png");

    private void requestMark(GourmandEntity entity, float partial, PoseStack stack, MultiBufferSource buffers, int light) {
        stack.pushPose();
        stack.translate(0, 2.24 + .055 * Math.sin((entity.tickCount + partial) / 5), 0);
        stack.mulPose(PortCamera.cameraOrientation(entityRenderDispatcher));
        var vertices = buffers.getBuffer(net.minecraft.client.renderer.RenderType.entityCutoutNoCull(CURSORS));
        var pose = stack.last().pose();
        float u = 114f/256, v = 53f/320, right = 120f/256, bottom = 63f/320;
        int overlay = net.minecraft.client.renderer.texture.OverlayTexture.NO_OVERLAY;
        PortVertex.of(vertices).addVertex(pose,-.1875f,.3125f,0).setColor(-1).setUv(u,v).setOverlay(overlay).setLight(light).setNormal(0,0,1).endVertex();
        PortVertex.of(vertices).addVertex(pose,.1875f,.3125f,0).setColor(-1).setUv(right,v).setOverlay(overlay).setLight(light).setNormal(0,0,1).endVertex();
        PortVertex.of(vertices).addVertex(pose,.1875f,-.3125f,0).setColor(-1).setUv(right,bottom).setOverlay(overlay).setLight(light).setNormal(0,0,1).endVertex();
        PortVertex.of(vertices).addVertex(pose,-.1875f,-.3125f,0).setColor(-1).setUv(u,bottom).setOverlay(overlay).setLight(light).setNormal(0,0,1).endVertex();
        stack.popPose();
    }

    @Override public void render(GourmandEntity entity, float yaw, float partialTick, PoseStack stack,
                                 MultiBufferSource buffers, int light) {
        var model = entity.isFieldActor() ? field : loaded;
        if (model == null || entity.isInvisible()) return;
        var motion = motions.compute(entity, (actor, old) -> old != null && old.model() == model
                ? old : new BlockbenchPlayback(model));
        var pose = motion.sample(entity.modelAnimation(false, partialTick),
                (entity.level().getGameTime() + (double) partialTick) / 20, entity.modelTransitionTicks());
        stack.pushPose();
        stack.mulPose(Axis.YP.rotationDegrees(180 - Mth.rotLerp(partialTick, entity.yRotO, entity.getYRot())));
        stack.scale(1F / 16, 1F / 16, 1F / 16);
        geometry.renderGeometry(stack, buffers, light, model, pose);
        stack.popPose();
        if (entity.requestAvailable()) requestMark(entity, partialTick, stack, buffers, light);
        super.render(entity, yaw, partialTick, stack, buffers, light);
    }
}
