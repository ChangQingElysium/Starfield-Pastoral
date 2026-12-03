package com.stardew.craft.client.aquarium;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.stardew.craft.aquarium.AquariumRules;
import com.stardew.craft.aquarium.CommunityAquariumMotion;
import com.stardew.craft.client.fishpond.ClientFishPondFishRenderer;
import com.stardew.craft.client.model.CommunityFishTankModels;
import com.stardew.craft.communitycenter.block.CommunityFishTankBlock;
import com.stardew.craft.communitycenter.block.CommunityFishTankBlockEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.*;
import net.minecraft.client.renderer.blockentity.*;
import net.minecraft.client.renderer.texture.*;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.phys.AABB;

import com.stardew.craft.port.PortVertex;
/** Native Java shell; existing fish, frog and hat renderers supply the live contents. */
public final class CommunityFishTankRenderer implements BlockEntityRenderer<CommunityFishTankBlockEntity> , com.stardew.craft.port.net.neoforged.neoforge.client.extensions.IBlockEntityRendererExtension<CommunityFishTankBlockEntity> {
    private final AquariumSpecialCreatures special;
    private static final RenderType GLASS = AquariumModels.glass(TextureAtlas.LOCATION_BLOCKS);
    public CommunityFishTankRenderer(BlockEntityRendererProvider.Context context) { special = new AquariumSpecialCreatures(context); }
    @Override public AABB getRenderBoundingBox(CommunityFishTankBlockEntity tank) {
        return tank.getBlockState().getShape(tank.getLevel(),tank.getBlockPos()).bounds().move(tank.getBlockPos());
    }
    @Override public int getViewDistance() { return 64; }
    @Override public void render(CommunityFishTankBlockEntity tank, float partial, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        var state = tank.getBlockState();
        String key = state.getValue(CommunityFishTankBlock.REPAIRED) ? "repaired" : "ruined";
        pose.pushPose();pose.translate(.5,0,.5);
        float angle = switch(state.getValue(CommunityFishTankBlock.FACING)) { case EAST -> -90; case SOUTH -> -180; case WEST -> -270; default -> 0; };
        pose.mulPose(Axis.YP.rotationDegrees(angle));pose.translate(-.5,0,-.5);
        parts(key+"_solid",pose,buffers,light,overlay,false);
        if (state.getValue(CommunityFishTankBlock.REPAIRED)) {
            pose.pushPose();pose.scale(1/16f,1/16f,1/16f);
            contents(tank,(tank.getLevel().getGameTime()+partial)/20.0,pose,buffers,light);
            pose.popPose();
        }
        parts(key+"_glass",pose,buffers,light,overlay,true);
        pose.popPose();
    }
    private void parts(String key, PoseStack pose, MultiBufferSource buffers, int light, int overlay, boolean glass) {
        var consumer = buffers.getBuffer(glass ? GLASS : RenderType.entityCutout(TextureAtlas.LOCATION_BLOCKS));
        for (var part : CommunityFishTankModels.parts(key)) {
            pose.pushPose();pose.translate(part.x()/16,part.y()/16,part.z()/16);
            for (var quad : part.quads()) PortVertex.putBulkData(consumer, pose.last(),quad,1,1,1,1,light,overlay);
            pose.popPose();
        }
    }
    private void contents(CommunityFishTankBlockEntity tank, double seconds, PoseStack pose, MultiBufferSource buffers, int light) {
        // Player decorations occupy the clear front strip, separate from the permanent rock garden.
        for (int slot=15;slot<tank.getContainerSize();slot++) {
            var stack=tank.getItem(slot);if(stack.isEmpty())continue;
            pose.pushPose();pose.translate(10+(slot-15)*5.6,9.1,6.4);pose.scale(2,2,2);
            Minecraft.getInstance().getItemRenderer().renderStatic(stack,ItemDisplayContext.FIXED,light,OverlayTexture.NO_OVERLAY,pose,buffers,tank.getLevel(),slot);
            pose.popPose();
        }
        int hat=10;
        for (int slot=0;slot<10;slot++) {
            var stack=tank.getItem(slot);if(stack.isEmpty())continue;
            var size=ClientFishPondFishRenderer.modelSize(stack);
            float originalDiameter=size.length();
            boolean urchin=AquariumRules.hatWearer(stack),frog=AquariumRules.frog(stack);
            if(urchin)size.set(10.24f,5.22f,10.24f);
            if(frog)size.set(12,7,12);
            float factor=Math.min(.72f,Math.min(6/Math.max(.1f,size.y),(slot>=5?8:14)/Math.max(.1f,size.length())));
            size.mul(factor);
            var motion=CommunityAquariumMotion.sample(AquariumRules.movement(stack),slot,tank.layoutSeed(),seconds,size.x,size.y,size.z);
            pose.pushPose();pose.translate(motion.x(),motion.y(),motion.z());
            if(urchin||frog) {
                pose.scale(factor,factor,factor);
                if(urchin) {
                    special.urchin(pose,buffers,light);
                    while(hat<15&&tank.getItem(hat).isEmpty())hat++;
                    if(hat<15)special.hat(tank.getItem(hat++),pose,buffers,light);
                } else special.frog(stack,seconds,motion.yaw(),(float)Math.max(0,motion.y()-8-size.y/2)/factor,pose,buffers,light);
            } else ClientFishPondFishRenderer.renderFish(stack,pose,buffers,Minecraft.getInstance().level,light,motion.yaw(),0,0,originalDiameter*factor);
            pose.popPose();
        }
    }
}
