package com.stardew.craft.client.gingerisland;

import com.google.gson.Gson;
import com.mojang.blaze3d.vertex.PoseStack;
import com.stardew.craft.blockentity.ModBlockEntities;
import com.stardew.craft.client.ClientPlayerDataCache;
import com.stardew.craft.client.npcnative.NativeNpcModel;
import com.stardew.craft.client.npcnative.NativeNpcPose;
import com.stardew.craft.client.npcnative.NativeNpcPoseRenderer;
import com.stardew.craft.gingerisland.VolcanoTreasureBlock;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManagerReloadListener;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import com.stardew.craft.port.net.neoforged.fml.common.EventBusSubscriber;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.client.event.RegisterClientReloadListenersEvent;

@EventBusSubscriber(modid="stardewcraft",bus=EventBusSubscriber.Bus.MOD,value=Dist.CLIENT)
public final class VolcanoTreasureRenderer implements BlockEntityRenderer<VolcanoTreasureBlock.Treasure> {
    private record Actor(NativeNpcModel model, NativeNpcPose pose) {}
    private static Map<Boolean,Actor> actors = Map.of();
    private final Map<VolcanoTreasureBlock.Treasure, Long> opening = new WeakHashMap<>();
    private final NativeNpcPoseRenderer geometry = new NativeNpcPoseRenderer();
    public VolcanoTreasureRenderer(BlockEntityRendererProvider.Context context) {}
    @SubscribeEvent public static void register(EntityRenderersEvent.RegisterRenderers event) {
        event.registerBlockEntityRenderer(ModBlockEntities.VOLCANO_TREASURE.get(), VolcanoTreasureRenderer::new);
    }
    @SubscribeEvent public static void reload(RegisterClientReloadListenersEvent event) {
        event.registerReloadListener((ResourceManagerReloadListener) resources -> {
            var next = new java.util.HashMap<Boolean,Actor>();
            for (boolean rare : new boolean[]{false,true}) {
                var key = "island_actor_native/volcano_chest_" + (rare ? "rare" : "normal") + ".json";
                try (var reader = resources.openAsReader(new ResourceLocation("stardewcraft",key))) {
                    var model = new Gson().fromJson(reader,NativeNpcModel.class);
                    resources.getResourceOrThrow(new ResourceLocation(model.texture()));
                    next.put(rare,new Actor(model,new NativeNpcPose(model)));
                } catch (Exception ex) { throw new IllegalStateException("Cannot load " + key, ex); }
            }
            actors = Map.copyOf(next);
        });
    }
    @Override public void render(VolcanoTreasureBlock.Treasure chest,float partial,PoseStack stack,
                                 MultiBufferSource buffers,int light,int overlay) {
        var state = chest.getBlockState();
        if (chest.getLevel() == null || state.getValue(VolcanoTreasureBlock.SUMMIT)
                && ClientPlayerDataCache.hasMailFlag(VolcanoTreasureBlock.PERSONAL_REWARD)) return;
        var actor = actors.get(state.getValue(VolcanoTreasureBlock.RARE));
        if (actor == null) return;
        actor.pose.reset();
        long tick = chest.getLevel().getGameTime();
        if (!state.getValue(VolcanoTreasureBlock.OPENED)) opening.put(chest,-1L);
        else {
            long start = opening.compute(chest,(c,v) -> v == null ? tick-10 : v < 0 ? tick : v);
            actor.pose.apply("open", Math.min(.5,(tick-start+partial)/20.0));
        }
        stack.pushPose();
        stack.translate(1,0,1);
        stack.mulPose(com.mojang.math.Axis.YP.rotationDegrees(180));
        stack.scale(1F/16,1F/16,1F/16);
        geometry.renderGeometry(stack,buffers,light,actor.model,actor.pose);
        stack.popPose();
    }
}
