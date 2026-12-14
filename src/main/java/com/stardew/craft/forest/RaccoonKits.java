package com.stardew.craft.forest;

import com.google.gson.Gson;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.stardew.craft.client.npcnative.NativeNpcModel;
import com.stardew.craft.client.npcnative.NativeNpcPose;
import com.stardew.craft.client.npcnative.NativeNpcPoseRenderer;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.world.phys.AABB;

/** Perches on the existing repaired stump, in Forest.draw's birth order. */
final class RaccoonKits {
    private record Perch(double x, double y, double z, float yaw, int blinkMillis) {}
    private static final Perch[] PERCHES = {
            new Perch(-123.54, 66.5, 13.50, -12, 5000),
            new Perch(-129.5, 70.5, 11.45, 44, 4500),
            new Perch(-130.5, 65.5, 13.63, 8, 6000),
            new Perch(-124.5, 70.5, 12.45, -35, 4800),
            new Perch(-122.50, 65, 14.50, -20, 5000),
            new Perch(-128.35, 70, 11.50, 12, 5000),
            new Perch(-126.5, 70, 12.38, -6, 5200),
            new Perch(-125.50, 70.5, 8.5, -47, 4600)
    };
    static final AABB BOUNDS = new AABB(-132, 64, 7, -121, 72, 16);
    private static final NativeNpcPoseRenderer renderer = new NativeNpcPoseRenderer();
    private static NativeNpcModel open, blink;
    private static NativeNpcPose pose;

    static void load(ResourceManager resources) throws java.io.IOException {
        try (var in = resources.getResourceOrThrow(ResourceLocation.parse("stardewcraft:forest/raccoon_kit.json")).openAsReader()) {
            open = new Gson().fromJson(in, NativeNpcModel.class);
        }
        blink = new NativeNpcModel(open.version(), "stardewcraft:textures/entity/forest/raccoon_kit_blink.png",
                open.bones(), open.quads(), open.clips(), open.profile());
        resources.getResourceOrThrow(ResourceLocation.parse(open.texture()));
        resources.getResourceOrThrow(ResourceLocation.parse(blink.texture()));
        pose = new NativeNpcPose(open);
    }

    static void render(ForestRaccoon father, float partial, PoseStack stack, MultiBufferSource buffers, double song) {
        double millis = (father.level().getGameTime() % 2700000 + partial) * 50;
        for (int i = 0; i < father.kits(); i++) {
            var perch = PERCHES[i];
            var coat = millis % perch.blinkMillis < 200 ? blink : open;
            pose.reset();
            // Five kits lean over a lip, the three turned profiles sit upright on the thicker ledges.
            if (i != 1 && i != 3 && i != 7) {
                pose.addPosition("head", 0, -1.6, -.85);
                pose.addRotation("head", 5, 0, 0);
            }
            if (song >= 60) {
                double beat = Math.max(0, (song - 60) / 5.94 - i);
                double call = Math.sin(beat * Math.PI / 4);
                pose.addRotation("head", -10 * Math.max(0, call), 4 * call, 3 * call);
            }
            stack.pushPose();
            stack.translate(perch.x - father.getX(), perch.y - father.getY(), perch.z - father.getZ());
            stack.mulPose(Axis.YP.rotationDegrees(180 - perch.yaw));
            stack.scale(1 / 16f, 1 / 16f, 1 / 16f);
            renderer.renderGeometry(stack, buffers, LevelRenderer.getLightColor(father.level(),
                    BlockPos.containing(perch.x, perch.y + .4, perch.z)), coat, pose);
            stack.popPose();
        }
    }
    private RaccoonKits() {}
}
