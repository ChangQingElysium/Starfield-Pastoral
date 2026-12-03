package com.stardew.craft.client.fishing;

import com.stardew.craft.port.PortCamera;
import com.mojang.blaze3d.vertex.PoseStack;
import com.stardew.craft.client.npcnative.*;
import com.stardew.craft.festival.IceFishingAngler;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Mob;
import org.joml.Matrix4f;
import org.joml.Vector3f;

import com.stardew.craft.port.PortVertex;
/** Retarget the dock grip through the actual forearm of each winter outfit. */
public final class IceFishingPerformance {
    private static final ResourceLocation FISH = new ResourceLocation("stardewcraft","textures/gui/festival_ice_score_fish.png");
    private final WillyDockFishing tackle = new WillyDockFishing();
    private NativeNpcModel source, outfit;
    private NativeNpcPose reference, pose;
    private Vector3f wristOffset;

    public void render(Mob npc, NativeNpcModel model, NativeNpcPoseRenderer renderer, IceFishingAngler angler,
                       double ticks, float yaw, PoseStack stack, MultiBufferSource buffers, int light) {
        var rig = NativeNpcAssets.model("willy");
        if (source != rig || outfit != model) {
            source = rig;
            outfit = model;
            reference = new NativeNpcPose(rig);
            pose = new NativeNpcPose(model);
            wristOffset = wrist(model).sub(wrist(rig));
        }
        double since = angler.ticksAfterCatch(ticks) / 20;
        boolean pull = since >= 0 && since < 3.3;
        String action = pull ? "dock_hook" : "dock_wait";
        var clip = rig.clips().get("animation.willy." + action);
        double seconds = pull ? since : ticks / 20 + angler.ordinal() * .43;
        double phase = pull ? Math.min(1, seconds / clip.length()) : seconds / clip.length() % 1;
        reference.reset();
        reference.applyAt("animation.willy." + action, phase * clip.length());
        pose.reset();
        pose.sampleCostumeClip(rig, clip, phase, 1);
        pose.groundFeet(model.profile().groundOffset());
        renderer.render(npc, stack, buffers, light, model, pose, yaw);
        var grip = new Matrix4f().translate(0,model.profile().groundOffset(),0)
                .mul(pose.boneMatrix("forearm_right")).translate(wristOffset)
                .mul(new Matrix4f(reference.boneMatrix("forearm_right")).invert()).mul(reference.boneMatrix("dock_rod"));
        tackle.renderGrip(npc, pull, grip, yaw, seconds, true, stack, buffers, light);
        if (since >= 0 && since < 1.35 && !npc.isInvisible()) {
            stack.pushPose();
            stack.translate(0, npc.getBbHeight() + .2 + since * .55, 0);
            stack.mulPose(PortCamera.cameraOrientation(Minecraft.getInstance().getEntityRenderDispatcher()));
            var matrix = stack.last().pose();
            var vertices = buffers.getBuffer(RenderType.entityTranslucent(FISH));
            int alpha = (int)(255 * Math.min(1,(1.35-since)*2));
            for (int i=0;i<4;i++) {
                int u = i==1 || i==2 ? 1 : 0;
                int v = i<2 ? 1 : 0;
                PortVertex.of(vertices).addVertex(matrix, (u-.5F)*.55F, (.5F-v)*.55F, 0).setColor(255,255,255,alpha)
                        .setUv(u,v).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(0,1,0).endVertex();
            }
            stack.popPose();
        }
    }

    private static Vector3f wrist(NativeNpcModel rig) {
        var elbow = rig.bones().stream().filter(b -> b.name().equals("forearm_right")).findFirst().orElseThrow();
        var shoulder = rig.bones().get(elbow.parent());
        return new Vector3f(elbow.origin()).mul(2).sub(new Vector3f(shoulder.origin()));
    }
}
