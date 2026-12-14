package com.stardew.craft.mixin;

import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(Entity.class)
public interface EntityGroundNoBlocksAccessor {
    @Accessor("onGroundNoBlocks")
    boolean stardewcraft$onGroundNoBlocks();
}
