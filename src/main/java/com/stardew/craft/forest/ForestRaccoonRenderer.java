package com.stardew.craft.forest;

import com.google.gson.Gson;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.stardew.craft.client.pet.PetNativeAssets;
import com.stardew.craft.client.pet.PetPose;
import com.stardew.craft.entity.ModEntities;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.WeakHashMap;
import java.util.zip.GZIPInputStream;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManagerReloadListener;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import com.stardew.craft.port.net.neoforged.fml.common.EventBusSubscriber;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.client.event.RegisterClientReloadListenersEvent;

@EventBusSubscriber(modid = "stardewcraft", bus = EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class ForestRaccoonRenderer extends EntityRenderer<ForestRaccoon> {
    private static final ResourceLocation COAT = new ResourceLocation("stardewcraft:textures/entity/forest/raccoon.png");
    private static final ResourceLocation MRS_COAT = new ResourceLocation("stardewcraft:textures/entity/forest/mrs_raccoon.png");
    private static PetNativeAssets.Asset adult;
    private final Map<ForestRaccoon, PetPose> poses = new WeakHashMap<>();

    public ForestRaccoonRenderer(EntityRendererProvider.Context context) {
        super(context);
        shadowRadius = .30F;
    }

    @SubscribeEvent public static void register(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(ModEntities.FOREST_RACCOON.get(), ForestRaccoonRenderer::new);
    }

    @SubscribeEvent public static void reload(RegisterClientReloadListenersEvent event) {
        event.registerReloadListener((ResourceManagerReloadListener) resources -> {
            var source = new ResourceLocation("stardewcraft:forest/raccoon_classic.json.gz");
            try (var reader = new InputStreamReader(new GZIPInputStream(resources.open(source)), StandardCharsets.UTF_8)) {
                adult = new Gson().fromJson(reader, PetNativeAssets.Asset.class);
                resources.getResourceOrThrow(COAT);
                resources.getResourceOrThrow(MRS_COAT);
                RaccoonKits.load(resources);
            } catch (Exception e) {
                throw new IllegalStateException("Cannot load forest raccoon", e);
            }
        });
    }

    @Override public ResourceLocation getTextureLocation(ForestRaccoon actor) { return actor.wife() ? MRS_COAT : COAT; }

    @Override public boolean shouldRender(ForestRaccoon actor, net.minecraft.client.renderer.culling.Frustum view,
                                          double x, double y, double z) {
        return super.shouldRender(actor, view, x, y, z)
                || actor.kits() > 0 && actor.shouldRender(x, y, z) && view.isVisible(RaccoonKits.BOUNDS);
    }

    @Override public void render(ForestRaccoon actor, float yaw, float partial, PoseStack stack, MultiBufferSource buffers, int light) {
        var player = Minecraft.getInstance().player;
        if (player == null || adult == null) return;
        var pose = poses.get(actor);
        if (pose == null || pose.asset != adult) {
            pose = new PetPose(adult);
            poses.put(actor, pose);
        }
        double time = (actor.tickCount + partial) / 20.;
        boolean close = actor.distanceToSqr(player) < 16;
        double reaction = (actor.tickCount - actor.reactionTick + partial) / 20.;
        String clip = reaction < .8 ? "alert" : close ? "idle" : time % 8 < 3.2 ? "look_around" : "sit_idle";
        if (actor.wife() && reaction >= .8) clip = time % 13.2 > 10 ? "look_around" : "idle";
        double song = RaccoonFamilySong.elapsed(partial);
        if (!actor.wife() && actor.kits() > 0) RaccoonKits.render(actor, partial, stack, buffers, song);
        double clipTime = time;
        if (song >= 0) {
            clip = song < 628 ? "sit_idle" : song < 818 ? "duet_step" : "duet_nuzzle";
            clipTime = song < 628 ? song / 20 : (song - (song < 818 ? 628 : 818)) / 20;
            if (actor.wife() && song >= 628 && song < 818) clipTime += .594;
        }
        double duration = adult.clips().get(clip).length();
        pose.sample(clip, clip.equals("alert") ? reaction : clipTime % duration, 0, time);
        double dx = player.getX() - actor.getX(), dz = player.getZ() - actor.getZ();
        if (close && dx * dx + dz * dz > .01) yaw = (float) Math.toDegrees(Math.atan2(-dx, dz));
        stack.pushPose();
        if (song >= 0) {
            double approach = com.stardew.craft.port.PortJava.clamp((song - 628) / 190, 0, 1);
            stack.translate((actor.wife() ? -1 : 1) * .25 * approach, 0, 0);
            float turn = (float) com.stardew.craft.port.PortJava.clamp((song - 620) / 8, 0, 1);
            float settle = (float) com.stardew.craft.port.PortJava.clamp((song - 818) / 9, 0, 1);
            yaw = (actor.wife() ? 1 : -1) * (16 + 74 * turn - 6 * settle);
        }
        stack.mulPose(Axis.YP.rotationDegrees(180 - yaw));
        stack.scale(1 / 16f, 1 / 16f, 1 / 16f);
        pose.render(stack, buffers.getBuffer(RenderType.entityCutout(getTextureLocation(actor))), light);
        stack.popPose();
        super.render(actor, yaw, partial, stack, buffers, light);
    }
}
