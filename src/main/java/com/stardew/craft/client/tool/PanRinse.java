package com.stardew.craft.client.tool;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.Sheets;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;

import com.stardew.craft.port.PortVertex;
/** Cross sections of the pan's shallow well. Water only covers metal below its surface. */
public final class PanRinse {
    private static final int[] SHELF = {0,3,4,5,5,6,6,6,6,5,5,4,3,0};
    private static final int[] BED = {0,0,0,2,3,4,4,4,4,3,2,0,0,0};
    private static final ResourceLocation WATER = new ResourceLocation("block/water_still");

    private PanRinse() {}

    public static void draw(AbstractClientPlayer player, InteractionHand hand, ItemStack stack, ItemDisplayContext display,
                            boolean left, float partial, PoseStack pose, MultiBufferSource buffers, int light) {
        if (!player.isUsingItem() || player.getUsedItemHand()!=hand || !player.getUseItem().is(stack.getItem())) return;
        float ticks=player.getTicksUsingItem()+partial;
        float fill=FarmToolMotion.smooth((ticks-6)/5)*(1-FarmToolMotion.smooth((ticks-26)/6));
        if (fill<=0) return;
        var mc=Minecraft.getInstance();
        pose.pushPose();
        if (display!=ItemDisplayContext.NONE) {
            var model=mc.getItemRenderer().getModel(stack,player.level(),player,player.getId());
            model.getTransforms().getTransform(display).apply(left,pose);
        }
        pose.translate(-.5f,-.5f,-.5f);
        pose.scale(1f/16,1f/16,1f/16);
        var sprite=mc.getTextureAtlas(InventoryMenu.BLOCK_ATLAS).apply(WATER);
        var out=buffers.getBuffer(Sheets.cutoutBlockSheet());
        float level=6.15f+1.55f*fill;
        var matrix=pose.last().pose();
        float slope=Mth.clamp(-matrix.m21()/Math.max(.0001f,matrix.m11()),-.1f,.1f)*fill;
        for (int row=1;row<13;row++) {
            strip(pose.last(),out,sprite,light,row,8-SHELF[row],8-BED[row],7.20f,level,slope);
            strip(pose.last(),out,sprite,light,row,8-BED[row],8+BED[row],6.15f,level,slope);
            strip(pose.last(),out,sprite,light,row,8+BED[row],8+SHELF[row],7.20f,level,slope);
        }
        pose.popPose();
    }

    private static void strip(PoseStack.Pose pose, VertexConsumer out, TextureAtlasSprite sprite, int light,
                              int row, int x0, int x1, float floor, float level, float slope) {
        if (x0==x1) return;
        float z0=1+row, z1=z0+1;
        float y0=level+(z0-8)*slope, y1=level+(z1-8)*slope;
        float cutoff=floor+.012f;
        if (Math.max(y0,y1)<=cutoff) return;
        if (Math.min(y0,y1)<cutoff) {
            float shore=8+(cutoff-level)/slope;
            if (y0<cutoff) { z0=shore; y0=cutoff; }
            else { z1=shore; y1=cutoff; }
        }
        vertex(pose,out,sprite,light,x0,y1,z1);
        vertex(pose,out,sprite,light,x1,y1,z1);
        vertex(pose,out,sprite,light,x1,y0,z0);
        vertex(pose,out,sprite,light,x0,y0,z0);
    }

    private static void vertex(PoseStack.Pose pose, VertexConsumer out, TextureAtlasSprite sprite,
                               int light, float x, float y, float z) {
        PortVertex.of(out).addVertex(pose,x,y,z).setColor(142,193,228,255).setUv(com.stardew.craft.port.PortSprites.getU(sprite, (float) (x/16)),com.stardew.craft.port.PortSprites.getV(sprite, (float) (z/16)))
                .setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose,0,1,0).endVertex();
    }
}
