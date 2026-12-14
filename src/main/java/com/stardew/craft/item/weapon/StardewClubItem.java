package com.stardew.craft.item.weapon;

import com.stardew.craft.item.IStardewItem;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.UseAnim;
import com.stardew.craft.port.net.minecraft.world.item.component.ItemAttributeModifiers;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.core.BlockPos;
import net.minecraftforge.common.ToolActions;
import net.minecraftforge.common.ToolAction;

import java.util.List;

public class StardewClubItem extends Item implements IStardewItem, IStardewWeapon {

    private static final int CHARGE_TICKS = 20;

    private final String weaponId;
    private final WeaponData weaponData;

    public StardewClubItem(String weaponId, Properties properties) {
        super(properties);
        this.weaponId = weaponId;
        this.weaponData = WeaponRegistry.get(weaponId);
    }

    @SuppressWarnings("null")
    @Override
    public Component getName(@SuppressWarnings("null") ItemStack stack) {
        if (weaponData != null) {
            return Component.translatable(this.getDescriptionId())
                .withStyle(weaponData.getRarity().getColor());
        }
        return super.getName(stack);
    }

    @Override
    public ItemStack getDefaultInstance() {
        ItemStack stack = super.getDefaultInstance();
        ensureWeaponStats(stack);
        return stack;
    }

    @SuppressWarnings({"null", "deprecation"})
    @Override
    // PORT(1.20.1): items expose default attribute modifiers per slot instead of a default component.
    public com.google.common.collect.Multimap<net.minecraft.world.entity.ai.attributes.Attribute,
            net.minecraft.world.entity.ai.attributes.AttributeModifier> getDefaultAttributeModifiers(
            net.minecraft.world.entity.EquipmentSlot slot) {
        if (weaponData == null) {
            return super.getDefaultAttributeModifiers(slot);
        }
        return WeaponItemSupport.createAttributeModifiers(weaponId, weaponData).portModifiers(slot);
    }
    // PORT(1.20.1): MinecraftForge 1.21 only consults Item#isDamageable(stack) for repairability
    // (Item#isRepairable = canRepair && isDamageable); durability loss follows the MAX_DAMAGE component.
    // Forge 1.20.1 also routes ItemStack#isDamageableItem through it, so keep the 1.21 effect here only.
    @Override
    public boolean isRepairable(@SuppressWarnings("null") ItemStack stack) {
        return false;
    }

    @Override
    public boolean isBarVisible(@SuppressWarnings("null") ItemStack stack) {
        return false;
    }

    @Override
    public boolean hurtEnemy(@SuppressWarnings("null") ItemStack stack, @SuppressWarnings("null") LivingEntity target, @SuppressWarnings("null") LivingEntity attacker) {
        return true;
    }

    @Override
    public boolean canPerformAction(@SuppressWarnings("null") ItemStack stack, @SuppressWarnings("null") ToolAction ability) {
        return ToolActions.DEFAULT_SWORD_ACTIONS.contains(ability);
    }

    @Override
    public boolean mineBlock(@SuppressWarnings("null") ItemStack stack, @SuppressWarnings("null") Level level, @SuppressWarnings("null") BlockState state, @SuppressWarnings("null") BlockPos pos, @SuppressWarnings("null") LivingEntity entityLiving) {
        return true;
    }

    @Override
    public String getItemTypeKey() {
        if (weaponData == null) return "stardewcraft.type.weapon";
        return switch (weaponData.getWeaponType()) {
            case SWORD -> "stardewcraft.type.weapon.sword";
            case DAGGER -> "stardewcraft.type.weapon.dagger";
            case CLUB -> "stardewcraft.type.weapon.club";
            case SLINGSHOT -> "stardewcraft.type.weapon.slingshot";
        };
    }

    @Override
    public int getSellPrice(ItemStack stack) {
        return weaponData == null ? -1 : weaponData.getLevel() * 50;
    }

    @Override
    public boolean isEnchantable(@SuppressWarnings("null") ItemStack stack) {
        return false;
    }

    @Override
    public int getEnchantmentValue() {
        return 0;
    }

    @Override
    public void appendHoverText(@SuppressWarnings("null") ItemStack stack, @javax.annotation.Nullable Level level, @SuppressWarnings("null") List<Component> tooltipComponents, @SuppressWarnings("null") TooltipFlag tooltipFlag) {
        if (weaponData != null) {
            ensureWeaponStats(stack);
            boolean expanded = net.minecraft.client.gui.screens.Screen.hasShiftDown();
            WeaponTooltipBuilder builder = new WeaponTooltipBuilder(stack, weaponData, expanded);
            tooltipComponents.addAll(builder.build());
        }
    }

    @SuppressWarnings("null")
    @Override
    public void inventoryTick(@SuppressWarnings("null") ItemStack stack, @SuppressWarnings("null") Level level, @SuppressWarnings("null") Entity entity, int slotId, boolean isSelected) {
        super.inventoryTick(stack, level, entity, slotId, isSelected);
        if (!level.isClientSide && entity instanceof net.minecraft.world.entity.player.Player) {
            ensureWeaponStats(stack);
        }
    }

    @SuppressWarnings("null")
    @Override
    public InteractionResultHolder<ItemStack> use(@SuppressWarnings("null") Level level, @SuppressWarnings("null") net.minecraft.world.entity.player.Player player, @SuppressWarnings("null") InteractionHand hand) {
        @SuppressWarnings("null")
        ItemStack stack = player.getItemInHand(hand);
        return InteractionResultHolder.pass(stack);
    }

    @Override
    public int getUseDuration(@SuppressWarnings("null") ItemStack stack) {
        return CHARGE_TICKS;
    }

    @Override
    public UseAnim getUseAnimation(@SuppressWarnings("null") ItemStack stack) {
        return UseAnim.BOW;
    }

    @SuppressWarnings("null")
    @Override
    public InteractionResultHolder<ItemStack> useSkill(Level level, net.minecraft.world.entity.player.Player player, InteractionHand hand, boolean majorSkill) {
        @SuppressWarnings("null")
        ItemStack stack = player.getItemInHand(hand);
        return InteractionResultHolder.pass(stack);
    }

    public String getWeaponId() {
        return weaponId;
    }

    public WeaponData getWeaponData() {
        return weaponData;
    }

    @SuppressWarnings("null")
    private void ensureWeaponStats(ItemStack stack) {
        WeaponItemSupport.ensureStats(stack, weaponData);
    }
}
