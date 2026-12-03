package com.stardew.craft.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.phys.AABB;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Map;
import java.util.WeakHashMap;

final class DisplayedItemBounds {
    private static final Map<BakedModel, AABB> BOUNDS = Collections.synchronizedMap(new WeakHashMap<>());

    private DisplayedItemBounds() {}

    static AABB fixed(BakedModel model) {
        return BOUNDS.computeIfAbsent(model, DisplayedItemBounds::measure);
    }

    private static AABB measure(BakedModel model) {
        var transform = new PoseStack();
        model.getTransforms().getTransform(ItemDisplayContext.FIXED).apply(false, transform);
        transform.translate(-.5, -.5, -.5);
        var quads = new ArrayList<>(model.getQuads(null, null, RandomSource.create(0)));
        for (Direction side : Direction.values()) {
            quads.addAll(model.getQuads(null, side, RandomSource.create(0)));
        }
        if (quads.isEmpty()) return new AABB(-.5, -.5, -.5, .5, .5, .5);
        var min = new Vector3f(Float.POSITIVE_INFINITY);
        var max = new Vector3f(Float.NEGATIVE_INFINITY);
        var point = new Vector3f();
        for (var quad : quads) {
            int[] vertices = quad.getVertices();
            int stride = vertices.length / 4;
            for (int index = 0; index < vertices.length; index += stride) {
                point.set(Float.intBitsToFloat(vertices[index]), Float.intBitsToFloat(vertices[index+1]),
                        Float.intBitsToFloat(vertices[index+2]));
                transform.last().pose().transformPosition(point);
                min.min(point);
                max.max(point);
            }
        }
        return new AABB(min.x, min.y, min.z, max.x, max.y, max.z);
    }
}
