package com.stardew.craft.client.cutscene;

import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.*;
import com.mojang.math.Axis;
import com.stardew.craft.StardewCraft;
import com.stardew.craft.cutscene.command.EventCommand;
import com.stardew.craft.cutscene.command.TemporaryBlockCommand;
import com.stardew.craft.cutscene.runtime.EventPlayer;
import com.stardew.craft.cutscene.runtime.EventPlayerActorEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.renderer.*;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.core.BlockPos;
import com.stardew.craft.block.decor.HaleyHouseBlock;
import com.stardew.craft.block.decor.InteriorCellBlock;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LayeredCauldronBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import com.stardew.craft.port.net.neoforged.fml.common.EventBusSubscriber;
import net.minecraftforge.client.event.RenderGuiEvent;
import net.minecraftforge.client.event.RenderLevelStageEvent;

import com.stardew.craft.port.PortVertex;
/** Safe light, working surfaces and drying prints in Haley's existing room behind her bedroom. */
@EventBusSubscriber(modid = StardewCraft.MODID, value = Dist.CLIENT)
public final class HaleyDarkroom {
    private static final ModelResourceLocation ENLARGER = new ModelResourceLocation(
            new ResourceLocation(StardewCraft.MODID, "event/haley/enlarger"), "standalone");
    private static final ResourceLocation PRINTS = new ResourceLocation(
            StardewCraft.MODID, "textures/event/haley/darkroom_prints.png");
    private static final double WALL = 16.025;
    // The three pins on the left and the four prints suspended between two hooks.
    private static final double[][] PAPERS = {
            {-9.08,26.36,-5}, {-8.69,26.00,4}, {-9.06,25.63,-3},
            {-7.52,26.36,-5}, {-6.96,26.25,4}, {-6.39,26.26,-2}, {-5.80,26.39,3}};
    public enum Phase { BEDROOM, KNOCK, ROOM, FIRST_KISS, DISAPPOINTED, SWITCH, LIGHT_OFF, SECOND_KISS }
    private static Phase phase;
    private static int start;
    private static boolean lampOff;

    public record Cue(Phase phase) implements EventCommand {
        @Override public void start(EventPlayer scene) {
            HaleyDarkroom.phase = phase;
            start = scene.presentationTick();
            switch (phase) {
                case BEDROOM -> lampOff = false;
                case ROOM -> prepareRoom(scene);
                case FIRST_KISS, SECOND_KISS -> animate(scene,"darkroom_kiss");
                case DISAPPOINTED -> animate(scene,"darkroom_downcast");
                case SWITCH -> animate(scene,"darkroom_switch");
                case LIGHT_OFF -> {
                    lampOff = true;
                    extinguishLamp();
                }
                default -> {}
            }
        }
        @Override public void tick(EventPlayer scene) {}
        @Override public boolean isComplete() { return true; }
    }

    private static void animate(EventPlayer scene, String name) {
        new com.stardew.craft.cutscene.command.AnimateCommand("haley",name,false,0,-1,.14).start(scene);
    }

    public static void clear() { phase = null; lampOff = false; }

    private static void replace(EventPlayer scene, int x, int y, int z, String old, String replacement) {
        new TemporaryBlockCommand("haley_darkroom_"+x+"_"+y+"_"+z,replacement,x,y,z,Direction.NORTH,old).start(scene);
    }

    private static final int[][] SAFELIGHT = InteriorCellBlock.load("haley_safelight", int[][].class);

    private static void extinguishLamp() {
        var level = Minecraft.getInstance().level;
        if (level == null || !builtInRoom()) return;
        for (int[] part : SAFELIGHT) {
            var pos = new BlockPos(part[0], part[1], part[2]);
            var state = level.getBlockState(pos);
            if (state.getBlock() instanceof HaleyHouseBlock && state.getValue(HaleyHouseBlock.PIECE) == part[3])
                TemporaryBlockCommand.showState(level, pos, state.setValue(HaleyHouseBlock.PIECE, part[4]));
        }
    }

    private static boolean builtInRoom() {
        var level = Minecraft.getInstance().level;
        return level != null && level.getBlockState(new BlockPos(-8,23,18)).is(com.stardew.craft.block.ModBlocks.HALEY_HOUSE.get());
    }

