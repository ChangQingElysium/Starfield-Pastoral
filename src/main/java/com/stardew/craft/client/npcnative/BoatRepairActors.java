package com.stardew.craft.client.npcnative;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.stardew.craft.cutscene.runtime.EventActorEntity;
import com.stardew.craft.cutscene.runtime.EventPlayer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.level.block.Blocks;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/** The cinematic doubles are rendered by the world entity pass, with the dock's actual light and depth. */
public final class BoatRepairActors {
    private final NativeNpcPoseRenderer renderer = new NativeNpcPoseRenderer();
    private NativeNpcModel willy, robin;
    private NativeNpcPose brace, strike;

    public boolean render(EventActorEntity actor, float partial, PoseStack stack, MultiBufferSource buffers, int light) {
        String action = actor.getCustomAnimationName();
        boolean holdsBoard = "willy".equals(actor.getNpcId()) && "animation.willy.fit_timber".equals(action);
        if (!holdsBoard && !("robin".equals(actor.getNpcId()) && "animation.robin.construction_low".equals(action))) return false;
        var player = EventPlayer.get();
        if (player.currentEvent() == null || !com.stardew.craft.gingerisland.WillyRepairNight.EVENT.equals(player.currentEvent().id())) return false;
        double seconds = Math.max(0, player.presentationTick() - actor.presentationStart + partial) / 20.0;
        var model = NativeNpcAssets.seasonalModel(actor, holdsBoard ? "willy" : "robin_construction");
        NativeNpcPose pose;
        if (holdsBoard) {
            if (willy != model) { willy = model; brace = new NativeNpcPose(willy); }
            pose = brace;
            pose.reset();
            pose.apply("animation.willy.fit_timber", seconds);
        } else {
            if (robin != model) { robin = model; strike = new NativeNpcPose(robin); }
            pose = strike;
            pose.reset();
            // Two authored hammer strokes followed by a settling hold. Hit sounds use the same
            // event clock and fall at .82 and 1.83 seconds in each 3.2-second cycle.
            pose.apply(action, seconds);
        }
        pose.groundFeet(model.profile().groundOffset());
        stack.pushPose();
        stack.mulPose(Axis.YP.rotationDegrees(180 - actor.getYRot()));
        stack.scale(1/16f, 1/16f, 1/16f);
        stack.translate(0, model.profile().groundOffset(), 0);
        renderer.renderGeometry(stack, buffers, light, model, pose);
        if (holdsBoard) {
            var left = pose.boneMatrix("forearm_left").transformPosition(new Vector3f(5, 12, -1));
            var right = pose.boneMatrix("forearm_right").transformPosition(new Vector3f(-5, 12, -1));
            var axis = new Vector3f(left).sub(right).normalize();
            var middle = left.add(right).mul(.5f);
            stack.translate(middle.x, middle.y - .9, middle.z);
            stack.mulPose(new Quaternionf().rotationTo(new Vector3f(1,0,0), axis));
            stack.scale(19, 1.6f, 3.2f);
            stack.translate(-.5, -.5, -.5);
            Minecraft.getInstance().getBlockRenderer().renderSingleBlock(Blocks.SPRUCE_PLANKS.defaultBlockState(),
                    stack, buffers, light, OverlayTexture.NO_OVERLAY);
        }
        stack.popPose();
        return true;
    }
}
