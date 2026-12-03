package com.stardew.craft.client.gingerisland;

import com.google.gson.Gson;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.stardew.craft.StardewCraft;
import com.stardew.craft.block.decor.MapDecorStaticBlock;
import com.stardew.craft.blockentity.BananaShrineBlockEntity;
import com.stardew.craft.blockentity.ModBlockEntities;
import com.stardew.craft.client.model.nativebb.BlockbenchPlayback;
import com.stardew.craft.client.npcnative.NativeNpcModel;
import com.stardew.craft.client.npcnative.NativeNpcPoseRenderer;
import com.stardew.craft.gingerisland.BananaShrineBlock;
import com.stardew.craft.gingerisland.BananaShrineMotion;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.entity.ItemRenderer;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.ResourceManagerReloadListener;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import com.stardew.craft.port.net.neoforged.fml.common.EventBusSubscriber;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.client.event.RegisterClientReloadListenersEvent;

/** An intangible original-event actor, synchronized by the altar's persisted server clock. */
@SuppressWarnings("removal")
@EventBusSubscriber(modid=StardewCraft.MODID, bus=EventBusSubscriber.Bus.MOD, value=Dist.CLIENT)
public final class BananaShrineRenderer implements BlockEntityRenderer<BananaShrineBlockEntity> {
    private static final ResourceLocation MODEL = id("island_actor_native/gorilla.json");
    private static final ResourceLocation VISIBILITY = id("island_actor_native/gorilla_visibility.json");
    private static final ResourceLocation TEXTURE = id("textures/entity/island_actor_native/gorilla.png");
    private record Key(double time, boolean visible) {}
    private record Visibility(int version, String hidden_bone, Map<String,List<Key>> visibility) {}
    private record Assets(NativeNpcModel model, Visibility visibility) {}
    private static volatile Assets loaded;
    private final ItemRenderer items;
    private final NativeNpcPoseRenderer geometry = new NativeNpcPoseRenderer();
    private final Map<BananaShrineBlockEntity,BlockbenchPlayback> motions = new WeakHashMap<>();

    public BananaShrineRenderer(BlockEntityRendererProvider.Context context) { items=context.getItemRenderer(); }
    private static ResourceLocation id(String path) { return new ResourceLocation(StardewCraft.MODID,path); }

    @SubscribeEvent public static void register(EntityRenderersEvent.RegisterRenderers event) {
        event.registerBlockEntityRenderer(ModBlockEntities.BANANA_SHRINE.get(),BananaShrineRenderer::new);
    }
    @SubscribeEvent public static void reload(RegisterClientReloadListenersEvent event) {
        event.registerReloadListener((ResourceManagerReloadListener)BananaShrineRenderer::load);
    }
    private static void load(ResourceManager resources) {
        try(var reader=resources.getResourceOrThrow(MODEL).openAsReader();
                var visibilityReader=resources.getResourceOrThrow(VISIBILITY).openAsReader()) {
            var gson=new Gson();
            var model=gson.fromJson(reader,NativeNpcModel.class);
            var visibility=gson.fromJson(visibilityReader,Visibility.class);
            if(model==null || model.version()!=1 || !TEXTURE.toString().equals(model.texture())
                    || model.bones()==null || model.bones().isEmpty() || model.quads()==null || model.quads().isEmpty()
                    || visibility==null || visibility.version()!=1 || !"held_banana".equals(visibility.hidden_bone())
                    || visibility.visibility()==null || model.clips()==null || model.clips().size()!=12)
                throw new IllegalArgumentException("Invalid gorilla assets");
            for(var clip:model.clips().entrySet()) {
                var keys=visibility.visibility().get(clip.getKey());
                if(keys==null || keys.isEmpty() || com.stardew.craft.port.PortJava.getFirst(keys).time()!=0)
                    throw new IllegalArgumentException("Missing visibility for "+clip.getKey());
                double previous=-1;
                for(var key:keys) {
                    if(!Double.isFinite(key.time()) || key.time()<=previous || key.time()>clip.getValue().length())
                        throw new IllegalArgumentException("Invalid visibility time");
                    previous=key.time();
                }
            }
            resources.getResourceOrThrow(TEXTURE);
            loaded=new Assets(model,visibility);
        } catch(Exception error) { throw new IllegalStateException("Cannot load banana shrine actor",error); }
    }

    @Override public void render(BananaShrineBlockEntity altar,float partialTick,PoseStack stack,
            MultiBufferSource buffers,int light,int overlay) {
        var assets=loaded;
        if(assets==null || altar.getLevel()==null) return;
        double elapsed=altar.elapsed(partialTick);
        if(elapsed<0 || elapsed>=BananaShrineMotion.END) return;
        var stage=BananaShrineMotion.sample(elapsed);
        Direction facing=altar.sceneFacing();
        stack.pushPose();
        var origin=altar.sceneOrigin().subtract(altar.getBlockPos());
        stack.translate(origin.getX()+.5,0,origin.getZ()+.5);
        stack.mulPose(Axis.YP.rotationDegrees(switch(facing) {
            case EAST -> -90; case SOUTH -> 180; case WEST -> 90; default -> 0;
        }));
        if(stage.offeringVisible()) {
            stack.pushPose();
            // Approved scene handoff point, transformed from the mother's negative-Z front.
            stack.translate(.3125,1.25,-.4875);
            stack.scale(.5F,.5F,.5F);
            items.renderStatic(new ItemStack(BuiltInRegistries.ITEM.get(BananaShrineBlock.BANANA)),
                    ItemDisplayContext.FIXED,light,overlay,stack,buffers,altar.getLevel(),0);
            stack.popPose();
        }
        if(stage.actorVisible()) {
            var model=assets.model();
            var motion=motions.compute(altar,(key,old)->old!=null && old.model()==model ? old : new BlockbenchPlayback(model));
            var pose=motion.sample(stage.animation(),elapsed,0);
            boolean visible=false;
            for(var key:assets.visibility().visibility().get(stage.animation().clip()))
                if(stage.animation().time()+1e-6>=key.time()) visible=key.visible();
            pose.setOpacity(assets.visibility().hidden_bone(),visible?1:0);
            stack.translate(1,0,-1.8625-stage.distance());
            stack.mulPose(Axis.YP.rotationDegrees(180));
            stack.scale(1F/16,1F/16,1F/16);
            geometry.renderGeometry(stack,buffers,light,model,pose);
        }
        stack.popPose();
    }
    @Override public boolean shouldRenderOffScreen(BananaShrineBlockEntity altar) { return altar.elapsed(0)>=0 && altar.elapsed(0)<BananaShrineMotion.END; }
    @Override public int getViewDistance() { return 64; }
}
