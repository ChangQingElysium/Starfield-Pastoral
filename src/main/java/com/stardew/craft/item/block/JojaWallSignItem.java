package com.stardew.craft.item.block;

import com.stardew.craft.block.ModBlocks;
import com.stardew.craft.block.decor.JojaWallSignBlock;
import com.stardew.craft.item.StardewBlockItem;
import net.minecraft.network.chat.Component;
import net.minecraft.world.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

public final class JojaWallSignItem extends StardewBlockItem {
    public JojaWallSignItem(Properties properties){super(ModBlocks.JOJA_WALL_SIGN.get(),"stardewcraft.type.furniture",-1,"block.stardewcraft.joja_wall_sign.desc",properties);}
    @Override public Component getName(ItemStack stack){return Component.translatable("block.stardewcraft.joja_wall_sign."+JojaWallSignBlock.itemStyle(stack).getSerializedName());}
    @Override public InteractionResultHolder<ItemStack> use(Level level,Player player,InteractionHand hand){
        var stack=player.getItemInHand(hand);if(!player.isShiftKeyDown())return InteractionResultHolder.pass(stack);
        if(!level.isClientSide){JojaWallSignBlock.setItemStyle(stack,JojaWallSignBlock.itemStyle(stack).next());player.displayClientMessage(getName(stack),true);}
        return InteractionResultHolder.sidedSuccess(stack,level.isClientSide);
    }
}
