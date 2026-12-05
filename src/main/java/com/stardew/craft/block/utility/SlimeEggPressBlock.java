package com.stardew.craft.block.utility;

import com.stardew.craft.blockentity.ModBlockEntities;
import com.stardew.craft.blockentity.SlimeEggPressBlockEntity;
import com.stardew.craft.blockentity.UtilityDropHelper;
import com.stardew.craft.sound.ModSounds;
import com.stardew.craft.block.shape.ModelVoxelShapeCache;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.Shapes;

public final class SlimeEggPressBlock extends AbstractTwoBlockUtilityBlock<SlimeEggPressBlockEntity> {
    public SlimeEggPressBlock(Properties properties) {
        super(properties, ModelVoxelShapeCache.horizontalShapes(Shapes.or(
                        box(0,0,0,16,5,16), box(3,5,3,13,9,13), box(6,9,6,10,16,10),
                        box(0,9,6,3,16,10), box(13,9,6,16,16,10)), Direction.SOUTH),
                ModelVoxelShapeCache.horizontalShapes(Shapes.or(
                        box(0,0,6,3,1,10), box(13,0,6,16,1,10),
                        box(6,0,6,10,3,10), box(4,3,4,12,6,12), box(2,6,2,14,11,14)), Direction.SOUTH));
    }

    @Override protected BlockEntityType<SlimeEggPressBlockEntity> blockEntityType() {
        return ModBlockEntities.SLIME_EGG_PRESS.get();
    }

    @Override protected SlimeEggPressBlockEntity newMainBlockEntity(BlockPos pos, BlockState state) {
        return new SlimeEggPressBlockEntity(pos, state);
    }

    @Override public BlockState getStateForPlacement(BlockPlaceContext context) {
        return supportedPlacement(context);
    }

    @Override public RenderShape getRenderShape(BlockState state) {
        return state.getValue(WORKING) ? super.getRenderShape(state) : RenderShape.MODEL;
    }

    @Override protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        level.playSound(null, pos, ModSounds.BUBBLES.get(), SoundSource.BLOCKS, 1, 1);
    }

    @Override protected boolean tryInsert(ItemStack stack, Level level, BlockPos pos, Player player, SlimeEggPressBlockEntity machine) {
        return machine.insert(stack, player, false);
    }

    @Override protected boolean tryHarvest(Level level, BlockPos pos, Player player, SlimeEggPressBlockEntity machine) {
        return UtilityDropHelper.tryHarvest(level, pos, player, machine::isReadyForDisplay, machine::harvest,
                UtilityDropHelper.STANDARD_MACHINE_VANILLA_XP);
    }

    @Override protected void serverTick(Level level, BlockPos pos, BlockState state, SlimeEggPressBlockEntity machine) {
        machine.tickProduction();
    }
}
