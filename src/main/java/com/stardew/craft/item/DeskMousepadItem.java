package com.stardew.craft.item;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import java.util.List;

/** A removable computer accessory, not another block occupying the same tabletop cell. */
public final class DeskMousepadItem extends SimpleStardewItem {
    public DeskMousepadItem(Properties properties) {
        super("stardewcraft.type.furniture_accessory", -1, properties);
    }

    @Override
    public void appendHoverText(ItemStack stack, @javax.annotation.Nullable net.minecraft.world.level.Level level, List<Component> tooltip, TooltipFlag flag) {
        super.appendHoverText(stack, level, tooltip, flag);
        tooltip.add(Component.translatable("item.stardewcraft.desk_mousepad.desc").withStyle(ChatFormatting.DARK_GRAY));
    }
}
