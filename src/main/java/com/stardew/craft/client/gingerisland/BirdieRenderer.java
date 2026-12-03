package com.stardew.craft.client.gingerisland;

import com.mojang.blaze3d.vertex.PoseStack;
import com.stardew.craft.client.npcnative.NativeNpcAssets;
import com.stardew.craft.client.npcnative.NativeNpcModel;
import com.stardew.craft.client.npcnative.NativeNpcPose;
import com.stardew.craft.client.npcnative.NativeNpcPoseRenderer;
import com.stardew.craft.cutscene.runtime.EventPlayer;
import com.stardew.craft.entity.ModEntities;
import com.stardew.craft.gingerisland.Birdie;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import com.stardew.craft.port.net.neoforged.fml.common.EventBusSubscriber;
import net.minecraftforge.client.event.EntityRenderersEvent;

@EventBusSubscriber(modid = "stardewcraft", bus = EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class BirdieRenderer extends EntityRenderer<Birdie> {
    private static final ResourceLocation TEXTURE = new ResourceLocation("stardewcraft","textures/entity/npc_native/birdie.png");
    private final NativeNpcPoseRenderer geometry = new NativeNpcPoseRenderer();
    private final java.util.Map<Birdie,com.stardew.craft.client.npcnative.IdleBlinkClock> clocks = new java.util.WeakHashMap<>();
    private NativeNpcModel model;
    private NativeNpcPose pose;

    private BirdieRenderer(EntityRendererProvider.Context context) { super(context); }

    @SubscribeEvent public static void register(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(ModEntities.BIRDIE.get(),BirdieRenderer::new);
    }

    @Override public ResourceLocation getTextureLocation(Birdie actor) { return TEXTURE; }

    @Override public boolean shouldRender(Birdie actor, Frustum view, double x, double y, double z) {
        var story = EventPlayer.get();
        if (story.isRunning() && story.currentEvent() != null
                && (Birdie.INTRO.equals(story.currentEvent().id()) || Birdie.ENDING.equals(story.currentEvent().id()))) return false;
        return actor.shouldRender(x,y,z) && view.isVisible(actor.getBoundingBox().inflate(2));
    }

    @Override public void render(Birdie actor, float yaw, float partialTick, PoseStack stack, MultiBufferSource buffers, int light) {
        var current = NativeNpcAssets.model("birdie");
        if (current == null) return;
        if (current != model) { model = current; pose = new NativeNpcPose(current); clocks.clear(); }
        pose.reset();
        double seconds = (actor.tickCount + partialTick) / 20.0;
        pose.apply("animation.birdie.fishing",seconds);
        double blink = clocks.computeIfAbsent(actor,b -> new com.stardew.craft.client.npcnative.IdleBlinkClock(b.getUUID(),model.profile())).sample(seconds);
        if (blink >= 0) pose.apply("animation.birdie.blink",blink);
        geometry.render(actor,stack,buffers,light,model,pose,actor.getYRot());
    }
}
