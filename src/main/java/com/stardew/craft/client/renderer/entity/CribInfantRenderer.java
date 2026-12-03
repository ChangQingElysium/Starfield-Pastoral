package com.stardew.craft.client.renderer.entity;

import com.google.gson.Gson;
import com.mojang.blaze3d.vertex.PoseStack;
import com.stardew.craft.client.npcnative.NativeNpcModel;
import com.stardew.craft.client.npcnative.NativeNpcPose;
import com.stardew.craft.client.npcnative.NativeNpcPoseRenderer;
import com.stardew.craft.entity.ModEntities;
import com.stardew.craft.npc.runtime.CribInfant;
import java.io.IOException;
import java.io.UncheckedIOException;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManagerReloadListener;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import com.stardew.craft.port.net.neoforged.fml.common.EventBusSubscriber;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.client.event.RegisterClientReloadListenersEvent;

@EventBusSubscriber(modid="stardewcraft",bus=EventBusSubscriber.Bus.MOD,value=Dist.CLIENT)
public final class CribInfantRenderer extends EntityRenderer<CribInfant> {
    private static volatile java.util.Map<String,NativeNpcModel> models = java.util.Map.of();
    private final NativeNpcPoseRenderer geometry = new NativeNpcPoseRenderer();
    private NativeNpcModel drawn;
    private NativeNpcPose pose;

    public CribInfantRenderer(EntityRendererProvider.Context context) { super(context); }

    @SubscribeEvent public static void register(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(ModEntities.CRIB_INFANT.get(),CribInfantRenderer::new);
    }

    @SubscribeEvent public static void reload(RegisterClientReloadListenersEvent event) {
        event.registerReloadListener((ResourceManagerReloadListener) resources -> {
            var loaded = new java.util.HashMap<String,NativeNpcModel>();
            for (String name : java.util.List.of("newborn","infant","crawler","crawler_sitting","toddler","toddler_girl")) {
                var id = new ResourceLocation("stardewcraft","native_models/entity/household_"+name+".json");
                try (var reader = resources.getResourceOrThrow(id).openAsReader()) {
                    loaded.put(name,new Gson().fromJson(reader,NativeNpcModel.class));
                } catch (IOException ex) { throw new UncheckedIOException(ex); }
            }
            models = java.util.Map.copyOf(loaded);
        });
    }

    private static String modelName(CribInfant child) {
        if (child.toddlerState() >= 0) return child.girl() ? "toddler_girl" : "toddler";
        int crawl = child.crawlState();
        if (crawl < 0) return child.awake() ? "infant" : "newborn";
        return crawl < 4 ? "crawler" : crawl < 6 ? "crawler_sitting" : "newborn";
    }

    @Override public ResourceLocation getTextureLocation(CribInfant child) {
        return texture(child,0);
    }

    private static ResourceLocation texture(CribInfant child,float partial) {
        String name = child.crawlState()==6 ? "crawler_sleep" : modelName(child);
        String sleep = child.toddlerEyesClosed(partial) ? "_sleep" : "";
        return new ResourceLocation("stardewcraft","textures/entity/household/"+name
                +(child.dark() ? "_dark" : "")+sleep+".png");
    }

    @Override public boolean shouldRender(CribInfant child,net.minecraft.client.renderer.culling.Frustum frustum,double x,double y,double z) {
        if (child.isFestivalChild()) {
            var scene = com.stardew.craft.cutscene.runtime.EventPlayer.get().currentEvent();
            if (scene != null && com.stardew.craft.festival.WinterStarFestivalService.RETURN_GIFT_CUTSCENE_ID.equals(scene.id())) return false;
        }
        return super.shouldRender(child,frustum,x,y,z);
    }

    @Override public void render(CribInfant child,float yaw,float partial,PoseStack stack,MultiBufferSource buffers,int light) {
        int state = child.crawlState();
        var current = models.get(modelName(child));
        if (current == null) return;
        if (drawn != current) { drawn = current; pose = new NativeNpcPose(drawn); }
        pose.reset();
        float bodyYaw = child.getYRot();
        stack.pushPose();
        if (child.toddlerState() >= 0) {
            bodyYaw += 180;
            pose.apply(child.toddlerClip(),child.toddlerPoseSeconds(partial));
        } else if (state >= 0 && state < 6) {
            bodyYaw += 180; // This baby's face is painted on the south side.
            pose.apply(state < 4 ? "crawl" : state == 4 ? "sit_play" : "sit_look",(child.tickCount+partial)/20.0);
        } else if (child.awake()) {
            // South face looks toward the foot of the crib. The headboard is behind the baby.
            var holder = child.holder() < 0 ? null : child.level().getEntity(child.holder());
            if (holder instanceof net.minecraft.world.entity.player.Player player) {
                float t = child.progress(partial);
                double reach = net.minecraft.util.Mth.smoothstep(Math.min(1,Math.min(t,1-t)/.18));
                double flight = com.stardew.craft.port.PortJava.clamp((t-.18)/.64,0,1);
                var toward = player.getViewVector(partial).multiply(1,0,1).normalize();
                var hands = player.getPosition(partial).add(toward.scale(.95)).add(0,1.03,0);
                var offset = hands.subtract(child.position()).scale(reach);
                stack.translate(offset.x,offset.y+4*flight*(1-flight)*child.throwHeight(),offset.z);
                bodyYaw = player.getViewYRot(partial);
                pose.apply("play_toss",t);
            } else {
                pose.apply("crib_wave", (child.tickCount + partial) / 20.0);
            }
        }
        geometry.render(child,stack,buffers,light,drawn,pose,bodyYaw,texture(child,partial).toString());
        if (child.toddlerState() >= 0 && !child.isInvisible() && !child.hat().isEmpty()) {
            NativeNpcPoseRenderer.applyModelTransform(stack,drawn,bodyYaw);
            com.stardew.craft.port.PortVertex.mulPose(stack, pose.boneMatrix("head"));
            stack.translate(0,19.7,0);
            com.stardew.craft.client.render.PetHatRenderer.render(child.hat(),stack,buffers,light,1F);
        }
        stack.popPose();
    }
}
