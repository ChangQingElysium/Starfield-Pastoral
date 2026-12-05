package com.stardew.craft.block.utility;

import com.stardew.craft.blockentity.ModBlockEntities;
import com.stardew.craft.blockentity.SlimeIncubatorBlockEntity;
import com.stardew.craft.farm.SlimeIncubation;
import com.stardew.craft.sound.ModSounds;
import com.stardew.craft.block.shape.ModelVoxelShapeCache;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.Shapes;

public final class SlimeIncubatorBlock extends AbstractTwoBlockUtilityBlock<SlimeIncubatorBlockEntity> {
    public SlimeIncubatorBlock(Properties properties) {
        super(properties, ModelVoxelShapeCache.horizontalShapes(Shapes.or(
                        box(0,0,0,16,4,16), box(3,4,3,13,11,14), box(2,11,2,14,16,14)), Direction.SOUTH),
                ModelVoxelShapeCache.horizontalShapes(box(2,0,2,14,12,14), Direction.SOUTH));
    }

    @Override protected BlockEntityType<SlimeIncubatorBlockEntity> blockEntityType() {
        return ModBlockEntities.SLIME_INCUBATOR.get();
    }

    @Override protected SlimeIncubatorBlockEntity newMainBlockEntity(BlockPos pos, BlockState state) {
        return new SlimeIncubatorBlockEntity(pos, state);
    }

    @Override public BlockState getStateForPlacement(BlockPlaceContext context) {
        return supportedPlacement(context);
    }

    @Override public RenderShape getRenderShape(BlockState state) {
        // The idle model is split into two chunk cells. A loaded vessel animates both from its base.
        return state.getValue(WORKING) ? super.getRenderShape(state) : RenderShape.MODEL;
    }

    @Override protected SoundEvent insertSound() { return ModSounds.COIN.get(); }

    @Override protected boolean tryInsert(ItemStack stack, Level level, BlockPos pos, Player player, SlimeIncubatorBlockEntity machine) {
        return machine.insert(stack, player, false);
    }

    @Override public void onRemove(BlockState state, Level level, BlockPos pos, BlockState next, boolean moving) {
        if (!next.is(this) && state.getValue(PART) == Part.MAIN && level instanceof ServerLevel server)
            SlimeIncubation.get(server).remove(pos);
        super.onRemove(state, level, pos, next, moving);
    }
}
