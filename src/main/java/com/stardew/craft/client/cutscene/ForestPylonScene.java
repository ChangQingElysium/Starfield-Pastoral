package com.stardew.craft.client.cutscene;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.stardew.craft.StardewCraft;
import com.stardew.craft.client.ClientPlayerDataCache;
import com.stardew.craft.client.pet.PetNativeAssets;
import com.stardew.craft.client.pet.PetPose;
import com.stardew.craft.core.ModDimensions;
import com.stardew.craft.cutscene.command.EventCommand;
import com.stardew.craft.cutscene.runtime.EventPlayer;
import com.stardew.craft.item.ModItems;
import com.stardew.craft.pet.PetVariant;
import com.stardew.craft.sound.ModSounds;
import com.stardew.craft.world.ForestPylon;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.*;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import com.stardew.craft.port.net.neoforged.fml.common.EventBusSubscriber;
import net.minecraftforge.client.event.*;

import com.stardew.craft.port.PortVertex;
@EventBusSubscriber(modid = StardewCraft.MODID, value = Dist.CLIENT)
public record ForestPylonScene(boolean leave) implements EventCommand {
    private static final ModelResourceLocation CRYSTAL = new ModelResourceLocation(
            new ResourceLocation("stardewcraft:block/wizard_tower/far_away_stone"), "standalone");
    private static final double PORTAL_X = -170.95, CAT_STOP = -173.85, AISLE_Z = 54.65;
    private static final ResourceLocation[] PORTAL = new ResourceLocation[3];
    static {
        for (int i=0; i<PORTAL.length; i++) PORTAL[i] = texture("portal_"+i);
    }
    private static long opened = -1, leaving = -1;
    private static PetPose cat;

    public static ResourceLocation texture(String name) {
        return new ResourceLocation("stardewcraft","textures/event/forest_pylon/"+name+".png");
    }
    public void start(EventPlayer event) {
        var level = Minecraft.getInstance().level;
        if (level == null) return;
        if (leave) leaving = level.getGameTime();
        else { opened = level.getGameTime(); leaving = -1; }
    }
    public void tick(EventPlayer event) {}
    public boolean isComplete() { return true; }
    public static void clear() { opened = leaving = -1; cat = null; }