    private static void prepareRoom(EventPlayer scene) {
        if (builtInRoom()) return;
        // The TMX has dark wood panels. Retain the actual doorway, cabinet and worktops.
        for (int y=24;y<=26;y++) {
            for (int x=-10;x<=-6;x++) replace(scene,x,y,15,"stardewcraft:wallpaper_50","minecraft:stripped_dark_oak_log");
            for (int x=-10;x<=-6;x++) {
                if (x!=-8) replace(scene,x,y,19,"stardewcraft:wallpaper_1","minecraft:stripped_dark_oak_log");
            }
            for (int z=16;z<=18;z++) {
                replace(scene,-11,y,z,"stardewcraft:wallpaper_50","minecraft:stripped_dark_oak_log");
                replace(scene,-5,y,z,"stardewcraft:wallpaper_50","minecraft:stripped_dark_oak_log");
            }
        }
        for (int x=-8;x<=-6;x++) replace(scene,x,25,17,"stardewcraft:photo_frame","minecraft:air");
        for (int x=-9;x<=-6;x++) replace(scene,x,25,16,"stardewcraft:paper_checklist","minecraft:air");
        replace(scene,-9,26,16,"stardewcraft:paper_checklist","minecraft:air");
        replace(scene,-8,26,16,"stardewcraft:wall_photo_1","minecraft:air");
        replace(scene,-10,26,16,"stardewcraft:wall_photo_frame","minecraft:air");
        replace(scene,-8,26,17,"minecraft:air","minecraft:light");
    }

    public static void knockPose(EventPlayerActorEntity actor, PlayerModel<?> model, float age) {
        var scene=EventPlayer.get();
        if (phase!=Phase.KNOCK || actor!=scene.getActor("fake_player")) return;
        float time=scene.presentationTick()-start+(age-actor.tickCount);
        if (time<0 || time>17) return;
        float raise=Mth.clamp((time+1)/3,0,1)*Mth.clamp((17-time)/5,0,1);
        float tap=(float)Math.cos((time-1)*Math.PI*.5);
        model.rightArm.xRot-=raise*(1.12f+.18f*tap);
        model.rightArm.yRot-=raise*.12f;
        model.rightSleeve.copyFrom(model.rightArm);
    }

    private static boolean inside() { return phase!=null && phase!=Phase.KNOCK && phase!=Phase.BEDROOM; }

    @SubscribeEvent public static void safeLight(RenderGuiEvent.Pre event) {
        if (phase==null) return;
        boolean room=inside();
        // The source uses ReverseSubtract: raising ambient red to 255 extinguishes the safe light.
        float r=room ? (lampOff?.085f:1f):.88f;
        float g=room ? (lampOff?.105f:.32f):.79f;
        float b=room ? (lampOff?.115f:.25f):.76f;
        var gui=event.getGuiGraphics();
        gui.flush();
        var pose=gui.pose().last().pose();
        RenderSystem.disableDepthTest();
        RenderSystem.depthMask(false);
        RenderSystem.enableBlend();
        RenderSystem.blendFunc(GlStateManager.SourceFactor.DST_COLOR,GlStateManager.DestFactor.ZERO);
        RenderSystem.setShader(GameRenderer::getPositionColorShader);
        var mesh = Tesselator.getInstance().getBuilder();
        mesh.begin(VertexFormat.Mode.QUADS,DefaultVertexFormat.POSITION_COLOR);
        PortVertex.of(mesh).addVertex(pose,0,0,0).setColor(r,g,b,1).endVertex();
        PortVertex.of(mesh).addVertex(pose,0,gui.guiHeight(),0).setColor(r,g,b,1).endVertex();
        PortVertex.of(mesh).addVertex(pose,gui.guiWidth(),gui.guiHeight(),0).setColor(r,g,b,1).endVertex();
        PortVertex.of(mesh).addVertex(pose,gui.guiWidth(),0,0).setColor(r,g,b,1).endVertex();
        BufferUploader.drawWithShader(mesh.end());
        RenderSystem.defaultBlendFunc();
        RenderSystem.disableBlend();
        RenderSystem.depthMask(true);
        RenderSystem.enableDepthTest();
    }

