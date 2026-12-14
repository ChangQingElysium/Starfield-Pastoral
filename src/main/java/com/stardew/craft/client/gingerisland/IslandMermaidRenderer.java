package com.stardew.craft.client.gingerisland;

import com.google.gson.Gson;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.stardew.craft.client.model.nativebb.BlockbenchPlayback;
import com.stardew.craft.client.npcnative.NativeNpcModel;
import com.stardew.craft.client.npcnative.NativeNpcPoseRenderer;
import com.stardew.craft.gingerisland.GingerIslandBlocks;
import com.stardew.craft.gingerisland.IslandMermaid;
import com.stardew.craft.gingerisland.MermaidPuzzle;
import com.stardew.craft.entity.ModEntities;
import java.util.WeakHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManagerReloadListener;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import com.stardew.craft.port.net.neoforged.fml.common.EventBusSubscriber;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.client.event.RegisterClientReloadListenersEvent;

@EventBusSubscriber(modid="stardewcraft",bus=EventBusSubscriber.Bus.MOD,value=Dist.CLIENT)
public final class IslandMermaidRenderer extends EntityRenderer<IslandMermaid> {
    private static final ResourceLocation MODEL=new ResourceLocation("stardewcraft:island_actor_native/island_mermaid.json");
    private static final ResourceLocation TEXTURE=new ResourceLocation("stardewcraft:textures/entity/island_actor_native/island_mermaid.png");
    private static NativeNpcModel model;
    private final NativeNpcPoseRenderer geometry=new NativeNpcPoseRenderer();
    private final WeakHashMap<IslandMermaid,BlockbenchPlayback> players=new WeakHashMap<>();
    // Tile-local pixel centers from island_tilesheet_2 cells 4..8. Large stones count as five.
    private static final int[][][] STONES={
            {{4,5,1},{10,10,1}},{{4,6,5},{11,8,5},{4,12,1}},
            {{6,6,5},{12,5,1},{4,11,1},{8,12,1},{13,12,1}},{{8,8,5}},
            {{6,8,5},{12,4,1},{6,13,1}}};
    public IslandMermaidRenderer(EntityRendererProvider.Context context){super(context);}
    @SubscribeEvent public static void register(EntityRenderersEvent.RegisterRenderers event){
        event.registerEntityRenderer(ModEntities.ISLAND_MERMAID.get(),IslandMermaidRenderer::new);
    }
    @SubscribeEvent public static void reload(RegisterClientReloadListenersEvent event){
        event.registerReloadListener((ResourceManagerReloadListener) resources -> {
            try(var reader=resources.getResourceOrThrow(MODEL).openAsReader()){
                model=new Gson().fromJson(reader,NativeNpcModel.class);
                resources.getResourceOrThrow(TEXTURE);
            }catch(Exception e){throw new IllegalStateException("Loading island mermaid",e);}
        });
    }
    /** Both original locations use the blue-haired seated mermaid. Each location directs its own performance. */
    public static NativeNpcModel performerModel() { return model; }

    @Override public ResourceLocation getTextureLocation(IslandMermaid actor){return TEXTURE;}
    @Override public boolean shouldRender(IslandMermaid actor,Frustum frustum,double x,double y,double z){
        return super.shouldRender(actor,frustum,x,y,z) || frustum.isVisible(new AABB(score(actor)).expandTowards(10,0,0));
    }
    /** The score painted on the shore of the island copy the performer belongs to. */
    private static net.minecraft.core.BlockPos score(IslandMermaid actor){
        return MermaidPuzzle.SCORE.offset(com.stardew.craft.gingerisland.IslandInstanceSlots.translation(actor.level(),actor.blockPosition()));
    }
    @Override public void render(IslandMermaid actor,float yaw,float partial,PoseStack pose,MultiBufferSource buffers,int light){
        if (model==null) return;
        var playback=players.compute(actor,(key,old)->old!=null && old.model()==model?old:new BlockbenchPlayback(model));
        var sample=playback.sample(actor.animation(partial),(actor.level().getGameTime()+partial)/20.0,4);
        geometry.render(actor,pose,buffers,light,model,sample,yaw);
        var start=score(actor);
        pose.pushPose();
        pose.translate(start.getX()-actor.getX(),start.getY()-actor.getY()+.01,start.getZ()-actor.getZ());
        int sandLight=LevelRenderer.getLightColor(actor.level(),start);
        mark(pose,buffers,sandLight,"ginger_island_flute_block",.5,.5,.72F,.28F,0);
        for(int i=0;i<STONES.length;i++){
            pose.translate(2,0,0);
            for(int[] stone:STONES[i]){
                boolean big=stone[2]==5;
                mark(pose,buffers,sandLight,"ginger_buried_round_stone_a",
                        stone[0]/16.0,stone[1]/16.0,big?.81F:.32F,big?.62F:.43F,stone[0]*17);
            }
        }
        pose.popPose();
    }
    private static void mark(PoseStack pose,MultiBufferSource buffers,int light,String id,double x,double z,float width,float height,int yaw){
        pose.pushPose();
        pose.translate(x,0,z);pose.mulPose(Axis.YP.rotationDegrees(yaw));pose.scale(width,height,width);pose.translate(-.5,0,-.5);
        var state=GingerIslandBlocks.get(id).defaultBlockState();
        if (width<.4F) state=state.setValue(com.stardew.craft.gingerisland.GingerIslandStateDecorBlock.VARIANT,1);
        Minecraft.getInstance().getBlockRenderer().renderSingleBlock(state,pose,buffers,light,OverlayTexture.NO_OVERLAY);
        pose.popPose();
    }
}
