package com.stardew.craft.item;

import com.stardew.craft.port.PortItemData;
import com.stardew.craft.port.net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import com.stardew.craft.port.net.minecraft.world.item.component.CustomModelData;
import net.minecraft.world.level.Level;
import java.util.List;

/** Decorative packages, not fabricated food SKUs. One item with explicit visual variants. */
public final class JojaDisplayGoodsItem extends SimpleStardewItem {
    public static final List<String> VARIANTS=List.of("orange_flat_pack","red_flat_pack","yellow_carton","magenta_carton","blue_long_box","dark_carton","red_bag","green_jar","purple_jar","silver_can","olive_tin","orange_tin","cyan_can","pink_can","red_can","green_bottle","cyan_flat_pack_a","cyan_flat_pack_b","cyan_flat_pack_c","green_flat_pack_a","green_flat_pack_b","green_flat_pack_c","yellow_flat_pack_a","yellow_flat_pack_b","yellow_flat_pack_c");
    public JojaDisplayGoodsItem(Properties p){super("stardewcraft.type.furniture_accessory",-1,p);}
    public static int variant(ItemStack stack){return com.stardew.craft.port.PortJava.clamp(PortItemData.getOrDefault(stack, DataComponents.CUSTOM_MODEL_DATA,CustomModelData.DEFAULT).value(),0,VARIANTS.size()-1);}
    /** Longest displayed axis on a shelf, in model units. GUI normalization is independent. */
    public double shelfDisplayExtent(ItemStack stack) {
        return switch (VARIANTS.get(variant(stack))) {
            case "olive_tin" -> 10.0 / 3.0;
            case "orange_tin" -> 10.0 / 3.0;
            default -> 5.0;
        };
    }
    public static ItemStack stack(int index){var stack=new ItemStack(ModItems.JOJA_DISPLAY_GOODS.get());PortItemData.set(stack, DataComponents.CUSTOM_MODEL_DATA,new CustomModelData(com.stardew.craft.port.PortJava.clamp(index,0,VARIANTS.size()-1)));return stack;}
    @Override public Component getName(ItemStack stack){String name=VARIANTS.get(variant(stack));if(name.matches(".*_[abc]$"))return Component.translatable("item.stardewcraft.joja_display_goods."+name.substring(0,name.length()-2)).append(" "+name.substring(name.length()-1).toUpperCase(java.util.Locale.ROOT));return Component.translatable("item.stardewcraft.joja_display_goods."+name);}
    @Override public void appendHoverText(ItemStack stack, @javax.annotation.Nullable Level level, List<Component> text, TooltipFlag f){super.appendHoverText(stack,level,text,f);text.add(Component.translatable("item.stardewcraft.joja_display_goods.desc").withStyle(net.minecraft.ChatFormatting.DARK_GRAY));}
    @Override public InteractionResultHolder<ItemStack> use(Level level,Player player,InteractionHand hand){var stack=player.getItemInHand(hand);if(!player.isShiftKeyDown())return InteractionResultHolder.pass(stack);if(!level.isClientSide){PortItemData.set(stack, DataComponents.CUSTOM_MODEL_DATA,new CustomModelData((variant(stack)+1)%VARIANTS.size()));player.displayClientMessage(getName(stack),true);}return InteractionResultHolder.sidedSuccess(stack,level.isClientSide);}
}
