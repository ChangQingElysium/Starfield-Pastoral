package com.stardew.craft.client.render;

import com.stardew.craft.port.PortCamera;
import com.mojang.blaze3d.vertex.PoseStack;
import com.stardew.craft.client.model.nativebb.BlockbenchModel;
import com.stardew.craft.festival.SpiritEveEffectBlock.Effect;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.resources.ResourceLocation;

import com.stardew.craft.port.PortVertex;
import static com.stardew.craft.festival.SpiritEveEffectBlock.*;

public final class SpiritEveEffectRenderer extends StardewGeoBlockRenderer<Effect> {
    private static ResourceLocation asset(String file) {
        return new ResourceLocation("stardewcraft", file);
    }
    private static final ResourceLocation FLAME = asset("textures/block/spirit_eve/wisp_frames.png");
    private static final ResourceLocation EYES = asset("textures/block/spirit_eve/eye_frames.png");
    private record Rig(ResourceLocation model, ResourceLocation texture, ResourceLocation animation) {
        private Rig(String id) {
            this(asset("geo/block/festival/"+id+".geo.json"), asset("textures/block/festival/"+id+".png"),
                    asset("animations/block/festival/"+id+".animation.json"));
        }
    }
    private static final Rig HAND_RIG = new Rig("spirit_eve_hand"), POT_RIG = new Rig("spirit_eve_pot");
    private static Rig rig(Effect e) { return e.id() == POT ? POT_RIG : HAND_RIG; }

    public SpiritEveEffectRenderer(BlockEntityRendererProvider.Context context) {
        super(new BlockbenchModel<>() {
            @Override public ResourceLocation getModelResource(Effect e) { return rig(e).model(); }
            @Override public ResourceLocation getTextureResource(Effect e) { return rig(e).texture(); }
            @Override public ResourceLocation getAnimationResource(Effect e) { return rig(e).animation(); }
        });
    }

    @Override public void render(Effect e, float partial, PoseStack stack, MultiBufferSource buffers, int light, int overlay) {
        int id = e.id();
        // Older applied festival snapshots can still contain this marker.
        // The counter's localized atlas supplies the plaque lettering.
        if (id == PIERRE_SIGN) return;
        stack.pushPose();
        if (id >= HAND) {
            stack.translate(-.5,0,-.5);
            super.render(e,partial,stack,buffers,light,overlay);
        } else {
            boolean flame = id == WISP;
            long ticks = e.getLevel() == null ? 0 : e.getLevel().getGameTime();
            int frame = flame ? (int)(ticks % 8) : eyeFrame(id, ticks);
            if (flame || frame == 0) {
                stack.translate(.5,.5,.5);
                stack.mulPose(PortCamera.cameraOrientation(Minecraft.getInstance().getEntityRenderDispatcher()));
                var target = buffers.getBuffer(RenderType.entityCutoutNoCull(flame ? FLAME : EYES));
                float v0 = flame ? frame/8F : 0, v1 = v0 + (flame ? .125F : .5F);
                var pose = stack.last();
                for (int i=0; i<4; i++) {
                    boolean right = i>=2, top = i==1 || i==2;
                    PortVertex.of(target).addVertex(pose,right ? .5F : -.5F,top ? .5F : -.5F,0).setColor(-1)
                            .setUv(right ? 1 : 0,top ? v0 : v1).setOverlay(overlay).setLight(LightTexture.FULL_BRIGHT)
                            .setNormal(pose,0,0,1).endVertex();
                }
            }
        }
        stack.popPose();
    }

    private static int eyeFrame(int id, long ticks) {
        long ms=ticks*50;
        if (id == ODD_EYES) return ms/270 % 7 == 1 ? 1 : 0;
        if (id == EVEN_SLOW_EYES) {
            long beat=ms/270 % 16;
            return beat==1 || beat==8 || beat==12 ? 0 : 1;
        }
        long beat=ms/255 % 15;
        return beat==0 || beat==5 || beat==11 ? 0 : 1;
    }
}
