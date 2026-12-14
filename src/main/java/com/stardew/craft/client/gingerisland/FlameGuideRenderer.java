package com.stardew.craft.client.gingerisland;

import com.google.gson.Gson;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.stardew.craft.StardewCraft;
import com.stardew.craft.client.npcnative.NativeNpcModel;
import com.stardew.craft.client.npcnative.NativeNpcPose;
import com.stardew.craft.client.npcnative.NativeNpcPoseRenderer;
import com.stardew.craft.gingerisland.IslandFlameGuide.Site;
import java.lang.ref.WeakReference;
import java.util.EnumMap;
import java.util.function.BiConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManagerReloadListener;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import com.stardew.craft.port.net.neoforged.fml.common.EventBusSubscriber;
import net.minecraftforge.client.event.RegisterClientReloadListenersEvent;
import net.minecraftforge.client.event.RenderLevelStageEvent;

import com.stardew.craft.port.PortVertex;
@EventBusSubscriber(modid = StardewCraft.MODID, value = Dist.CLIENT)
public final class FlameGuideRenderer {
    private static final NativeNpcPoseRenderer geometry = new NativeNpcPoseRenderer();
    private static NativeNpcModel model;
    private static NativeNpcPose pose;
    private static WeakReference<ClientLevel> world = new WeakReference<>(null);
    private static final EnumMap<Site,Long> launches = new EnumMap<>(Site.class);
    private static int waiting;
    private FlameGuideRenderer() {}

