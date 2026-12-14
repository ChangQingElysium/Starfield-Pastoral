package com.stardew.craft.client.tool;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.stardew.craft.item.tool.WateringCanItem;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.Sheets;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;

import com.stardew.craft.port.PortVertex;
/** A gravity-level surface clipped to the nine-pixel-high well in the held model. */
public final class WateringCanSurface {
    private static final float FRONT = 6, BACK = 12, NEAR = 6, FAR = 10;
    private static final float BED = 3.5f, FULL = 9.1f, LIP = 9.96f;
    private static final ResourceLocation WATER = new ResourceLocation("block/water_still");

    private WateringCanSurface() {}

    record Surface(float level, float slopeX, float slopeZ) {
        float height(float x, float z) {
            return level + (x - (FRONT + BACK) * .5f) * slopeX + (z - (NEAR + FAR) * .5f) * slopeZ;
        }
    }

    static Surface surface(float fraction, float slopeX, float slopeZ) {
        float depth = Mth.clamp(fraction, 0, 1) * (FULL - BED);
        double dx = Math.abs(slopeX) * (BACK - FRONT), dz = Math.abs(slopeZ) * (FAR - NEAR);
        double span = dx + dz;
        double low = 0, high = Math.min(depth + span, LIP - BED);
        // Solve for the volume below a plane. Once a corner crosses the bed, the
        // remaining water pools there. At the lip, the visible plane is spill-limited.
        for (int i = 0; i < 17; i++) {
            double h = (low + high) * .5;
            if (depthBelow(h, dx, dz) < depth) low = h;
            else high = h;
        }
        return new Surface(BED + (float) ((low + high - span) * .5), slopeX, slopeZ);
    }

    private static double depthBelow(double high, double dx, double dz) {
        double wide = Math.max(dx,dz), narrow = Math.min(dx,dz);
        if (high >= wide + narrow) return high - (wide + narrow) * .5;
        if (narrow < .0001) return wide < .0001 ? high : high * high / (2 * wide);
        return (cube(high) - cube(high - wide) - cube(high - narrow) + cube(high - wide - narrow))
                / (6 * wide * narrow);
    }

    private static double cube(double x) {
        return x > 0 ? x * x * x : 0;
    }

    public static void render(ItemStack stack, ItemDisplayContext context, PoseStack poses,
                              MultiBufferSource buffers, int light, int overlay) {
        if (context == ItemDisplayContext.GUI || !(stack.getItem() instanceof WateringCanItem can)) return;
        int water = can.getWater(stack);
        if (water <= 0) return;
        var pose = poses.last();
        var matrix = pose.pose();
        float slopeX = 0, slopeZ = 0;
        if (context == ItemDisplayContext.NONE || context.firstPerson()
                || context == ItemDisplayContext.THIRD_PERSON_LEFT_HAND || context == ItemDisplayContext.THIRD_PERSON_RIGHT_HAND) {
            float up = Math.max(.12f, matrix.m11());
            slopeX = Mth.clamp(-matrix.m01() / up, -2.5f, 2.5f);
            slopeZ = Mth.clamp(-matrix.m21() / up, -2.5f, 2.5f);
        }
        var surface = surface((float) water / can.getTier().getCapacity(), slopeX, slopeZ);
        var sprite = Minecraft.getInstance().getTextureAtlas(InventoryMenu.BLOCK_ATLAS).apply(WATER);
        var vertices = buffers.getBuffer(Sheets.cutoutBlockSheet());
        draw(vertices, pose, sprite, surface, light, overlay);
    }

    private record Corner(float x, float y, float z) {}

    private static void draw(VertexConsumer out, PoseStack.Pose pose, TextureAtlasSprite sprite,
                             Surface surface, int light, int overlay) {
        var corners = new Corner[]{corner(surface, FRONT, FAR), corner(surface, BACK, FAR),
                corner(surface, BACK, NEAR), corner(surface, FRONT, NEAR)};
        var clipped = new Corner[5];
        int count = 0;
        float floor = BED + .012f;
        for (int i = 0; i < corners.length; i++) {
            var a = corners[i];
            var b = corners[(i + 1) % corners.length];
            if (a.y > floor) clipped[count++] = a;
            if ((a.y > floor) != (b.y > floor)) {
                float t = (floor - a.y) / (b.y - a.y);
                clipped[count++] = new Corner(Mth.lerp(t, a.x, b.x), floor, Mth.lerp(t, a.z, b.z));
            }
        }
        float normal = 1 / Mth.sqrt(1 + surface.slopeX * surface.slopeX + surface.slopeZ * surface.slopeZ);
        if (count == 4) {
            for (int i = 0; i < 4; i++) vertex(out, pose, sprite, clipped[i], surface, normal, light, overlay);
        } else {
            for (int i = 1; i + 1 < count; i++) {
                vertex(out, pose, sprite, clipped[0], surface, normal, light, overlay);
                vertex(out, pose, sprite, clipped[i], surface, normal, light, overlay);
                vertex(out, pose, sprite, clipped[i + 1], surface, normal, light, overlay);
                vertex(out, pose, sprite, clipped[i + 1], surface, normal, light, overlay);
            }
        }
    }

    private static Corner corner(Surface surface, float x, float z) {
        return new Corner(x, surface.height(x,z), z);
    }

    private static void vertex(VertexConsumer out, PoseStack.Pose pose, TextureAtlasSprite sprite,
                               Corner point, Surface surface, float normal, int light, int overlay) {
        PortVertex.of(out).addVertex(pose, point.x / 16, point.y / 16, point.z / 16).setColor(125, 193, 246, 255)
                .setUv(com.stardew.craft.port.PortSprites.getU(sprite, (float) ((point.x - FRONT) / 8)), com.stardew.craft.port.PortSprites.getV(sprite, (float) ((point.z - NEAR) / 8)))
                .setOverlay(overlay).setLight(light)
                .setNormal(pose, -surface.slopeX * normal, normal, -surface.slopeZ * normal).endVertex();
    }
}
