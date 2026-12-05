package com.stardew.craft.client.monsternative;

import com.stardew.craft.port.PortCamera;
import com.google.gson.Gson;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.stardew.craft.StardewCraft;
import com.stardew.craft.client.npcnative.NativeNpcModel;
import com.stardew.craft.entity.ModEntities;
import com.stardew.craft.entity.monster.GreenSlimeEntity;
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
/** Generic cuboids, native keyframe sampling, per-part tint, and culled inverted hulls. */
@SuppressWarnings({"null", "removal"})
@EventBusSubscriber(modid = StardewCraft.MODID, bus = EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class NativeSlimeRenderer extends EntityRenderer<GreenSlimeEntity> {
    private static final ResourceLocation MODEL = new ResourceLocation(StardewCraft.MODID, "monster_native/green_slime.json");
    private static final ResourceLocation TEXTURE = new ResourceLocation(StardewCraft.MODID, "textures/entity/monster_native/green_slime.png");
    private record Skin(NativeNpcModel model, SlimeSignals signals) {}
    private record Motion(Skin skin, NativeSlimeMotion animation) {}
    private static volatile Skin loaded;
    private static final ResourceLocation TIGER_MODEL = new ResourceLocation(StardewCraft.MODID,"monster_native/tiger_slime.json");
    private static final ResourceLocation TIGER_TEXTURE = new ResourceLocation(StardewCraft.MODID,"textures/entity/monster_native/tiger_slime.png");
    private static volatile Skin tiger;
    private final java.util.Map<GreenSlimeEntity, Motion> motions = new java.util.WeakHashMap<>();
    private final Vector3f vertex = new Vector3f(), normal = new Vector3f();
    private final Matrix3f normalMatrix = new Matrix3f();

    public NativeSlimeRenderer(EntityRendererProvider.Context context) {
        super(context);
        shadowRadius = .35F;
    }
    @SubscribeEvent public static void register(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(ModEntities.DETACHED_SLIME.get(), DetachedSlimeRenderer::new);
        event.registerEntityRenderer(ModEntities.TIGER_SLIME.get(), NativeSlimeRenderer::new);
        event.registerEntityRenderer(ModEntities.GREEN_SLIME.get(), NativeSlimeRenderer::new);
        event.registerEntityRenderer(ModEntities.FROST_JELLY.get(), NativeSlimeRenderer::new);
        event.registerEntityRenderer(ModEntities.SLUDGE.get(), NativeSlimeRenderer::new);
    }
    @SubscribeEvent public static void reload(RegisterClientReloadListenersEvent event) {
        event.registerReloadListener((ResourceManagerReloadListener) NativeSlimeRenderer::load);
    }
    private static void load(ResourceManager resources) {
        var standard = load(resources,MODEL,TEXTURE);
        var striped = load(resources,TIGER_MODEL,TIGER_TEXTURE);
        tiger = new Skin(striped, new SlimeSignals(striped));
        loaded = new Skin(standard, new SlimeSignals(standard));
    }
    private static NativeNpcModel load(ResourceManager resources, ResourceLocation modelId, ResourceLocation texture) {
        try (var reader = resources.getResourceOrThrow(modelId).openAsReader()) {
            NativeNpcModel model = new Gson().fromJson(reader, NativeNpcModel.class);
            if (model == null || model.version() != 1 || model.bones() == null || model.bones().isEmpty()
                    || model.quads() == null || model.quads().isEmpty() || !texture.toString().equals(model.texture())) {
                throw new IllegalArgumentException("Invalid native slime model header");
            }
            for (int i = 0; i < model.bones().size(); i++) {
                var bone = model.bones().get(i);
                if (bone.parent() < -1 || bone.parent() >= i) throw new IllegalArgumentException("Invalid bone hierarchy");
                finite(bone.origin(), 3); finite(bone.rotation(), 3);
            }
            for (var quad : model.quads()) {
                if (quad.bone() < 0 || quad.bone() >= model.bones().size()
                        || quad.vertices().length != 4 || quad.sourcePart() == null) throw new IllegalArgumentException("Invalid quad");
                finite(quad.normal(), 3);
                for (var v : quad.vertices()) finite(v, 5);
            }
            for (String suffix : new String[]{"idle", "idle_hop", "charge", "airborne", "land"}) {
                var clip = model.clips().get("animation.slime." + suffix);
                if (clip == null || !Double.isFinite(clip.length()) || clip.length() <= 0) throw new IllegalArgumentException("Missing/invalid " + suffix);
                for (var track : clip.tracks()) {
                    if (track.bone() < 0 || track.bone() >= model.bones().size() || track.keys().isEmpty()
                            || !java.util.Set.of("position", "rotation", "scale").contains(track.channel())) throw new IllegalArgumentException("Invalid track");
                    double previous = -1;
                    for (var key : track.keys()) {
                        if (!Double.isFinite(key.time()) || key.time() <= previous || key.time() > clip.length()) throw new IllegalArgumentException("Invalid key time");
                        finite(key.before(), 3); finite(key.after(), 3);
                        if (track.channel().equals("scale")) for (int axis=0; axis<3; axis++)
                            if (key.before()[axis] <= 0 || key.after()[axis] <= 0) throw new IllegalArgumentException("Singular scale");
                        previous = key.time();
                    }
                }
            }
            resources.getResourceOrThrow(texture);
            return model;
        } catch (Exception ex) {
            // A broken resource pack must be diagnosable, not a silently invisible monster.
            throw new IllegalStateException("Cannot load " + modelId, ex);
        }
    }
    private static void finite(float[] values, int size) {
        if (values == null || values.length != size) throw new IllegalArgumentException("Invalid vector");
        for (float v : values) if (!Float.isFinite(v)) throw new IllegalArgumentException("Non-finite coordinate");
    }
    @Override protected boolean shouldShowName(GreenSlimeEntity entity) { return false; }
    @Override public ResourceLocation getTextureLocation(GreenSlimeEntity entity) { return entity.variant() == com.stardew.craft.entity.monster.SlimeVariant.TIGER ? TIGER_TEXTURE : TEXTURE; }
    @Override public void render(GreenSlimeEntity entity, float yaw, float partialTick, PoseStack stack,
                                 MultiBufferSource buffers, int light) {
        var texture = getTextureLocation(entity);
        boolean striped = texture == TIGER_TEXTURE;
        var skin = striped ? tiger : loaded;
        if (skin == null || entity.isInvisible() || entity.isDeadOrDying()) return;
        var model = skin.model();
        var cached = motions.get(entity);
        if (cached == null || cached.skin() != skin) {
            cached = new Motion(skin, new NativeSlimeMotion(model));
            motions.put(entity, cached);
        }
        var motion = cached.animation();
        motion.sample(entity.phase(), entity.actionSequence(), entity.animationTime(partialTick),
                (entity.tickCount + partialTick) / 20.0,
                Mth.lerp(partialTick, entity.xOld, entity.getX()), Mth.lerp(partialTick, entity.zOld, entity.getZ()),
                entity.growth(), false);
        var matrices = motion.pose().matrices();
        int signal = entity.courtshipSignal();
        var camera = PortCamera.cameraOrientation(entityRenderDispatcher);
        Matrix4f projection = signal == 0 ? null : new Matrix4f().rotate(new org.joml.Quaternionf(camera).conjugate())
                .mul(new Matrix4f(stack.last().pose()).invert());
        float top = 0;
        stack.pushPose();
        stack.mulPose(Axis.YP.rotationDegrees(180 - Mth.rotLerp(partialTick, entity.yRotO, entity.getYRot())));
        // SDV yOffset is visual elevation: keep the one ground AABB stable while the gel hops.
        double lift = motion.lift();
        float growthScale = entity.growth() / 16F;
        float scale = growthScale * entity.getScale();
        var body = new Matrix4f();
        stack.translate(0, (lift + NativeMonsterPresentation.groundLift(model, matrices, body, growthScale, entity.antenna())) * entity.getScale(), 0);
        int layers = entity.extraLayers();
        var spacing = layers == 0 ? Spacing.SINGLE : spacing(entity, model, matrices, scale, partialTick);
        stack.scale(scale, scale * spacing.vertical(), scale);

        // Tiger fur already contains its palette. White preserves it, other source colors multiply it.
        int bodyColor = striped ? entity.color() : NativeMonsterPresentation.slimeTint(entity.color(), false);
        int outlineColor = striped ? entity.color() : NativeMonsterPresentation.slimeTint(entity.color(), true);
        int gelColor = bodyColor;
        int gelOutline = outlineColor;
        if (entity.prismNumber() >= 0) {
            int display = com.stardew.craft.client.render.PrismaticClothingColor.slime(
                    entity.level().getGameTime(), partialTick, entity.prismNumber());
            gelColor = NativeMonsterPresentation.slimeTint(display, false);
            gelOutline = NativeMonsterPresentation.slimeTint(display, true);
        }
        gelColor = NativeMonsterPresentation.frostTint(gelColor, entity.frostGlow(partialTick));
        int overlay = OverlayTexture.pack(0, OverlayTexture.v(entity.hurtTime > 0));
        double phase = (entity.getUUID().hashCode() & 0xffff) * (100.0 / 65536)
                + (entity.level().getGameTime() % 20 + partialTick) * Math.PI / 10;
        for (int layer = 0; layer <= layers; layer++) {
            stack.pushPose();
            stack.translate(spacing.swing() * Math.sin(phase + 30 * layer), spacing.pitch() * layer, 0);
            int tip = layer == layers ? entity.antenna() : 0;
            Matrix4f layerProjection = projection == null ? null : new Matrix4f(projection).mul(stack.last().pose());
            for (int pass = 0; pass < 2; pass++) {
                boolean translucent = pass == 1;
                var consumer = buffers.getBuffer(translucent ? RenderType.entityTranslucentCull(texture) : RenderType.entityCutout(texture));
                for (var quad : model.quads()) {
                    if (quad.translucent() != translucent) continue;
                    String part = quad.sourcePart();
                    if (part.equals("eye_left") || part.equals("eye_right")
                            || !NativeMonsterPresentation.slimePartVisible(part, tip)) continue;
                    int c = NativeMonsterPresentation.slimePartColor(part, entity.antenna(), gelColor, bodyColor,
                            part.startsWith("gel_") ? gelOutline : outlineColor);
                    normal.set(quad.normal());
                    // The visible inner hull normal already faces the viewer. Negating it lights
                    // the hidden outward side and makes the rim darker than the matching body face.
                    int partLight = part.endsWith("_outline")
                            ? net.minecraft.client.renderer.LightTexture.pack(Math.max(10,
                                net.minecraft.client.renderer.LightTexture.block(light)),
                                net.minecraft.client.renderer.LightTexture.sky(light)) : light;
                    matrices[quad.bone()].normal(normalMatrix).transform(normal).normalize();
                    for (var v : quad.vertices()) {
                        matrices[quad.bone()].transformPosition(vertex.set(v[0], v[1], v[2]));
                        if (layerProjection != null) top = Math.max(top,
                                layerProjection.m01() * vertex.x + layerProjection.m11() * vertex.y + layerProjection.m21() * vertex.z + layerProjection.m31());
                        PortVertex.of(consumer).addVertex(stack.last().pose(), vertex.x, vertex.y, vertex.z)
                                .setColor(c >> 16 & 255, c >> 8 & 255, c & 255, 255)
                                .setUv(v[3], v[4]).setOverlay(overlay).setLight(partLight)
                                .setNormal(stack.last(), normal.x, normal.y, normal.z).endVertex();
                    }
                }
            }
            if (entity.faceFrame() >= 0) skin.signals().face(stack, buffers, matrices, entity.faceFrame(), striped, light, overlay);
            stack.popPose();
        }
        stack.popPose();
        if (signal != 0) SlimeSignals.mark(stack, buffers, camera, signal, top);
        super.render(entity, yaw, partialTick, stack, buffers, light);
    }

    private record Spacing(double pitch, double swing, float vertical) {
        static final Spacing SINGLE = new Spacing(0, 0, 1);
    }

    // Measure the animated hull once per stack. Reserve headroom for the single top ornament.
    private Spacing spacing(GreenSlimeEntity entity, NativeNpcModel model, Matrix4f[] matrices,
                            float scale, float partial) {
        float low = Float.POSITIVE_INFINITY, high = Float.NEGATIVE_INFINITY, tip = 0;
        double radiusX = 0, radiusZ = 0;
        double yaw = Math.toRadians(Mth.rotLerp(partial, entity.yRotO, entity.getYRot()));
        double cos = Math.cos(yaw), sin = Math.sin(yaw);
        for (var quad : model.quads()) {
            if (!NativeMonsterPresentation.slimePartVisible(quad.sourcePart(), entity.antenna())) continue;
            for (var v : quad.vertices()) {
                matrices[quad.bone()].transformPosition(vertex.set(v[0], v[1], v[2]));
                if (quad.sourcePart().equals("gel_outline")) {
                    low = Math.min(low, vertex.y);
                    high = Math.max(high, vertex.y);
                }
                tip = Math.max(tip, vertex.y);
                radiusX = Math.max(radiusX, Math.abs(vertex.x * cos - vertex.z * sin) * scale);
                radiusZ = Math.max(radiusZ, Math.abs(vertex.x * sin + vertex.z * cos) * scale);
            }
        }
        double pitch = high - low + .0625;
        double height = (tip - low + entity.extraLayers() * pitch) * scale;
        double swing = 2;
        float vertical = .93f;
        var feet = entity.getPosition(partial);
        var column = new net.minecraft.world.phys.AABB(feet, feet).inflate(radiusX, 0, radiusZ)
                .expandTowards(0, height + .02, 0);
        for (var shape : entity.level().getBlockCollisions(entity, column.inflate(2.125 * scale, 0, 2.125 * scale))) {
            for (var wall : shape.toAabbs()) {
                if (wall.maxY <= feet.y + .001) continue;
                double dx = Math.max(wall.minX - column.maxX, column.minX - wall.maxX);
                double dz = Math.max(wall.minZ - column.maxZ, column.minZ - wall.maxZ);
                if (dx < 0 && dz < 0 && wall.minY > feet.y + .5) {
                    vertical = Math.min(vertical, (float) ((wall.minY - feet.y - .02) / height));
                } else {
                    double gap = Math.max(dx / Math.max(.001, Math.abs(cos)), dz / Math.max(.001, Math.abs(sin)));
                    swing = Math.min(swing, Math.max(0, gap / scale - .125));
                }
            }
        }
        return new Spacing(pitch, swing, vertical);
    }
}
