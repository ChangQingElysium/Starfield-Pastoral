package com.stardew.craft.client.gingerisland;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.stardew.craft.client.npcnative.NativeNpcModel;
import com.stardew.craft.client.npcnative.NativeNpcPose;
import com.stardew.craft.entity.ModEntities;
import com.stardew.craft.gingerisland.CoveParrot;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import com.stardew.craft.port.net.neoforged.fml.common.EventBusSubscriber;
import net.minecraftforge.client.event.EntityRenderersEvent;

@EventBusSubscriber(modid="stardewcraft",bus=EventBusSubscriber.Bus.MOD,value=Dist.CLIENT)
public final class CoveParrotRenderer extends EntityRenderer<CoveParrot> {
    private final NativeNpcModel[] models = new NativeNpcModel[4];
    private static final class BirdPose {
        final NativeNpcPose current, previous;
        CoveParrot.Motion motion;
        float changed;
        BirdPose(NativeNpcModel model) {
            current = new NativeNpcPose(model);
            previous = new NativeNpcPose(model);
        }
    }
    private final java.util.Map<CoveParrot, BirdPose> birds = new java.util.WeakHashMap<>();
    private CoveParrotRenderer(EntityRendererProvider.Context context) { super(context); }

    @SubscribeEvent public static void register(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(ModEntities.COVE_PARROT.get(), CoveParrotRenderer::new);
    }
    @Override public ResourceLocation getTextureLocation(CoveParrot bird) {
        return new ResourceLocation(ParrotConstruction.parrot(bird.color()).model().texture());
    }
    @Override public void render(CoveParrot bird, float yaw, float partial, PoseStack stack, MultiBufferSource buffers, int light) {
        int index = bird.color();
        var actor = ParrotConstruction.parrot(index);
        if (actor==null) return;
        if (models[index]!=actor.model()) {
            models[index]=actor.model();
            birds.keySet().removeIf(b -> b.color() == index);
        }
        String clip = switch (bird.motion()) {
            case TAKEOFF -> "takeoff";
            case FLAP -> "fly_fast";
            case GLIDE -> "fly_slow";
            case LAND -> "land_on_perch";
            case PERCHED -> "perched_idle";
        };
        double age = Math.max(0,bird.level().getGameTime()-bird.since()+partial)/20.0;
        var state = birds.computeIfAbsent(bird, key -> new BirdPose(actor.model()));
        var pose = state.current;
        float frame = bird.tickCount + partial;
        if (state.motion != bird.motion()) {
            state.previous.copyFrom(pose);
            state.changed = state.motion == null ? frame - 4 : frame;
            state.motion = bird.motion();
        }
        pose.reset();
        pose.apply("animation.parrot."+clip, age);
        float blend = Mth.clamp((frame - state.changed) / 4, 0, 1);
        if (blend < 1) pose.blendFrom(state.previous, 1 - blend * blend * (3 - 2 * blend));
        stack.pushPose();
        stack.mulPose(Axis.YP.rotationDegrees(180-Mth.rotLerp(partial,bird.yRotO,bird.getYRot())));
        stack.scale(1/16F,1/16F,1/16F);
        HutActors.geometry.renderGeometry(stack,buffers,light,actor.model(),pose);
        stack.popPose();
        super.render(bird,yaw,partial,stack,buffers,light);
    }
}
