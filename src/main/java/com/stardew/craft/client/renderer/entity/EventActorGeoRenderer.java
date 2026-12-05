package com.stardew.craft.client.renderer.entity;

import com.stardew.craft.client.model.entity.EventActorGeoModel;
import com.stardew.craft.cutscene.runtime.EventActorEntity;
import com.stardew.craft.cutscene.data.KrobusCove;
import com.stardew.craft.client.npcnative.NativeNpcAssets;
import com.stardew.craft.client.npcnative.NativeSamRenderer;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import com.stardew.craft.client.model.nativebb.BlockbenchEntityRenderer;
import com.stardew.craft.client.model.nativebb.BlockbenchFrame;
import com.stardew.craft.client.npcnative.CinemaSnackProp;

/**
 * Renderer for {@link EventActorEntity}.
 * Uses the same resource-driven model selection as real NPCs. Scripted animation
 * requests must never swap an available native character back to its legacy model.
 */
public class EventActorGeoRenderer extends EntityRenderer<EventActorEntity> {
    private final com.stardew.craft.client.npcnative.BoatRepairActors repairActors = new com.stardew.craft.client.npcnative.BoatRepairActors();
    private final BlockbenchEntityRenderer<EventActorEntity> legacy;
    private final EntityRendererProvider.Context context;
    private final java.util.Map<String,NativeSamRenderer<EventActorEntity>> nativeRenderers;

    public EventActorGeoRenderer(EntityRendererProvider.Context context) {
        super(context);
        legacy=new BlockbenchEntityRenderer<>(context,new EventActorGeoModel()) {
            private final CinemaSnackProp snack = new CinemaSnackProp();
            private CinemaSnackProp.Held held;

            @Override protected void poseExtras(EventActorEntity actor, BlockbenchFrame frame, float partialTick) {
                held = snack.pose(actor, frame.model(), frame.pose(), partialTick);
            }
            @Override protected void renderExtras(EventActorEntity actor, BlockbenchFrame frame, PoseStack stack,
                                                   MultiBufferSource buffers, float partialTick, int light, int overlay) {
                CinemaSnackProp.render(actor, held, stack, buffers, light);
            }
            @Override protected String npcAnimationId(EventActorEntity entity) {
                return (entity.getNpcId().startsWith("desert_festival_") || com.stardew.craft.festival.IceFestivalMerchant.ownsModel(entity.getNpcId())) ? null : NativeNpcAssets.legacyId(entity.getNpcId());
            }
        };
        this.context = context;
        nativeRenderers = new java.util.HashMap<>();
        this.shadowRadius = 0.35F;
    }

    @Override
    protected float getShadowRadius(EventActorEntity actor) {
        return actor.isShadowHidden() || com.stardew.craft.festival.trout.DerbyAnglers.forModel(actor.getNpcId()) != null ? 0 : super.getShadowRadius(actor);
    }

    @Override
    protected int getBlockLightLevel(EventActorEntity actor, net.minecraft.core.BlockPos pos) {
        int light = super.getBlockLightLevel(actor, pos);
        var event = com.stardew.craft.cutscene.runtime.EventPlayer.get().currentEvent();
        if (event == null || !KrobusCove.EVENT.equals(event.id())) return light;
        // The lantern is a private display, so only the scene actors receive its falloff.
        double distance = actor.position().distanceTo(new net.minecraft.world.phys.Vec3(122.8, 60.5, 160.3));
        return Math.max(light, (int)Math.max(2, 11 - distance * 2.4));
    }

    @Override
    public net.minecraft.world.phys.Vec3 getRenderOffset(EventActorEntity entity, float partialTick) {
        return super.getRenderOffset(entity, partialTick).add(entity.shakeRenderOffset(), entity.storyHopOffset(partialTick), 0);
    }

