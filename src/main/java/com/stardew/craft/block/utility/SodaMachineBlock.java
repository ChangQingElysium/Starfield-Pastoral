package com.stardew.craft.block.utility;

import com.stardew.craft.blockentity.CoffeeMakerBlockEntity;
import com.stardew.craft.blockentity.UtilityDropHelper;
import com.stardew.craft.item.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluid;

import javax.annotation.Nullable;

/** Joja's take-home machine, original big craftable 117. */
public final class SodaMachineBlock extends CoffeeMakerBlock {
    public SodaMachineBlock(Properties properties) {
        super(properties, "stardewcraft:block/utility/soda_machine");
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        if (context.getLevel().isOutsideBuildHeight(context.getClickedPos().above())) return null;
        return super.getStateForPlacement(context);
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity placer, ItemStack stack) {
        super.setPlacedBy(level, pos, state, placer, stack);
        if (!level.isClientSide && level.getBlockEntity(pos) instanceof CoffeeMakerBlockEntity machine) {
            machine.refreshForToday();
        }
    }

    @Override
    protected boolean tryHarvest(Level level, BlockPos pos, Player player, CoffeeMakerBlockEntity machine) {
        machine.refreshForToday();
        if (!machine.isReady()) return false;
        var inventory = player.getInventory();
        if (inventory.getFreeSlot() < 0 && inventory.getSlotWithRemainingSpace(ModItems.JOJA_COLA.toStack()) < 0) {
            player.displayClientMessage(Component.translatable("livestock.stardewcraft.inventory_full"), true);
            return true;
        }
        return UtilityDropHelper.tryHarvest(level, pos, player, machine::isReady, machine::harvestOne, 0);
    }

    @Override
    protected boolean canBeReplaced(BlockState state, Fluid fluid) {
        return false;
    }
}
