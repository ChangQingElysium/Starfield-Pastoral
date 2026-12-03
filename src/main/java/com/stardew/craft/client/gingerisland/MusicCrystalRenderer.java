package com.stardew.craft.client.gingerisland;

import com.mojang.blaze3d.vertex.PoseStack;
import com.stardew.craft.StardewCraft;
import com.stardew.craft.blockentity.CrystalCaveBlockEntity;
import com.stardew.craft.blockentity.ModBlockEntities;
import com.stardew.craft.blockentity.MusicCrystalBlockEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.world.phys.AABB;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import com.stardew.craft.port.net.neoforged.fml.common.EventBusSubscriber;
import net.minecraftforge.client.RenderTypeHelper;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.client.model.data.ModelData;

import com.stardew.craft.port.PortVertex;
/** Existing authorized six-sided mesh and grey pixels; source colors and one-second pulse are runtime-only. */
@SuppressWarnings("removal")
@EventBusSubscriber(modid=StardewCraft.MODID,bus=EventBusSubscriber.Bus.MOD,value=Dist.CLIENT)
public final class MusicCrystalRenderer implements BlockEntityRenderer<MusicCrystalBlockEntity> , com.stardew.craft.port.net.neoforged.neoforge.client.extensions.IBlockEntityRendererExtension<MusicCrystalBlockEntity> {
    private static final ResourceLocation GLOW = new ResourceLocation(StardewCraft.MODID,"textures/gui/mouse_cursors2.png");
    public record GlowPatch(int cellX,int cellZ,float x0,float z0,float x1,float z1,float u0,float v0,float u1,float v1) {}
    private static final java.util.List<GlowPatch> GLOW_PATCHES = makeGlowPatches();
    public static java.util.List<GlowPatch> glowPatches() { return GLOW_PATCHES; }
    private static java.util.List<GlowPatch> makeGlowPatches() {
        // The source 52x28 sprite is an already projected ellipse. A square ground footprint restores a round light pool.
        float lo=.5F-26F/16,hi=.5F+26F/16,span=hi-lo;
        var patches=new java.util.ArrayList<GlowPatch>();
        for(int x=(int)Math.floor(lo);x<hi;x++) for(int z=(int)Math.floor(lo);z<hi;z++) {
            float x0=Math.max(lo,x),z0=Math.max(lo,z),x1=Math.min(hi,x+1),z1=Math.min(hi,z+1);
            patches.add(new GlowPatch(x,z,x0,z0,x1,z1,(188+(x0-lo)/span*52)/256,
                    (228+(z0-lo)/span*28)/320,(188+(x1-lo)/span*52)/256,(228+(z1-lo)/span*28)/320));
        }
        return java.util.List.copyOf(patches);
    }
    public MusicCrystalRenderer(BlockEntityRendererProvider.Context context) {}
    @SubscribeEvent public static void register(EntityRenderersEvent.RegisterRenderers event) {
        event.registerBlockEntityRenderer(ModBlockEntities.MUSIC_CRYSTAL.get(),MusicCrystalRenderer::new);
    }
    public static float[] color(int index,double ageTicks) {
        int color=index<0 || index>4?0xFFFFFF:CrystalCaveBlockEntity.COLORS[index];
        float glow=(float)com.stardew.craft.port.PortJava.clamp(1-ageTicks/20,0,1);
        return new float[]{channel(color>>16,glow),channel(color>>8,glow),channel(color,glow)};
    }
    private static float channel(int value,float glow) { float base=(value&255)/255F;return base+(1-base)*glow; }
    @Override public void render(MusicCrystalBlockEntity be,float partial,PoseStack pose,MultiBufferSource buffers,int light,int overlay) {
        var renderer=Minecraft.getInstance().getBlockRenderer();
        var color=color(be.index(),be.age(partial));
        pose.pushPose();
        double age=be.age(partial);
        if(age>=0 && age<2) {
            double fade=1-age/2;
            pose.translate(Math.sin(age*Math.PI*5)*fade/16,Math.cos(age*Math.PI*4)*fade/16,0);
        }
        renderer.getModelRenderer().renderModel(pose.last(),buffers.getBuffer(RenderTypeHelper.getEntityRenderType(RenderType.cutout(),false)),
                be.getBlockState(),renderer.getBlockModel(be.getBlockState()),color[0],color[1],color[2],light,overlay,ModelData.EMPTY,RenderType.cutout());
        pose.popPose();
        if(be.index()>=0 && be.index()<5 && be.getLevel()!=null) {
            var consumer=buffers.getBuffer(RenderType.entityTranslucentEmissive(GLOW));
            for(var patch:GLOW_PATCHES) {
                var floor=be.getBlockPos().offset(patch.cellX(),-1,patch.cellZ());
                // No floating decals across a ledge, water, or unloaded neighbouring chunk.
                if(!be.getLevel().hasChunkAt(floor) || !be.getLevel().getFluidState(floor.above()).isEmpty()
                        || !be.getLevel().getBlockState(floor).isFaceSturdy(be.getLevel(),floor,Direction.UP)) continue;
                glowVertex(consumer,pose,patch.x0(),patch.z0(),patch.u0(),patch.v0(),color);
                glowVertex(consumer,pose,patch.x0(),patch.z1(),patch.u0(),patch.v1(),color);
                glowVertex(consumer,pose,patch.x1(),patch.z1(),patch.u1(),patch.v1(),color);
                glowVertex(consumer,pose,patch.x1(),patch.z0(),patch.u1(),patch.v0(),color);
            }
        }
    }
    private static void glowVertex(com.mojang.blaze3d.vertex.VertexConsumer consumer,PoseStack pose,
            float x,float z,float u,float v,float[] color) {
        PortVertex.of(consumer).addVertex(pose.last().pose(),x,.0125F,z).setColor(color[0],color[1],color[2],1)
                .setUv(u,v).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(pose.last(),0,1,0).endVertex();
    }
    @Override public AABB getRenderBoundingBox(MusicCrystalBlockEntity be) { return new AABB(be.getBlockPos()).inflate(1.2,2,1.2); }
}
