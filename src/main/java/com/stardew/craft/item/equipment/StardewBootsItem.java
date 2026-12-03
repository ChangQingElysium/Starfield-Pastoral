package com.stardew.craft.item.equipment;

import com.stardew.craft.port.PortItemData;
import com.stardew.craft.combat.equipment.EquipmentStats;
import com.stardew.craft.item.IStardewItem;
import com.stardew.craft.item.weapon.WeaponIcons;
import net.minecraft.ChatFormatting;
import com.stardew.craft.port.net.minecraft.core.component.DataComponents;
import com.stardew.craft.port.net.minecraft.world.item.component.CustomData;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;

import java.util.List;

/**
 * SDV 靴子物品基类
 * 提供防御和免疫两个属性，通过 V 键 UI 穿戴。
 */
@SuppressWarnings("null")
public class StardewBootsItem extends Item implements IStardewItem {

    private final BootsType bootsType;
    private static final String TAILORED_STATS = "stardewcraft:tailored_boot_stats";

    public StardewBootsItem(BootsType bootsType, Properties properties) {
        super(properties.stacksTo(1));
        this.bootsType = bootsType;
    }

    public BootsType getBootsType() {
        return bootsType;
    }

    public EquipmentStats getEquipmentStats() {
        return EquipmentStats.builder()
                .defense(bootsType.getDefense())
                .immunity(bootsType.getImmunity())
                .build();
    }

    private BootsType statsType(ItemStack stack) {
        var custom = PortItemData.get(stack, DataComponents.CUSTOM_DATA);
        if (custom == null) return bootsType;
        int source = custom.copyTag().getInt(TAILORED_STATS);
        for (BootsType type : BootsType.values()) {
            if (type.getSdvId() == source) return type;
        }
        return bootsType;
    }

    public ItemStack withStatsFrom(ItemStack left, ItemStack right) {
        StardewBootsItem donor = (StardewBootsItem) right.getItem();
        BootsType stats = donor.statsType(right);
        ItemStack output = left.copyWithCount(1);
        CustomData.update(DataComponents.CUSTOM_DATA, output, tag -> {
            if (stats.getDefense() == bootsType.getDefense() && stats.getImmunity() == bootsType.getImmunity()) {
                tag.remove(TAILORED_STATS);
            } else {
                tag.putInt(TAILORED_STATS, stats.getSdvId());
            }
        });
        return output;
    }

    public EquipmentStats getEquipmentStats(ItemStack stack) {
        BootsType stats = statsType(stack);
        return EquipmentStats.builder().defense(stats.getDefense()).immunity(stats.getImmunity()).build();
    }

    @Override
    public Component getName(ItemStack stack) {
        Component base = super.getName(stack);
        return statsType(stack) == bootsType ? base : Component.translatable("gui.stardewcraft.tailoring.custom_boots", base);
    }

    @Override
    public String getItemTypeKey() {
        return "stardewcraft.type.boots";
    }

    @Override
    public int getSellPrice(ItemStack stack) {
        BootsType stats = statsType(stack);
        return 100 * (stats.getDefense() + stats.getImmunity());
    }

    @Override
    public void appendHoverText(ItemStack stack, @javax.annotation.Nullable net.minecraft.world.level.Level level, List<Component> tooltipComponents, TooltipFlag tooltipFlag) {
        super.appendHoverText(stack, level, tooltipComponents, tooltipFlag);

        BootsType stats = statsType(stack);
        if (stats.getDefense() > 0) {
            tooltipComponents.add(buildStatLine(WeaponIcons.ICON_DEFENSE,
                    "+" + stats.getDefense(), ChatFormatting.BLUE,
                    "stardewcraft.weapon.tooltip.defense"));
        }
        if (stats.getImmunity() > 0) {
            tooltipComponents.add(buildStatLine(WeaponIcons.ICON_IMMUNITY,
                    "+" + stats.getImmunity(), ChatFormatting.YELLOW,
                    "stardewcraft.tooltip.immunity_label"));
        }
    }

    @SuppressWarnings("null")
    private static MutableComponent buildStatLine(String icon, String value, ChatFormatting valueColor, String nameKey) {
        MutableComponent line = Component.empty();
        line.append(Component.literal(" "));
        line.append(WeaponIcons.icon(icon));
        line.append(Component.translatable("stardewcraft.weapon.tooltip.attr_value", value).withStyle(valueColor));
        line.append(Component.translatable(nameKey).withStyle(ChatFormatting.GRAY));
        return line;
    }
}
