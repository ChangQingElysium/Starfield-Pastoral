package com.stardew.craft.mixin;

import net.minecraft.core.NonNullList;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** Exposes the same mutable backing list as 1.21 SimpleContainer#getItems. */
@Mixin(SimpleContainer.class)
public interface PortSimpleContainerAccessor {
    @Accessor("items")
    NonNullList<ItemStack> stardewcraft$getItems();
}
