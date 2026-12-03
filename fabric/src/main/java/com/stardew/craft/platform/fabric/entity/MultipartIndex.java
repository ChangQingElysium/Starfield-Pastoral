package com.stardew.craft.platform.fabric.entity;

import it.unimi.dsi.fastutil.ints.Int2ObjectMap;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;

public interface MultipartIndex {
    Int2ObjectMap<Entity> stardewcraft$parts();

    static void add(Entity entity, Level level) {
        if (entity instanceof MultipartParent parent && parent.isMultipartEntity()) {
            var index = ((MultipartIndex) level).stardewcraft$parts();
            for (var part : parent.getParts()) index.put(part.getId(), part);
        }
    }

    static void remove(Entity entity, Level level) {
        if (entity instanceof MultipartParent parent && parent.isMultipartEntity()) {
            var index = ((MultipartIndex) level).stardewcraft$parts();
            for (var part : parent.getParts()) index.remove(part.getId(), part);
        }
    }
}
