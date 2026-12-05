package com.stardew.craft.building.runtime;

import com.stardew.craft.item.SimpleStardewItem;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;

/** Construction writes a journaled world change, including its own block updates. */
abstract class BuildingDocumentItem extends SimpleStardewItem {
    BuildingDocumentItem(Properties properties) {
        super("stardewcraft.type.building", -1, properties.stacksTo(1));
    }

    @Override
    public final InteractionResult onItemUseFirst(ItemStack stack, UseOnContext context) {
        // Run after interaction permissions, before MinecraftForge captures ordinary item placement.
        // Otherwise the newly registered building protects its own cells during MultiPlace.
        var player = context.getPlayer();
        if (player == null || player.getCooldowns().isOnCooldown(this)) return InteractionResult.PASS;
        return useOn(context);
    }
}