    @SubscribeEvent public static void bench(RenderLevelStageEvent event) {
        if (!inside() || event.getStage()!=RenderLevelStageEvent.Stage.AFTER_ENTITIES || builtInRoom()) return;
        var mc=Minecraft.getInstance();
        var buffers=mc.renderBuffers().bufferSource();
        var camera=event.getCamera().getPosition();
        var stack=event.getPoseStack();
        int light=LevelRenderer.getLightColor(mc.level,new BlockPos(-9,25,17));
        stack.pushPose();
        stack.translate(-camera.x,-camera.y,-camera.z);
        stack.pushPose();
        stack.translate(-9.50,24+15.5/16,16.52);
        stack.mulPose(Axis.YP.rotationDegrees(180));
        stack.scale(.78f,.78f,.78f);
        stack.translate(-.5,0,-.5);
        mc.getBlockRenderer().getModelRenderer().renderModel(stack.last(),buffers.getBuffer(Sheets.cutoutBlockSheet()),
                null,mc.getModelManager().getModel(ENLARGER),1,1,1,light,OverlayTexture.NO_OVERLAY);
        stack.popPose();
        // Three shallow baths sit on the existing worktop. The feet and rolled rim come from the MC cauldron.
        var bath=Blocks.WATER_CAULDRON.defaultBlockState().setValue(LayeredCauldronBlock.LEVEL,3);
        for(int x=-8;x<=-6;x++) block(stack,buffers,bath,x+.05,25,17.13,.90,.21,.75,light);
        block(stack,buffers,Blocks.DARK_OAK_PLANKS.defaultBlockState(),-8.35,26.31,WALL,.54,.37,.13,light);
        block(stack,buffers,(lampOff?Blocks.RED_TERRACOTTA:Blocks.REDSTONE_BLOCK).defaultBlockState(),-8.29,26.39,WALL+.10,.42,.14,.05,LightTexture.FULL_BRIGHT);
        block(stack,buffers,Blocks.SPRUCE_PLANKS.defaultBlockState(),-8.55,25.57,WALL,.83,.075,.36,light);
        block(stack,buffers,Blocks.BROWN_STAINED_GLASS.defaultBlockState(),-8.22,25.64,WALL+.08,.16,.25,.16,light);
        block(stack,buffers,Blocks.DARK_OAK_WOOD.defaultBlockState(),-8.19,25.89,WALL+.11,.10,.055,.10,light);
        for(int i=3;i<PAPERS.length-1;i++){
            double[] a=PAPERS[i],b=PAPERS[i+1];
            stack.pushPose();
            stack.translate(a[0],a[1]+.17,WALL+.08);
            stack.mulPose(Axis.ZP.rotation((float)Math.atan2(b[1]-a[1],b[0]-a[0])));
            block(stack,buffers,Blocks.DARK_OAK_WOOD.defaultBlockState(),0,0,0,Math.hypot(b[1]-a[1],b[0]-a[0]),.018,.018,light);
            stack.popPose();
        }
        for(int i=0;i<PAPERS.length;i++) {
            double[] paper=PAPERS[i];
            stack.pushPose();
            stack.translate(paper[0],paper[1],WALL+(i<3?.034:.105));
            stack.mulPose(Axis.ZP.rotationDegrees((float)paper[2]));
            var face=stack.last();
            var v=buffers.getBuffer(RenderType.entityCutoutNoCull(PRINTS));
            float u=i%4*.25f,t=(i/4)*.5f;
            vertex(v,face,-.19f,-.19f,u,t+.5f,light);
            vertex(v,face,.19f,-.19f,u+.25f,t+.5f,light);
            vertex(v,face,.19f,.19f,u+.25f,t,light);
            vertex(v,face,-.19f,.19f,u,t,light);
            block(stack,buffers,Blocks.OAK_PLANKS.defaultBlockState(),-.025,.148,-.012,.05,.081,.045,light);
            stack.popPose();
        }
        stack.popPose();
        buffers.endBatch();
    }

    private static void vertex(VertexConsumer out, PoseStack.Pose pose, float x, float y, float u, float v,int light) {
        PortVertex.of(out).addVertex(pose,x,y,0).setColor(-1).setUv(u,v).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose,0,0,1).endVertex();
    }

    private static void block(PoseStack stack, MultiBufferSource buffers, BlockState state,
                              double x,double y,double z,double width,double height,double depth,int light) {
        stack.pushPose();
        stack.translate(x,y,z);
        stack.scale((float)width,(float)height,(float)depth);
        Minecraft.getInstance().getBlockRenderer().renderSingleBlock(state,stack,buffers,light,OverlayTexture.NO_OVERLAY);
        stack.popPose();
    }
}
