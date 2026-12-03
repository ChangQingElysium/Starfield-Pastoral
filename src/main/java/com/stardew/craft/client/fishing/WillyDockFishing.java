package com.stardew.craft.client.fishing;

import com.mojang.blaze3d.vertex.PoseStack;
import com.stardew.craft.client.npcnative.NativeNpcPose;
import net.minecraft.world.entity.Mob;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/** The dock scene uses Willy's authored grip and the same bamboo rod and float as a player. */
public final class WillyDockFishing {
    private FishingRigPose rod;

    public void render(Mob willy, String clip, NativeNpcPose pose, float yaw, double seconds,
                       PoseStack stack, MultiBufferSource buffers, int light) {
        boolean pulling = "dock_hook".equals(clip);
        if ((!pulling && !"dock_wait".equals(clip)) || !pose.hasBone("dock_rod") || willy.isInvisible()) return;
        renderGrip(willy, pulling, pose.boneMatrix("dock_rod"), yaw, seconds, false, stack, buffers, light);
    }

    void renderGrip(Mob willy, boolean pulling, Matrix4f grip, float yaw, double seconds, boolean ice,
                    PoseStack stack, MultiBufferSource buffers, int light) {
        var rig = FishingRigAssets.rig;
        var floatModel = FishingBobberModels.get(0);
        if (rig == null || floatModel == null) return;
        if (rod == null || rod.rig != rig) rod = new FishingRigPose(rig);

        double flex = pulling ? Math.sin(seconds * 15) * Math.exp(-seconds * 1.65) * 10 : 0;
        rod.reset();
        rod.channels[rod.index("rod_shaft_middle")][3] = (float)flex;
        rod.channels[rod.index("rod_shaft_upper")][3] = (float)(flex * .7);
        rod.matrices();
        Matrix4f facing = new Matrix4f().rotateY((float)Math.toRadians(180 - yaw));
        Matrix4f attachment = new Matrix4f(facing).scale(1 / 16f).mul(grip)
                .mul(new Matrix4f(rod.world[rod.index("rod_anchor_main_grip")]).invert());
        FishingRodModels.render("bamboo_pole", rod, attachment, stack, buffers, light);

        var drift = facing.transformDirection(new Vector3f(-.12f, 0, -2.7f));
        BlockPos water = BlockPos.containing(willy.getX() + drift.x, willy.getY() - .5, willy.getZ() + drift.z);
        if (ice) {
            // Festival holes are two cells wide. Search along the rod rather than through the ice.
            var direction = new Vec3(drift.x, 0, drift.z).normalize();
            for (double dist = 2.7; dist >= .6; dist -= .25) {
                var at = willy.position().add(direction.scale(dist));
                var candidate = BlockPos.containing(at.x, willy.getY() - .5, at.z);
                if (!willy.level().getFluidState(candidate).is(net.minecraft.tags.FluidTags.WATER)) continue;
                water = candidate;
                drift.set((float)(at.x - willy.getX()), 0, (float)(at.z - willy.getZ()));
                break;
            }
        }
        var fluid = willy.level().getFluidState(water);
        if (fluid.isEmpty()) return;
        double surface = water.getY() + fluid.getHeight(willy.level(), water) - willy.getY();
        double bob = pulling ? Math.sin(seconds * Math.PI * 5) * .085 : Math.sin(seconds * Math.PI) * .035;
        Vec3 end = new Vec3(drift.x, surface + bob, drift.z);
        Matrix4f floatMatrix = FishingBobberModels.transform(floatModel, new Matrix4f().scale(1 / 16f),
                end, 0, end.y);
        FishingBobberModels.render(floatModel, floatMatrix, stack, buffers, light);
        Vec3 mainLine = FishingBobberModels.anchor(floatMatrix, floatModel.mainLine());
        FishingPresentationRenderer.renderRodLine(rod, attachment, stack, buffers, light, mainLine,
                pulling ? .013 : .065, 0xcfdad2);
    }
}
