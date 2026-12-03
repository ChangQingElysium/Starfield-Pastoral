package com.stardew.craft.client.monsternative;

import com.google.gson.Gson;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.stardew.craft.StardewCraft;
import com.stardew.craft.client.npcnative.NativeNpcModel;
import com.stardew.craft.entity.ModEntities;
import com.stardew.craft.entity.monster.MineSkeletonEntity;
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
import org.joml.Vector3f;

import com.stardew.craft.port.PortVertex;
/** Native rigid skeleton and hand-bound bone, without vanilla skeleton AI or model. */
@SuppressWarnings({"null", "removal"})
@EventBusSubscriber(modid = StardewCraft.MODID, bus = EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class NativeSkeletonRenderer extends EntityRenderer<MineSkeletonEntity> {
    private static final String[] VARIANTS = {"skeleton", "skeleton_bone", "skeleton_mage",
            "skeleton_frost_spell", "skeleton_flame_spell"};
    private static volatile java.util.Map<String, NativeNpcModel> loaded = java.util.Map.of();
    private NativeNpcModel posedModel;
    private final java.util.Map<MineSkeletonEntity,NativeSkeletonPlayback> motions=new java.util.WeakHashMap<>();
    private final Vector3f vertex = new Vector3f(), normal = new Vector3f();
    private final Matrix3f normalMatrix = new Matrix3f();
    public NativeSkeletonRenderer(EntityRendererProvider.Context context) { super(context); shadowRadius = .28F; }
    @SubscribeEvent public static void register(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(ModEntities.SKELETON.get(), NativeSkeletonRenderer::new);
        event.registerEntityRenderer(ModEntities.SKELETON_BONE.get(), NativeSkeletonBoneRenderer::new);
        event.registerEntityRenderer(ModEntities.SKELETON_MAGE.get(), NativeSkeletonRenderer::new);
        event.registerEntityRenderer(ModEntities.SKELETON_SPELL.get(), NativeSkeletonSpellRenderer::new);
    }
    @SubscribeEvent public static void reload(RegisterClientReloadListenersEvent event) {
        event.registerReloadListener((ResourceManagerReloadListener) NativeSkeletonRenderer::load);
    }
    private static void load(ResourceManager resources) {
        var models = new java.util.HashMap<String, NativeNpcModel>();
        for (String variant : VARIANTS) models.put(variant, loadVariant(resources, variant));
        loaded = java.util.Map.copyOf(models);
    }
    private static NativeNpcModel loadVariant(ResourceManager resources, String variant) {
        var modelId = new ResourceLocation(StardewCraft.MODID, "monster_native/" + variant + ".json");
        var texture = texture(variant);
        try (var reader = resources.getResourceOrThrow(modelId).openAsReader()) {
            NativeNpcModel model = new Gson().fromJson(reader, NativeNpcModel.class);
            if (model == null || model.version() != 1 || model.bones() == null || model.bones().isEmpty()
                    || model.quads() == null || model.quads().isEmpty() || !texture.toString().equals(model.texture())) {
                throw new IllegalArgumentException("Invalid native skeleton model header");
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
            boolean actor = variant.equals("skeleton") || variant.equals("skeleton_mage");
            for (String suffix : actor ? new String[]{"idle","walk","throw","recover","hit","death"} : new String[]{}) {
                var clip = model.clips().get("animation.skeleton." + suffix);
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
            if (variant.equals("skeleton_mage")) resources.getResourceOrThrow(texture("skeleton_mage_ice"));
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
    @Override protected boolean shouldShowName(MineSkeletonEntity entity) { return false; }
    private static ResourceLocation texture(String variant) {
        return new ResourceLocation(StardewCraft.MODID, "textures/entity/monster_native/" + variant + ".png");
    }
    @Override public ResourceLocation getTextureLocation(MineSkeletonEntity entity) {
        if (!entity.mage()) return texture("skeleton");
        return texture(entity.coldBones() ? "skeleton_mage_ice" : "skeleton_mage");
    }
    @Override public void render(MineSkeletonEntity entity, float yaw, float partialTick, PoseStack stack,
                                 MultiBufferSource buffers, int light) {
        var model = loaded.get(entity.mage() ? "skeleton_mage" : "skeleton");
        if (model == null || entity.isInvisible() || entity.deathTime+partialTick>=16) return;
        if (posedModel != model) { posedModel=model;motions.clear(); }
        var motion=motions.computeIfAbsent(entity,e->new NativeSkeletonPlayback(model));
        motion.sample((entity.level().getGameTime()+(double)partialTick)/20.,entity.moving(),entity.phase(),entity.throwProgress(partialTick),
                entity.releaseTime(partialTick),entity.hitTime(partialTick),entity.deathTime>0?(entity.deathTime+partialTick)/20.:0);
        var matrices=motion.pose().matrices();
        stack.pushPose();
        stack.mulPose(Axis.YP.rotationDegrees(180-Mth.rotLerp(partialTick,entity.yRotO,entity.getYRot())));
        float scale=entity.getScale()/16;
        stack.scale(scale,scale,scale);
        int overlay = OverlayTexture.pack(0, OverlayTexture.v(entity.hurtTime > 0 || entity.deathTime > 0));
        var consumer=buffers.getBuffer(RenderType.entityCutout(getTextureLocation(entity)));
        for(var quad:model.quads()){
            int partLight = entity.mage() && quad.sourcePart().startsWith("eyes_") && !quad.sourcePart().endsWith("_outline")
                    ? LightTexture.pack(Math.max(10, LightTexture.block(light)), LightTexture.sky(light)) : light;
            normal.set(quad.normal());matrices[quad.bone()].normal(normalMatrix).transform(normal).normalize();
            for(var v:quad.vertices()){
                matrices[quad.bone()].transformPosition(vertex.set(v[0],v[1],v[2]));
                PortVertex.of(consumer).addVertex(stack.last().pose(),vertex.x,vertex.y,vertex.z).setColor(255,255,255,255).setUv(v[3],v[4])
                        .setOverlay(overlay).setLight(partLight).setNormal(stack.last(),normal.x,normal.y,normal.z).endVertex();
            }
        }
        if(entity.phase()==1&&entity.deathTime==0){
            stack.pushPose();
            if (entity.mage()) {
                float size = Mth.clamp((float) ((entity.throwProgress(partialTick) - .46) * 1.25), 0, .7F);
                if (size > 0) {
                    stack.translate(0, 22.5, -3.6);
                    stack.mulPose(Axis.YP.rotationDegrees((entity.tickCount + partialTick) * 12));
                    stack.scale(size, size, size);
                    drawSpell(stack, buffers, true, 1);
                }
            } else {
                com.stardew.craft.port.PortVertex.mulPose(stack, motion.pose().boneMatrix("throw_socket"));stack.translate(5,8.5,0);
                drawBone(stack,buffers,light);
            }
            stack.popPose();
        }
        stack.popPose();
        super.render(entity, yaw, partialTick, stack, buffers, light);
    }
    static void drawBone(PoseStack stack,MultiBufferSource buffers,int light){
        drawRigid(stack, buffers, "skeleton_bone", light, 1);
    }
    static void drawSpell(PoseStack stack, MultiBufferSource buffers, boolean frost, float alpha) {
        drawRigid(stack, buffers, frost ? "skeleton_frost_spell" : "skeleton_flame_spell", LightTexture.FULL_BRIGHT, alpha);
    }
    private static void drawRigid(PoseStack stack, MultiBufferSource buffers, String variant, int light, float alpha) {
        var model = loaded.get(variant);
        if (model == null) return;
        var skin = texture(variant);
        var consumer = buffers.getBuffer(alpha < 1 ? RenderType.entityTranslucentCull(skin) : RenderType.entityCutout(skin));
        for (var quad : model.quads()) {
            var n = quad.normal();
            for (var v : quad.vertices()) {
                PortVertex.of(consumer).addVertex(stack.last().pose(), v[0], v[1], v[2]).setColor(255, 255, 255, (int) (255 * alpha))
                        .setUv(v[3], v[4]).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light)
                        .setNormal(stack.last(), n[0], n[1], n[2]).endVertex();
            }
        }
    }
}
