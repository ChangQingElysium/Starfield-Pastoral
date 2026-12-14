package com.stardew.craft.block.utility;

import com.stardew.craft.block.decor.PaintedFurniture;
import com.stardew.craft.blockentity.CoffeeMakerBlockEntity;
import com.stardew.craft.blockentity.UtilityDropHelper;
import com.stardew.craft.event.FarmAreaProtectionEvents;
import com.stardew.craft.item.ModItems;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.material.Fluid;

import javax.annotation.Nullable;

import java.util.List;

import static com.stardew.craft.block.utility.UpholsteredChairBlock.UPHOLSTERY;

/** Joja's take-home machine, original big craftable 117. */
public final class SodaMachineBlock extends CoffeeMakerBlock implements PaintedFurniture {
    public SodaMachineBlock(Properties properties) {
        super(properties, "stardewcraft:block/utility/soda_machine");
        registerDefaultState(defaultBlockState().setValue(UPHOLSTERY, 0));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(UPHOLSTERY);
    }

    @Override
    public @Nullable BlockPos findMainPos(BlockGetter level, BlockPos pos, BlockState state) {
        BlockPos root = getMainPos(pos, state);
        BlockState main = level.getBlockState(root);
        return main.is(this) && main.getValue(PART) == Part.MAIN ? root : null;
    }

    @Override
    public List<BlockPos> placementPositions(BlockPos root, Direction facing) {
        return List.of(root, root.above());
    }

    @Override
    public BlockState displayStateAt(BlockState main, BlockPos offset) {
        return main.setValue(PART, offset.equals(BlockPos.ZERO) ? Part.MAIN : Part.EXTENSION);
    }

    @Override
    public boolean canPaintFurniture(ServerPlayer player, BlockPos root) {
        var level = player.serverLevel();
        var top = level.getBlockState(root.above());
        return player.mayBuild() && top.is(this) && top.getValue(PART) == Part.EXTENSION
                && FarmAreaProtectionEvents.canModifyDecorationAt(player, level, root)
                && FarmAreaProtectionEvents.canModifyDecorationAt(player, level, root.above());
    }

    @Override
    protected ItemStack machineDrop(BlockState state) {
        return packed(state);
    }

    @Override
    public ItemStack getCloneItemStack(LevelReader level, BlockPos pos, BlockState state) {
        return packed(state);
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