    @EventBusSubscriber(modid = StardewCraft.MODID, bus = EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
    public static final class Assets {
        @SubscribeEvent public static void reload(RegisterClientReloadListenersEvent event) {
            event.registerReloadListener((ResourceManagerReloadListener) resources -> {
                var id = new ResourceLocation(StardewCraft.MODID, "island_actor_native/flame_guide.json");
                try (var reader = resources.getResourceOrThrow(id).openAsReader()) {
                    model = new Gson().fromJson(reader, NativeNpcModel.class);
                    resources.getResourceOrThrow(new ResourceLocation(model.texture()));
                    pose = new NativeNpcPose(model);
                } catch (Exception error) { throw new IllegalStateException("Cannot load island flame guide", error); }
            });
        }
    }

    private static Vec3 riverOffset = Vec3.ZERO;
    // Island-instance copies are shifted from the authored sites; zero outside that dimension.
    private static Vec3 islandOffset = Vec3.ZERO;

    private static Vec3 position(Site site, double progress) {
        var at = site.feet.lerp(site.end, progress);
        return (site == Site.RIVER ? at.add(riverOffset) : at).add(islandOffset);
    }

    public static void sync(int visible, int departing) {
        var viewer = Minecraft.getInstance().player;
        var shift = viewer == null ? net.minecraft.core.BlockPos.ZERO
                : com.stardew.craft.gingerisland.IslandInstanceSlots.translation(viewer.level(), viewer.blockPosition());
        islandOffset = Vec3.atLowerCornerOf(shift);
        boolean interior = viewer != null && com.stardew.craft.gingerisland.VolcanoPassages.inside(viewer.blockPosition().subtract(shift),
                com.stardew.craft.gingerisland.VolcanoPassages.ZERO);
        riverOffset = interior ? Vec3.atLowerCornerOf(com.stardew.craft.gingerisland.VolcanoPassages.WORKSHOP_OFFSET) : Vec3.ZERO;
        var level = Minecraft.getInstance().level;
        if (world.get() != level) {
            launches.clear();
            world = new WeakReference<>(level);
        }
        waiting = visible;
        if (level != null) for (var site : sites) {
            if ((departing & site.bit()) != 0) launches.put(site, level.getGameTime());
        }
    }

    private static final Site[] sites = Site.values();
    // This existing resource is the original 12 x 7 LooseSprites/shadow sprite.
    private static final ResourceLocation SHADOW = new ResourceLocation(StardewCraft.MODID,
            "textures/gui/desert_festival/race/shadow.png");

    private static double progress(Site site, double age) {
        // 4 pixels per source update, accelerating by .04. Convert 64 source pixels to one block.
        double frames = age * 3;
        return (4 * frames + .02 * frames * (frames - 1)) / (64 * (site.feet.z - site.end.z));
    }

    public static void forEachLight(ClientLevel level, float partial, BiConsumer<Site, Vec3> add) {
        if (world.get() != level || waiting == 0 && launches.isEmpty()) return;
        double now = level.getGameTime() + partial;
        for (var site : sites) {
            Long launch = launches.get(site);
            if (launch == null && (waiting & site.bit()) == 0) continue;
            double fraction = launch == null ? 0 : progress(site, Math.max(0, now - launch));
            if (fraction < 1) add.accept(site, position(site, fraction).add(0, 1.4, 0));
        }
    }

    private static void shadow(ClientLevel level, Vec3 at, Vec3 camera, PoseStack stack, MultiBufferSource buffers) {
        var top = at.add(0, 1.3, 0);
        var hit = level.clip(new com.stardew.craft.port.PortClipContext(top, at.add(0, -2, 0), ClipContext.Block.COLLIDER,
                ClipContext.Fluid.NONE, net.minecraft.world.phys.shapes.CollisionContext.empty()));
        if (hit.getType() != HitResult.Type.BLOCK || hit.getDirection() != net.minecraft.core.Direction.UP) return;
        var pos = hit.getLocation().subtract(camera);
        stack.pushPose();
        stack.translate(pos.x, pos.y + .012, pos.z);
        var matrix = stack.last().pose();
        var vertices = buffers.getBuffer(RenderType.entityTranslucent(SHADOW));
        shadowVertex(vertices, matrix, -.375F, -.22F, 0, 0);
        shadowVertex(vertices, matrix, -.375F,  .22F, 0, 1);
        shadowVertex(vertices, matrix,  .375F,  .22F, 1, 1);
        shadowVertex(vertices, matrix,  .375F, -.22F, 1, 0);
        stack.popPose();
    }

    private static void shadowVertex(VertexConsumer vertices, Matrix4f matrix, float x, float z, float u, float v) {
        PortVertex.of(vertices).addVertex(matrix, x, 0, z).setColor(255, 255, 255, 200).setUv(u, v)
                .setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(0, 1, 0).endVertex();
    }

    @SubscribeEvent public static void render(RenderLevelStageEvent event) {
        var mc = Minecraft.getInstance();
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_ENTITIES || mc.level == null
                || mc.level != world.get() || pose == null || waiting == 0 && launches.isEmpty()) return;
        var camera = event.getCamera().getPosition();
        var stack = event.getPoseStack();
        var buffers = mc.renderBuffers().bufferSource();
        double now = mc.level.getGameTime() + event.getPartialTick();
        for (var site : sites) {
            Long launch = launches.get(site);
            if (launch == null && (waiting & site.bit()) == 0) continue;
            double age = launch == null ? 0 : Math.max(0, now - launch);
            double progress = progress(site, age);
            if (progress >= 1) { launches.remove(site); continue; }
            var at = position(site, progress);
            double hoverTime = (launch == null ? now : launch) / 20.0;
            pose.reset();
            pose.apply("animation.flame.hover", hoverTime);
            pose.apply("animation.flame.flicker", now / 20);
            if (launch != null) {
                pose.blend("animation.flame.travel", age / 20, Math.min(1, age / 5.6));
                pose.apply("animation.flame.turn_away", age / 20);
            }
            shadow(mc.level, at, camera, stack, buffers);
            stack.pushPose();
            stack.translate(at.x - camera.x, at.y + .62 - camera.y, at.z - camera.z);
            stack.mulPose(Axis.YP.rotationDegrees(180));
            stack.scale(1F / 16, 1F / 16, 1F / 16);
            geometry.renderGeometry(stack, buffers, LightTexture.FULL_BRIGHT, model, pose);
            stack.popPose();
        }
    }
}
