package com.stardew.craft.platform.fabric.entity;

import net.minecraft.world.entity.Entity;

public interface MultipartParent {
    boolean isMultipartEntity();
    Entity[] getParts();
}