    private boolean useNative(EventActorEntity entity) {
        if ((entity.getNpcId().startsWith("desert_festival_") || com.stardew.craft.festival.IceFestivalMerchant.ownsModel(entity.getNpcId()))) return false;
        String id = NativeNpcAssets.renderId(entity.getNpcId());
        if (NativeNpcAssets.model(id) == null) return false;
        nativeRenderers.computeIfAbsent(id, key -> new NativeSamRenderer<>(context, key));
        return true;
    }

    @Override
    public ResourceLocation getTextureLocation(EventActorEntity entity) {
        return useNative(entity)?nativeRenderers.get(NativeNpcAssets.renderId(entity.getNpcId())).getTextureLocation(entity):legacy.getTextureLocation(entity);
    }

    @Override
    public boolean shouldRender(EventActorEntity entity,Frustum frustum,double x,double y,double z) {
        if (entity instanceof com.stardew.craft.gingerisland.WalnutRoomQi) {
            var scene = com.stardew.craft.cutscene.runtime.EventPlayer.get();
            if (scene.isRunning() && scene.currentEvent() != null
                    && com.stardew.craft.gingerisland.WalnutRoomQi.INTRO.equals(scene.currentEvent().id())) return false;
        }
        var station = com.stardew.craft.festival.trout.DerbyAnglers.forModel(entity.getNpcId());
        if (station != null) {
            var sceneBounds = entity.getBoundingBox().minmax(new net.minecraft.world.phys.AABB(station.water())).inflate(.5,2,.5);
            return entity.shouldRender(x,y,z) && frustum.isVisible(sceneBounds);
        }
        return useNative(entity) ? super.shouldRender(entity,frustum,x,y,z) : legacy.shouldRender(entity,frustum,x,y,z);
    }

    @Override
    public void render(EventActorEntity entity,float yaw,float partialTick,PoseStack stack,MultiBufferSource buffers,int light) {
        if (com.stardew.craft.festival.nightmarket.NightMarketWarperService.MODEL.equals(entity.getNpcId())) {
            // At the adjacent source tile, an eight-frame cycle raises the charm two pixels.
            double phase = (entity.level().getGameTime() % 16L + partialTick) * Math.PI / 8;
            stack.pushPose();
            stack.translate(-15.0 / 16, 1.34 + Math.cos(phase) / 16, 0);
            stack.mulPose(com.mojang.math.Axis.YP.rotationDegrees(180 - entityRenderDispatcher.camera.getYRot()));
            stack.scale(.82F, .82F, .82F);
            context.getItemRenderer().renderStatic(com.stardew.craft.item.ModItems.WARP_TOTEM_FARM.toStack(),
                    net.minecraft.world.item.ItemDisplayContext.GUI, light,
                    net.minecraft.client.renderer.texture.OverlayTexture.NO_OVERLAY, stack, buffers, entity.level(), 0);
            stack.popPose();
        }
        if ("desert_festival_warp_totem".equals(entity.getNpcId())) {
            stack.pushPose();
            double phase = (entity.level().getGameTime() % 80L + partialTick) * Math.PI / 40;
            stack.translate(0, 1.45 + .12 * Math.sin(phase), 0);
            stack.mulPose(com.mojang.math.Axis.YP.rotationDegrees(180.0F - entityRenderDispatcher.camera.getYRot()));
            context.getItemRenderer().renderStatic(com.stardew.craft.item.ModItems.WARP_TOTEM_FARM.toStack(),
                    net.minecraft.world.item.ItemDisplayContext.GUI, light,
                    net.minecraft.client.renderer.texture.OverlayTexture.NO_OVERLAY, stack, buffers, entity.level(), 0);
            stack.popPose();
            return;
        }
        if (repairActors.render(entity,partialTick,stack,buffers,light)) return;
        if(useNative(entity))nativeRenderers.get(NativeNpcAssets.renderId(entity.getNpcId())).render(entity,yaw,partialTick,stack,buffers,light);
        else legacy.render(entity,yaw,partialTick,stack,buffers,light);
    }
}
