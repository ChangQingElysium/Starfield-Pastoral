package com.stardew.craft.client.npcnative;

import com.mojang.blaze3d.vertex.PoseStack;
import com.stardew.craft.item.ModItems;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemDisplayContext;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/** Both painters work on the south face of the same tilted easel, rotated west in the scene. */
public final class LeahLessonBrush {
    private LeahLessonBrush() {}

    // In world units relative to the painter's feet. Choose a texel on the actual
    // 9.24 x 11.88 canvas before applying its -22.5-degree lean and the scene transform.
    private static Vector3f contact(Vector3f grip, double time, boolean student) {
        double angle = Math.toRadians(-22.5);
        double stroke = Math.sin(time * (student ? 3.1 : 4.2));
        double across = (student ? 7.4 : 8.5) + (student ? .85 : 1.6) * stroke;
        double rise = (student ? 6 : 7) + 1.25 * stroke + .52 * Math.sin(time * 2.6);
        double y = 6.72 + rise * Math.cos(angle) - .67 * Math.sin(angle);
        double z = 11.32 + rise * Math.sin(angle) + .67 * Math.cos(angle);
        var preferred = new Vector3f((float)(-.79 + (z-8)*1.34/16), (float)(.085+y*1.34/16),
                (float)((student ? -.18 : .24)-(across-8)*1.34/16));
        // Intersect the bristle reach with the canvas plane. The handle remains
        // in the palm and the physical length remains constant throughout a stroke.
        var normal = new Vector3f((float)Math.cos(angle), (float)-Math.sin(angle), 0);
        float length = .40f;
        float depth = com.stardew.craft.port.PortJava.clamp(preferred.sub(grip, new Vector3f()).dot(normal), -length, length);
        var projected = new Vector3f(grip).fma(depth, normal);
        var tangent = preferred.sub(projected);
        if (tangent.lengthSquared() < 1e-7f) tangent.set(0,0,-1);
        return projected.fma((float)Math.sqrt(Math.max(0, length*length-depth*depth)), tangent.normalize());
    }

    public static void npc(NativeNpcPose pose, Entity actor, float yaw, float ground, double time,
                           PoseStack stack, MultiBufferSource buffers, int light) {
        var grip = pose.boneMatrix("forearm_right").transformPosition(new Vector3f(-5.5f, 13, -.65f));
        grip.add(0, ground, 0).div(16).rotateY((float)Math.toRadians(180-yaw));
        draw(grip, contact(grip,time,false), new Vector3f(0,0,1), actor, stack, buffers, light);
    }

    public static void student(Vector3f grip, Entity actor, float yaw, float age,
                               PoseStack stack, MultiBufferSource buffers, int light) {
        // The player model layer is reflected on X/Y, scaled by PlayerRenderer and
        // translated by LivingEntityRenderer. Convert the canvas into that same space.
        var worldGrip = new Vector3f(-grip.x, 1.501f-grip.y, grip.z).mul(.9375f)
                .rotateY((float)Math.toRadians(180-yaw));
        var target = contact(worldGrip, age / 20, true).rotateY((float)Math.toRadians(yaw-180)).div(.9375f);
        target.set(-target.x, 1.501f-target.y, target.z);
        draw(grip, target, new Vector3f(1,0,0), actor, stack, buffers, light);
    }

    private static void draw(Vector3f grip, Vector3f target, Vector3f front, Entity actor, PoseStack stack,
                             MultiBufferSource buffers, int light) {
        var direction = target.sub(grip, new Vector3f());
        // On the original 16px project brush, (3.5,12.5) is the grip, (12.5,2.5) the bristle.
        var shaft = new Vector3f(9,10,0).div(16);
        float scale = direction.length()/shaft.length();
        stack.pushPose();
        stack.translate(grip.x,grip.y,grip.z);
        var orientation = new Quaternionf().rotationTo(shaft.normalize(), direction.normalize());
        // The grip-to-tip line fixes two axes. Roll the broad ferrule face towards
        // the open side of the easel, just as a painter lays a flat brush against it.
        front.fma(-direction.dot(front),direction);
        if (front.lengthSquared() > .0001f) {
            float roll = new Vector3f(0,0,1).rotate(orientation).angleSigned(front.normalize(),direction);
            orientation.premul(new Quaternionf().rotationAxis(roll,direction));
        }
        stack.mulPose(orientation);
        stack.scale(scale,scale,scale);
        stack.translate(4.5/16,4.5/16,0);
        Minecraft.getInstance().getItemRenderer().renderStatic(ModItems.PAINTBRUSH.toStack(), ItemDisplayContext.NONE,
                light, OverlayTexture.NO_OVERLAY, stack, buffers, actor.level(), actor.getId());
        stack.popPose();
    }
}
