package com.stardew.craft.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.stardew.craft.block.decor.JojaShelfBlock;
import com.stardew.craft.blockentity.JojaShelfBlockEntity;
import com.stardew.craft.client.model.JojaShelfModels;
import com.stardew.craft.item.JojaDisplayGoodsItem;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.*;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.phys.AABB;

import com.stardew.craft.port.PortVertex;
public final class JojaShelfRenderer implements LargeDecorBlockEntityRenderer<JojaShelfBlockEntity> {
    public JojaShelfRenderer(BlockEntityRendererProvider.Context c){}
    @Override public AABB getRenderBoundingBox(JojaShelfBlockEntity e){return e.getRenderBoundingBox();}
    @Override public void render(JojaShelfBlockEntity be,float partial,PoseStack pose,MultiBufferSource buffer,int light,int overlay){
        var s=be.getBlockState();if(!(s.getBlock()instanceof JojaShelfBlock))return;
        pose.pushPose();pose.translate(.5,0,.5);int yaw=switch(s.getValue(JojaShelfBlock.FACING)){case EAST->-90;case SOUTH->-180;case WEST->-270;default->0;};pose.mulPose(Axis.YP.rotationDegrees(yaw));pose.translate(-.5,0,-.5);
        int display=s.getValue(JojaShelfBlock.DISPLAY);for(var part:JojaShelfModels.parts(display==0?"empty":"display_"+display)){
            pose.pushPose();pose.translate(part.x()/16,part.y()/16,part.z()/16);var consumer=buffer.getBuffer(RenderType.entityCutout(TextureAtlas.LOCATION_BLOCKS));for(var q:part.quads())PortVertex.putBulkData(consumer, pose.last(),q,1,1,1,1,light,overlay);pose.popPose();
        }
        if(display==0){var renderer=Minecraft.getInstance().getItemRenderer();for(int slot=0;slot<18;slot++){
            var stack=be.getItem(slot);if(stack.isEmpty())continue;var model=renderer.getModel(stack,be.getLevel(),null,slot);var box=DisplayedItemBounds.fixed(model);double extent=Math.max(.01,Math.max(box.getXsize(),Math.max(box.getYsize(),box.getZsize())));
            double displayExtent=stack.getItem() instanceof JojaDisplayGoodsItem goods?goods.shelfDisplayExtent(stack):5.0;
            double scale=displayExtent/16/extent;
            int side=slot/9,row=slot%9/3,bay=slot%3;double floor=JojaShelfBlock.shelfFloor(row);
            // Present the model's FIXED front (-Z) towards the aisle on each side.
            pose.pushPose();pose.translate((side==0?3.5:12.5)/16.0,floor,-.5+bay);pose.mulPose(Axis.YP.rotationDegrees(side==0?90:-90));pose.scale((float)scale,(float)scale,(float)scale);pose.translate(-box.getCenter().x,-box.minY,-box.getCenter().z);
            renderer.renderStatic(stack,ItemDisplayContext.FIXED,light,overlay,pose,buffer,be.getLevel(),slot);pose.popPose();
        }}pose.popPose();
    }
}
