package com.stardew.craft.client.npcnative;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.Sheets;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/** The same wooden spoon used in Gus's kitchen, held by its handle throughout Harvey's motions. */
final class HarveyDinnerSpoon {
    private static final ModelResourceLocation SPOON = new ModelResourceLocation(new ResourceLocation("stardewcraft:event/gus/spoon"), "standalone");

    private static final float GRIP_TO_BOWL = 13.4F - 6.355F;

    static Vector3f aimStirringArm(NativeNpcPose pose, Vec3 feet, float yaw, float ground, Vec3 target) {
        // Transform the liquid contact into the same model space as both arm bones.
        var bowl = target.subtract(feet).scale(16).toVector3f()
                .rotateY((float)Math.toRadians(yaw-180)).sub(0,ground,0);
        var shoulder = pose.boneMatrix("arm_right").transformPosition(new Vector3f(-4,23,0));
        var elbow = pose.boneMatrix("forearm_right").transformPosition(new Vector3f(-4,18,0));
        var grip = palm(pose);
        float upper = shoulder.distance(elbow), lower = elbow.distance(grip);
        // Choose a grip on the fixed-length spoon, towards the near rim and above the sauce.
        var gripTarget = bowl.add(new Vector3f(-.18F,.77F,.61F).normalize(GRIP_TO_BOWL),new Vector3f());
        if (shoulder.distance(gripTarget) >= upper+lower-.01F)
            gripTarget.set(shoulder).sub(bowl).normalize(GRIP_TO_BOWL).add(bowl);
        var reach = gripTarget.sub(shoulder,new Vector3f());
        float length = Mth.clamp(reach.length(),Math.abs(upper-lower)+.001F,upper+lower-.001F);
        reach.normalize();
        float along = (upper*upper-lower*lower+length*length)/(2*length);
        // Keep the authored elbow bend on its original side of the shoulder-to-grip line.
        var bend = elbow.sub(shoulder,new Vector3f());
        bend.fma(-bend.dot(reach),reach);
        if (bend.lengthSquared()<.00001F) bend.set(-1,0,0).fma(reach.x,reach);
        var elbowTarget = new Vector3f(shoulder).fma(along,reach)
                .fma((float)Math.sqrt(Math.max(0,upper*upper-along*along)),bend.normalize());
        align(pose,"arm_right",shoulder,elbow,elbowTarget);
        var pivot = pose.boneMatrix("forearm_right").transformPosition(new Vector3f(-4,18,0));
        align(pose,"forearm_right",pivot,palm(pose),gripTarget);
        return bowl.sub(palm(pose)).normalize();
    }

    private static void align(NativeNpcPose pose,String bone,Vector3f pivot,Vector3f from,Vector3f to) {
        var rotation = new Quaternionf().rotationTo(from.sub(pivot,new Vector3f()).normalize(),
                to.sub(pivot,new Vector3f()).normalize());
        var transform = new Matrix4f().translation(pivot).rotate(rotation)
                .translate(-pivot.x,-pivot.y,-pivot.z).mul(pose.boneMatrix(bone));
        pose.overrideWorldTransform(bone,transform);
    }

    private static Vector3f palm(NativeNpcPose pose) {
        return pose.boneMatrix("forearm_right").transformPosition(new Vector3f(-5.2F,12.7F,-.8F));
    }

    static void render(String clip, Vector3f stirAim, NativeNpcPose pose, float yaw, float ground, PoseStack stack, MultiBufferSource buffers, int light) {
        var hand = palm(pose);
        var aim = stirAim == null ? new Vector3f(1,-4,-6).normalize() : stirAim;
        boolean stirring = "dinner_stir".equals(clip);
        if (!stirring) {
            var mouth = pose.boneMatrix("head").transformPosition(new Vector3f(0,24.35F,-5.15F));
            var towardMouth = mouth.sub(hand);
            float distance = towardMouth.length();
            if (distance > .01F) aim.lerp(towardMouth.div(distance),Mth.clamp((13-distance)/7,0,1)).normalize();
        }
        stack.pushPose();
        stack.mulPose(Axis.YP.rotationDegrees(180-yaw));
        stack.translate(hand.x/16,(hand.y+ground)/16,hand.z/16);
        stack.mulPose(new Quaternionf().rotationTo(new Vector3f(0,-1,0),aim));
        float size = stirring ? 1 : .72F;
        stack.scale(size,size,size);
        stack.translate(-.5,-13.4/16,-.5);
        var mc = Minecraft.getInstance();
        mc.getBlockRenderer().getModelRenderer().renderModel(stack.last(),buffers.getBuffer(Sheets.cutoutBlockSheet()),null,
                mc.getModelManager().getModel(SPOON),1,1,1,light,OverlayTexture.NO_OVERLAY);
        stack.popPose();
    }
}
