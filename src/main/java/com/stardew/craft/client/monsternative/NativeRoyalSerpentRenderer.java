package com.stardew.craft.client.monsternative;

import com.google.gson.Gson;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.stardew.craft.StardewCraft;
import com.stardew.craft.client.npcnative.NativeNpcModel;
import com.stardew.craft.entity.ModEntities;
import com.stardew.craft.entity.monster.RoyalSerpentEntity;
import java.util.List;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.ResourceManagerReloadListener;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import com.stardew.craft.port.net.neoforged.fml.common.EventBusSubscriber;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.client.event.RegisterClientReloadListenersEvent;

import com.stardew.craft.port.PortVertex;
/** Places rigid model pieces on the same networked trail used by the link hitboxes. */
@SuppressWarnings({"null", "removal"})
@EventBusSubscriber(modid = StardewCraft.MODID, bus = EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class NativeRoyalSerpentRenderer extends EntityRenderer<RoyalSerpentEntity> {
    private static final ResourceLocation MODEL = new ResourceLocation(
            StardewCraft.MODID, "monster_native/royal_serpent.json");
    private static final ResourceLocation TEXTURE = new ResourceLocation(
            StardewCraft.MODID, "textures/entity/monster_native/royal_serpent.png");
    private static volatile Mesh mesh;

    private record Piece(float[] pivot, List<NativeNpcModel.Quad> quads) {}
    private record Mesh(Piece head, Piece body, Piece tail) {}

    public NativeRoyalSerpentRenderer(EntityRendererProvider.Context context) {
        super(context);
        shadowRadius = 0;
    }

    @SubscribeEvent public static void register(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(ModEntities.ROYAL_SERPENT.get(), NativeRoyalSerpentRenderer::new);
    }

    @SubscribeEvent public static void reload(RegisterClientReloadListenersEvent event) {
        event.registerReloadListener((ResourceManagerReloadListener)NativeRoyalSerpentRenderer::load);
    }

    private static void load(ResourceManager resources) {
        try (var reader = resources.getResourceOrThrow(MODEL).openAsReader()) {
            NativeNpcModel model = new Gson().fromJson(reader, NativeNpcModel.class);
            if (model.version() != 1 || !TEXTURE.toString().equals(model.texture())) {
                throw new IllegalArgumentException("Royal serpent model and atlas disagree");
            }
            resources.getResourceOrThrow(TEXTURE);
            mesh = new Mesh(readPiece(model, "head"), readPiece(model, "link_one"), readPiece(model, "tail"));
        } catch (Exception exception) {
            throw new IllegalStateException("Cannot load " + MODEL, exception);
        }
    }

    private static Piece readPiece(NativeNpcModel model, String name) {
        for (int index = 0; index < model.bones().size(); index++) {
            var bone = model.bones().get(index);
            if (!name.equals(bone.name())) continue;
            int boneIndex = index;
            var quads = model.quads().stream().filter(quad -> quad.bone() == boneIndex).toList();
            if (quads.isEmpty() || bone.parent() != 0) break;
            return new Piece(bone.origin(), quads);
        }
        throw new IllegalArgumentException("Missing rigid piece: " + name);
    }

    @Override public ResourceLocation getTextureLocation(RoyalSerpentEntity entity) { return TEXTURE; }
    @Override protected boolean shouldShowName(RoyalSerpentEntity entity) { return false; }

    @Override
    public void render(RoyalSerpentEntity entity, float yaw, float partial, PoseStack stack,
                       MultiBufferSource buffers, int light) {
        Mesh model = mesh;
        float deathAge = entity.deathTime == 0 ? 0 : entity.deathTime + partial;
        if (model == null || entity.isInvisible() || deathAge >= RoyalSerpentEntity.DISSOLVE_TICKS) return;
        boolean dying = deathAge > 0;
        VertexConsumer vertices = buffers.getBuffer(dying ? RenderType.entityTranslucentCull(TEXTURE) : RenderType.entityCutout(TEXTURE));
        float phase = deathAge / RoyalSerpentEntity.DISSOLVE_TICKS;
        float fade = phase * phase * (3 - 2 * phase);
        float hit = (float)com.stardew.craft.port.PortJava.clamp(1 - entity.hitTime(partial) / .24, 0, 1);
        int alpha = Math.round((1 - fade) * 255);
        float scale = entity.getScale() / 16 * (1 + .1F * phase);
        Vec3 root = entity.getPosition(partial);
        Vec3 head = root.add(0, entity.getBbHeight() * .5, 0);
        Vec3 drift = entity.deathDrift().scale(7 * (1 - (1 - phase) * (1 - phase)));
        int count = entity.extendedLinks();
        float headYaw = Mth.rotLerp(partial, entity.yRotO, entity.getYRot());
        float headPitch = Mth.lerp(partial, entity.xRotO, entity.getXRot());
        drawPiece(stack, vertices, model.head(), head.subtract(root).add(drift),
                headYaw, headPitch, phase * 178, scale, light, alpha, hit, phase, 0);

        RoyalSerpentEntity.Link[] links = entity.getParts();
        Vec3 leading = head;
        Vec3 center = count == 0 ? head : links[0].renderCenter(partial);
        for (int index = 0; index < count; index++) {
            boolean last = index == count - 1;
            Vec3 next = last ? center : links[index + 1].renderCenter(partial);
            Vec3 forward = leading.subtract(next);
            float partYaw = forward.lengthSqr() > 1e-6
                    ? (float)Math.toDegrees(Math.atan2(-forward.x, forward.z)) : headYaw;
            float partPitch = forward.lengthSqr() > 1e-6
                    ? (float)-Math.toDegrees(Math.atan2(forward.y, forward.horizontalDistance())) : headPitch;
            int localLight = LevelRenderer.getLightColor(entity.level(), BlockPos.containing(center));
            drawPiece(stack, vertices, last ? model.tail() : model.body(), center.subtract(root).add(drift),
                    partYaw, partPitch, phase * (186 + (index % 3) * 12), scale, localLight, alpha, hit, phase,
                    (index + 1F) / count);
            leading = center;
            center = next;
        }
        super.render(entity, yaw, partial, stack, buffers, light);
    }

    private static void drawPiece(PoseStack stack, VertexConsumer vertices, Piece piece, Vec3 local,
                                  float yaw, float pitch, float roll, float scale, int light, int alpha,
                                  float hit, float death, float alongBody) {
        stack.pushPose();
        stack.translate(local.x, local.y, local.z);
        stack.mulPose(Axis.YP.rotationDegrees(180 - yaw));
        stack.mulPose(Axis.XP.rotationDegrees(-pitch));
        if (roll != 0) stack.mulPose(Axis.ZP.rotationDegrees(roll));
        stack.scale(scale, scale, scale);
        float[] origin = piece.pivot();
        PoseStack.Pose pose = stack.last();
        // The shared hit clock briefly warms the whole body; death fades from red at the head to amber at the tail.
        int green = Math.round(255 - Math.max(hit * 77, death * (118 - alongBody * 74)));
        int blue = Math.round(255 - Math.max(hit * 73, death * 153));
        for (var quad : piece.quads()) {
            float[] normal = quad.normal();
            for (var v : quad.vertices()) {
                PortVertex.of(vertices).addVertex(pose.pose(), v[0] - origin[0], v[1] - origin[1], v[2] - origin[2])
                        .setColor(255, green, blue, alpha).setUv(v[3], v[4]).setOverlay(OverlayTexture.NO_OVERLAY)
                        .setLight(light).setNormal(pose, normal[0], normal[1], normal[2]).endVertex();
            }
        }
        stack.popPose();
    }
}