    @EventBusSubscriber(modid = StardewCraft.MODID, bus = EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
    public static final class Models {
        @SubscribeEvent public static void register(ModelEvent.RegisterAdditional e) { e.register(CRYSTAL); }
    }

    @SubscribeEvent public static void tick(com.stardew.craft.port.net.neoforged.neoforge.client.event.ClientTickEvent.Post e) {
        var mc = Minecraft.getInstance();
        var level = mc.level;
        if (opened < 0 || level == null || mc.isPaused()) return;
        long age = level.getGameTime()-opened;
        boolean closing = leaving >= 0 && level.getGameTime()-leaving >= 64;
        if (age == 102) level.playLocalSound(CAT_STOP,27.5,AISLE_Z,ModSounds.TERRARIA_MEOWMERE.get(),SoundSource.NEUTRAL,1,1,false);
        if (age < 9 || closing) {
            for (int n=0;n<9;n++) {
                double x=PORTAL_X+(level.random.nextDouble()-.5)*1.35, y=27+level.random.nextDouble()*3;
                level.addParticle(ParticleTypes.END_ROD,x,y,AISLE_Z+(level.random.nextDouble()-.5)*.35,
                        (x-PORTAL_X)*.06,(y-28.5)*.04,.015);
            }
        }
        if (closing) {
            level.playLocalSound(PORTAL_X,28,AISLE_Z,ModSounds.TERRARIA_WARP.get(),SoundSource.BLOCKS,1,1,false);
            clear();
        }
    }

    @SubscribeEvent public static void render(RenderLevelStageEvent event) {
        var mc=Minecraft.getInstance();
        if (event.getStage()!=RenderLevelStageEvent.Stage.AFTER_ENTITIES || mc.level==null
                || mc.level.dimension()!=ModDimensions.STARDEW_VALLEY || !ClientPlayerDataCache.hasMailFlag(ForestPylon.ACTIVE)) return;
        Vec3 eye=event.getCamera().getPosition();
        if (eye.distanceToSqr(ForestPylon.BASE.getCenter())>32*32
                || !mc.level.getBlockState(ForestPylon.BASE).is(com.stardew.craft.block.ModBlocks.WIZARD_FOREST_PYLON.get())) return;
        var stack=event.getPoseStack();var buffers=mc.renderBuffers().bufferSource();
        double now=mc.level.getGameTime()+event.getPartialTick();
        int light=LevelRenderer.getLightColor(mc.level,ForestPylon.BASE.above());
        stack.pushPose();stack.translate(-eye.x,-eye.y,-eye.z);
        stack.pushPose();stack.translate(-172,27.85+.055*Math.sin(now*Math.PI/16),53.44);
        stack.mulPose(Axis.YP.rotationDegrees((float)(now%16*22.5)));
        stack.translate(-.5,0,-.5);
        var sheet=Sheets.cutoutBlockSheet();
        mc.getBlockRenderer().getModelRenderer().renderModel(stack.last(),buffers.getBuffer(sheet),null,
                mc.getModelManager().getModel(CRYSTAL),1,1,1,Math.max(light,LightTexture.pack(9,0)),OverlayTexture.NO_OVERLAY);
        stack.popPose();buffers.endBatch(sheet);
        if(opened>=0) {
            double age=now-opened;
            stack.pushPose();stack.translate(PORTAL_X,27,AISLE_Z);
            stack.mulPose(Axis.YP.rotationDegrees(-64));
            billboard(stack,buffers,PORTAL[(int)(Math.max(0,age)/1.8)%3],1.62f,3.05f,LightTexture.FULL_BRIGHT);
            stack.popPose();
            if(age>=20) {
                double returnAge=leaving<0?-1:now-leaving;
                double x=returnAge<0?Math.max(CAT_STOP,PORTAL_X-(age-20)*.046875):Math.min(PORTAL_X,CAT_STOP+returnAge*.046875);
                boolean walking=returnAge>=0 || x>CAT_STOP+.001;
                var asset=PetNativeAssets.get(PetVariant.CAT0);
                if(asset!=null) {
                    if(cat==null || cat.asset!=asset)cat=new PetPose(asset);
                    String clip=walking?"walk":"idle";
                    cat.sample(clip,walking?Math.abs(x-CAT_STOP)*16/PetVariant.CAT0.stride(false)*asset.clips().get(clip).length():age/20,opened,now/20);
                    stack.pushPose();stack.translate(x,27,AISLE_Z);
                    stack.mulPose(Axis.YP.rotationDegrees(returnAge<0?90:-90));
                    if(age>=102 && age<108)stack.mulPose(Axis.ZP.rotationDegrees((float)Math.sin(age*3)*4));
                    stack.scale(.05f,.05f,.05f);
                    var layer=RenderType.entityCutout(PetVariant.CAT0.breed().texture());
                    cat.render(stack,buffers.getBuffer(layer),light);stack.popPose();buffers.endBatch(layer);
                }
                if(age>=102 && age<122) {
                    double t=(age-102)/20;
                    stack.pushPose();stack.translate(CAT_STOP-.45-t*.60,27.4+1.35*Math.sin(t*Math.PI),AISLE_Z);
                    stack.mulPose(Axis.ZP.rotationDegrees((float)(35-65*t)));
                    mc.getItemRenderer().renderStatic(ModItems.MEOWMERE.get().getDefaultInstance(),ItemDisplayContext.GROUND,
                            light,OverlayTexture.NO_OVERLAY,stack,buffers,mc.level,0);
                    stack.popPose();buffers.endBatch();
                }
            }
        }
        stack.popPose();
    }

    public static void billboard(PoseStack pose, MultiBufferSource.BufferSource buffers, ResourceLocation image, float width, float height, int light) {
        var layer=RenderType.entityCutoutNoCull(image);var v=buffers.getBuffer(layer);float x=width/2;
        for(var p:new float[][]{{-x,0,0,1},{x,0,1,1},{x,height,1,0},{-x,height,0,0}})
            PortVertex.of(v).addVertex(pose.last().pose(),p[0],p[1],0).setColor(-1).setUv(p[2],p[3]).setOverlay(OverlayTexture.NO_OVERLAY)
                    .setLight(light).setNormal(pose.last(),0,0,1).endVertex();
        buffers.endBatch(layer);
    }
}
