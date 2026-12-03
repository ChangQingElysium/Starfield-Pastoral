package com.stardew.craft.client.monsternative;

import com.google.gson.Gson;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.stardew.craft.client.npcnative.NativeNpcModel;
import com.stardew.craft.client.npcnative.NativeNpcPose;
import com.stardew.craft.client.npcnative.NativeNpcPoseRenderer;
import com.stardew.craft.entity.ModEntities;
import com.stardew.craft.entity.monster.MineLeaperEntity;
import java.util.List;
import java.util.WeakHashMap;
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

@SuppressWarnings("removal")
@EventBusSubscriber(modid = "stardewcraft", bus = EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class NativeLeaperRenderer extends EntityRenderer<MineLeaperEntity> {
    private static final ResourceLocation MODEL = new ResourceLocation("stardewcraft:monster_native/leaper.json");
    private static final ResourceLocation TEXTURE = new ResourceLocation("stardewcraft:textures/entity/monster_native/leaper.png");
    private static final String PREFIX = "animation.leaper.";
    private static final List<String> CLIPS = List.of("idle", "leap", "land");
    private static volatile NativeNpcModel model;
    private NativeNpcModel previousModel;
    private final WeakHashMap<MineLeaperEntity, Motion> motions = new WeakHashMap<>();
    private final NativeNpcPoseRenderer geometry = new NativeNpcPoseRenderer();

    public NativeLeaperRenderer(EntityRendererProvider.Context context) {
        super(context);
        shadowRadius = .33F;
    }

    @SubscribeEvent public static void register(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(ModEntities.LEAPER.get(), NativeLeaperRenderer::new);
    }

    @SubscribeEvent public static void reload(RegisterClientReloadListenersEvent event) {
        event.registerReloadListener((ResourceManagerReloadListener) resources -> {
            try (var reader = resources.openAsReader(MODEL)) {
                var loaded = new Gson().fromJson(reader, NativeNpcModel.class);
                if (loaded == null || loaded.version() != 1 || loaded.quads().isEmpty()
                        || !TEXTURE.toString().equals(loaded.texture())
                        || CLIPS.stream().anyMatch(clip -> !loaded.clips().containsKey(PREFIX + clip)))
                    throw new IllegalArgumentException("Incomplete leaper asset");
                resources.getResourceOrThrow(TEXTURE);
                model = loaded;
            } catch (Exception error) {
                throw new IllegalStateException("Cannot reload " + MODEL, error);
            }
        });
    }

    @Override public ResourceLocation getTextureLocation(MineLeaperEntity leaper) { return TEXTURE; }
    @Override protected boolean shouldShowName(MineLeaperEntity leaper) { return false; }

    @Override public void render(MineLeaperEntity leaper, float yaw, float partial, PoseStack stack,
                                 MultiBufferSource buffers, int light) {
        var current = model;
        if (current == null || leaper.isInvisible()) return;
        float death = leaper.deathTime > 0 ? (leaper.deathTime + partial) / 10F : 0F;
        if (death >= 1) return;
        if (previousModel != current) {
            motions.clear();
            previousModel = current;
        }
        var motion = motions.computeIfAbsent(leaper, key -> new Motion(current));
        motion.sample(leaper, partial);

        stack.pushPose();
        stack.mulPose(Axis.YP.rotationDegrees(180 - Mth.rotLerp(partial, leaper.yRotO, leaper.getYRot())));
        if (death > 0) {
            stack.translate(0, .31, 0);
            stack.mulPose(Axis.ZP.rotationDegrees(80 * death));
            stack.translate(0, -.31, 0);
        }
        stack.scale(1F / 16, 1F / 16, 1F / 16);
        geometry.renderGeometry(stack, buffers, light, current, motion.pose, 1 - death,
                leaper.hurtTime > 0 ? 0xffa298 : 0xffffff);
        stack.popPose();
        super.render(leaper, yaw, partial, stack, buffers, light);
    }

    private static final class Motion {
        private final NativeNpcPose pose, previous;
        private int sequence = -1;
        private double changed;

        Motion(NativeNpcModel model) {
            pose = new NativeNpcPose(model);
            previous = new NativeNpcPose(model);
        }

        void sample(MineLeaperEntity leaper, float partial) {
            double time = (leaper.level().getGameTime() + (double) partial) / 20;
            if (sequence != leaper.actionSequence()) {
                previous.copyFrom(pose);
                changed = sequence < 0 ? time - .1 : time;
                sequence = leaper.actionSequence();
            }
            int phase = Mth.clamp(leaper.phase(), MineLeaperEntity.IDLE, MineLeaperEntity.LAND);
            pose.reset();
            pose.apply(PREFIX + CLIPS.get(phase), phase == MineLeaperEntity.IDLE ? time : leaper.animationTime(partial));
            double t = com.stardew.craft.port.PortJava.clamp((time - changed) / .1, 0, 1);
            pose.blendFrom(previous, 1 - t * t * (3 - 2 * t));
            if (phase != MineLeaperEntity.LEAP && leaper.hurtTime > 0 && leaper.deathTime == 0) {
                float elapsed = com.stardew.craft.port.PortJava.clamp((10 - leaper.hurtTime + partial) / 5F, 0F, 1F);
                pose.addRotation("head", (float) Math.sin(Math.PI * elapsed) * 11F, 0, 0);
            }
        }
    }
}
