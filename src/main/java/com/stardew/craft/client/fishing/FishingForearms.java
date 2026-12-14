package com.stardew.craft.client.fishing;

import com.mojang.blaze3d.vertex.PoseStack;
import com.stardew.craft.fishing.FishingPresentationPhase;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import com.stardew.craft.port.net.minecraft.client.resources.PlayerSkin;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.player.PlayerModelPart;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import java.util.EnumSet;

/** The distal part of a rigid native arm, with a separately fitted sleeve and palm cap. */
final class FishingForearms {
    private record Skin(ModelPart.Cube sides, ModelPart.Cube palm, ModelPart.Cube wrist) {
        Skin(int u, int v, int width, int length, float puff) {
            this(new ModelPart.Cube(u,v+12-length,-width*.5f,1.5f-length,-2,width,length,4,puff,puff,puff,false,64,64,
                            EnumSet.of(Direction.WEST,Direction.EAST,Direction.NORTH,Direction.SOUTH)),
                    new ModelPart.Cube(u,v,-width*.5f,-10.5f,-2,width,12,4,puff,puff,puff,false,64,64,
                            EnumSet.of(Direction.UP)),
                    new ModelPart.Cube(u,v+12,-width*.5f,1.5f-length,-2,width,length,4,puff,puff,puff,false,64,64,
                            EnumSet.of(Direction.DOWN)));
        }
    }
    private static final Skin[][][][] SKINS = new Skin[2][2][2][2];
    static {
        for (int slim=0; slim<=1; slim++) for (int left=0; left<=1; left++) for (int sleeve=0; sleeve<=1; sleeve++) {
            int u = left==0 ? 40 : sleeve==0 ? 32 : 48;
            int v = left==0 ? (sleeve==0 ? 16 : 32) : 48;
            float puff = sleeve==0 ? 0 : .25f;
            SKINS[0][slim][left][sleeve] = new Skin(u,v,4-slim,8,puff);
            SKINS[1][slim][left][sleeve] = new Skin(u,v,4-slim,12,puff);
        }
    }

    static void draw(AbstractClientPlayer player, FishingPresentationClient.State state, boolean main,
                     PoseStack stack, MultiBufferSource buffers, int light) {
        if (state.viewMount == null) return;
        var inverse = new Matrix4f(state.viewMount).invert();
        boolean authoredArm = main && state.viewElbow != null;
        var near = inverse.transformPosition(authoredArm ? new Vector3f(state.viewElbow)
                : new Vector3f(main ? 18.5f : -13.4f, main ? -20 : -31, main ? -9.1f : 7.5f));
        var palm = main ? FishingHandView.mainPalm(state.pose) : FishingStroke.reelPalm(state.pose);
        float reach = state.supportWeight;
        boolean catching = !main && FishingCatchMotion.owns(state);
        if (main) {
            // The handle runs across the inside of the palm. Lead with the knuckles
            // and keep the wrist on the outside of the handle as the rod pitches.
            palm.add(inverse.transformDirection(new Vector3f(1.05f, -.11f, .38f)));
        } else if (catching) {
            double t = state.elapsed();
            if (t >= state.hideTime()) return;
            var target = FishingCatchMotion.support(state,t);
            palm = inverse.transformPosition(new Vector3f(target));
            near = inverse.transformPosition(target.add(-4.75f,-22.2f,17.3f));
        } else if (state.phase == FishingPresentationPhase.CATCH) {
            double t = state.elapsed();
            if (t >= state.hideTime()) return;
            if (t >= state.catchTime() - .40) {
                reach = FishingPresentationClient.smooth((float)((t - state.catchTime() + .40) / .40));
                var hold = FishingHandView.inspectionPoint(state, t);
                hold.add(state.fish ? -1.55f : .85f, state.fish ? .9f : -1.7f, state.fish ? -1.35f : -.6f);
                palm = inverse.transformPosition(hold);
            }
        }
        boolean winding = !main && (state.phase == FishingPresentationPhase.MINIGAME || FishingExitMotion.owns(state.phase));
        if (!main && !catching) {
            if (winding) {
                palm = crankHand(state, inverse, palm);
                var cameraPalm = state.viewMount.transformPosition(new Vector3f(palm));
                var orbit = state.pose.anchor("rod_anchor_reel_handle").sub(state.pose.anchor("rod_crank"));
                var axle = FishingStroke.reelAxle(state.pose);
                orbit.fma(-orbit.dot(axle), axle);
                state.viewMount.transformDirection(orbit);
                // Let the wrist follow the knob while the elbow travels less than the hand.
                near = inverse.transformPosition(cameraPalm.add(-6.4f,-21.5f,16.5f).fma(-.85f * reach,orbit));
            } else {
                var belowFrame = inverse.transformPosition(new Vector3f(-12.5f, -23, -9.4f));
                palm.lerp(belowFrame, 1 - reach);
            }
        }
        var y = new Vector3f(palm).sub(near).normalize();
        var x = inverse.transformDirection(new Vector3f(-1, 0, 0)).normalize();
        if (winding) {
            var axle = FishingStroke.reelAxle(state.pose);
            // The wrist follows the handle's axle. It stays facing one way as the crank rotates.
            if (axle.dot(x) < 0) axle.negate();
            if (Math.abs(axle.dot(y)) < .94f) x.lerp(axle, .63f * reach);
        }
        x.fma(-x.dot(y), y).normalize();
        var z = new Vector3f(x).cross(y);
        var rotation = new Matrix3f().setColumn(0,x).setColumn(1,y).setColumn(2,z);
        boolean mirror = player.getMainArm()==HumanoidArm.LEFT;
        boolean left = main==mirror;
        var skin = SKINS[main && !authoredArm ? 0 : 1][com.stardew.craft.port.net.minecraft.client.resources.PlayerSkin.of(player).model()==PlayerSkin.Model.SLIM ? 1 : 0][left ? 1 : 0];
        stack.pushPose();
        stack.translate(palm.x,palm.y,palm.z);
        stack.mulPose(rotation.getNormalizedRotation(new Quaternionf()));
        stack.scale(mirror ? -16 : 16,16,16);
        var buffer = buffers.getBuffer(RenderType.entityCutout(com.stardew.craft.port.net.minecraft.client.resources.PlayerSkin.of(player).texture()));
        for (int i=0;i<skin.length;i++) {
            if (i==1 && !player.isModelPartShown(left ? PlayerModelPart.LEFT_SLEEVE : PlayerModelPart.RIGHT_SLEEVE)) continue;
            skin[i].sides.compile(stack.last(),buffer,light,OverlayTexture.NO_OVERLAY,1,1,1,1);
            skin[i].palm.compile(stack.last(),buffer,light,OverlayTexture.NO_OVERLAY,1,1,1,1);
            skin[i].wrist.compile(stack.last(),buffer,light,OverlayTexture.NO_OVERLAY,1,1,1,1);
        }
        stack.popPose();
    }

    static Vector3f crankHand(FishingPresentationClient.State state, Matrix4f inverse, Vector3f palm) {
        float need = 1 - state.supportWeight;
        if (need <= 0) return palm;
        var under = inverse.transformPosition(new Vector3f(-11.5f,-23,-9.5f));
        var arc = inverse.transformDirection(new Vector3f(-2.8f,-2.3f,1.15f));
        return palm.lerp(under,need).fma(4 * need * (1-need),arc);
    }

    private FishingForearms() {}
}
