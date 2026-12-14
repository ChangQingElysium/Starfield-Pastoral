package com.stardew.craft.client.cutscene;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.stardew.craft.StardewCraft;
import com.stardew.craft.client.npcnative.NativeNpcPose;
import com.stardew.craft.client.pet.PetNativeAssets;
import com.stardew.craft.client.pet.PetPose;
import com.stardew.craft.cutscene.runtime.EventActorEntity;
import com.stardew.craft.cutscene.runtime.EventPlayer;
import com.stardew.craft.event.TownKennel;
import com.google.gson.Gson;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.zip.GZIPInputStream;
import net.minecraft.server.packs.resources.ResourceManagerReloadListener;
import net.neoforged.neoforge.client.event.RegisterClientReloadListenersEvent;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.Sheets;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ModelEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import org.joml.Vector3f;

@EventBusSubscriber(modid = StardewCraft.MODID, value = Dist.CLIENT)
public final class AlexDustyScene {
    private static final String EVENT = "alex_town_dusty";
    private static final Vec3 DOOR = new Vec3(42.75, 64, 10.7);
    private static final float DOG_ROTATION = 119;
    private static final ResourceLocation COAT = ResourceLocation.fromNamespaceAndPath(
            StardewCraft.MODID, "textures/entity/event/dusty.png");
    private static PetNativeAssets.Asset asset;
    private static final ModelResourceLocation STEAK = ModelResourceLocation.standalone(
            ResourceLocation.fromNamespaceAndPath(StardewCraft.MODID, "event/alex/steak"));
    private static PetPose dog;
    private static int lastDrop;
    private AlexDustyScene() {}

    public static boolean isGesture(String name) {
        return "dusty_offer".equals(name) || "dusty_reflect".equals(name);
    }

    public static void gesture(NativeNpcPose pose, String name, double age) {
        float t = Mth.clamp((float) age / 7, 0, 1);
        float w = t * t * (3 - 2 * t);
        if ("dusty_reflect".equals(name)) {
            pose.addRotation("head", -13 * w, 0, -3 * w);
            return;
        }
        pose.addRotation("arm_left", 36 * w, -6 * w, 4 * w);
        pose.addRotation("forearm_left", 47 * w, 2 * w, 0);
        pose.addRotation("head", -6 * w, 0, 0);
    }

    public static void steak(NativeNpcPose pose, float yaw, float ground, PoseStack stack,
                             MultiBufferSource buffers, int light) {
        var palm = pose.boneMatrix("forearm_left").transformPosition(new Vector3f(5.4f, 10.9f, -1.85f));
        stack.pushPose();
        stack.mulPose(Axis.YP.rotationDegrees(180 - yaw));
        stack.translate(palm.x / 16, (ground + palm.y + .8) / 16, (palm.z - 1.25) / 16);
        stack.mulPose(Axis.YP.rotationDegrees(-48));
        stack.mulPose(Axis.XP.rotationDegrees(42));
        stack.scale(.49f, .49f, 1.25f);
        stack.translate(-.5, -.5, -.5);
        var mc = Minecraft.getInstance();
        mc.getBlockRenderer().getModelRenderer().renderModel(stack.last(), buffers.getBuffer(Sheets.cutoutBlockSheet()),
                null, mc.getModelManager().getModel(STEAK), 1, 1, 1, light, OverlayTexture.NO_OVERLAY);
        stack.popPose();
    }

    @SubscribeEvent public static void kennel(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_ENTITIES) return;
        var story = EventPlayer.get();
        var mc = Minecraft.getInstance();
        if (mc.level == null || asset == null) return;
        boolean window = AlexDinnerScene.dogAtWindow();
        boolean scene = story.isRunning() && (window || EVENT.equals(story.currentEvent().id()));
        Vec3 origin = window ? new Vec3(22.02, 36.99, -4.53) : DOOR;
        if (!scene && (event.getCamera().getPosition().distanceToSqr(origin) > 96 * 96
                || !TownKennel.isPresent(mc.level))) {
            dog = null;
            return;
        }
        var alex = scene && story.getActor("alex") instanceof EventActorEntity actor ? actor : null;
        if (scene && alex == null) return;
        if (dog == null || dog.asset != asset) {
            dog = new PetPose(asset);
            lastDrop = -1;
        }
        float partial = event.getPartialTick().getGameTimeDeltaPartialTick(false);
        double age = alex == null ? 0 : mc.level.getGameTime() + partial - alex.getCustomAnimationStartTick();
        boolean excited = alex != null && "dusty_offer".equals(alex.getCustomAnimationName());
        double time = ((scene ? story.presentationTick() : mc.level.getGameTime()) + partial) / 20.;
        // Six waiting frames at 500 ms each, then four panting frames at 80 ms each.
        String clip = excited || window ? "steak_pant" : "kennel_wait";
        dog.sample(clip, excited ? age / 20 : time, excited ? 1 : 0, (mc.level.getGameTime() + partial) / 20.);
        var stack = event.getPoseStack();
        var camera = origin.subtract(event.getCamera().getPosition());
        stack.pushPose();
        stack.translate(camera.x, camera.y, camera.z);
        stack.mulPose(Axis.YP.rotationDegrees(window ? 173 : DOG_ROTATION));
        stack.scale(1 / 16f, 1 / 16f, 1 / 16f);
        var layer = RenderType.entityCutout(COAT);
        var buffers = mc.renderBuffers().bufferSource();
        dog.render(stack, buffers.getBuffer(layer), LevelRenderer.getLightColor(mc.level, BlockPos.containing(window ? origin.add(0, 0, 1.8) : origin)));
        stack.popPose();
        buffers.endBatch(layer);

        if (excited && age > 4 && (int)(age / 10) != lastDrop) {
            lastDrop = (int)(age / 10);
            var lip = dog.pose.world[dog.pose.index("jaw")].transformPosition(new Vector3f(1.9f, -.64f, -4.05f));
            var drop = DOOR.add(new Vec3(lip.x / 16, lip.y / 16, lip.z / 16)
                    .yRot((float)Math.toRadians(DOG_ROTATION)));
            mc.level.addParticle(ParticleTypes.FALLING_WATER, drop.x, drop.y, drop.z, 0, 0, 0);
        }
    }

    @EventBusSubscriber(modid = StardewCraft.MODID, bus = EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
    public static final class Models {
        @SubscribeEvent public static void reload(RegisterClientReloadListenersEvent event) {
            event.registerReloadListener((ResourceManagerReloadListener) resources -> {
                var path = ResourceLocation.fromNamespaceAndPath(StardewCraft.MODID, "pet_native/dusty.json.gz");
                try (var reader = new InputStreamReader(new GZIPInputStream(resources.open(path)), StandardCharsets.UTF_8)) {
                    resources.getResourceOrThrow(COAT);
                    asset = new Gson().fromJson(reader, PetNativeAssets.Asset.class);
                } catch (java.io.IOException e) {
                    throw new IllegalStateException("Cannot load Dusty", e);
                }
            });
        }
        @SubscribeEvent public static void register(ModelEvent.RegisterAdditional event) { event.register(STEAK); }
    }
}
