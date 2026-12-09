package com.stardew.craft.mixin;

import net.minecraft.world.entity.ai.navigation.PathNavigation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** Speed modifier of the path being followed, for off-screen NPC movement. */
@Mixin(PathNavigation.class)
public interface PathNavigationSpeedAccessor {
    @Accessor("speedModifier")
    double stardewcraft$speedModifier();
}
