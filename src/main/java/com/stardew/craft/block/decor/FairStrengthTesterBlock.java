package com.stardew.craft.block.decor;

import com.stardew.craft.blockentity.FairStrengthTesterBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.BooleanOp;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.core.Direction;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.pathfinder.PathComputationType;
import net.minecraft.world.level.storage.loot.LootParams;

import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import java.util.List;

@SuppressWarnings("null")
public class FairStrengthTesterBlock extends MapDecorStaticBlock implements EntityBlock {
    public FairStrengthTesterBlock(Properties properties, String modelId) {
        super(properties, modelId);
    }

    @Override
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        // A client hit must belong to the block cell reported to the server.
        return Shapes.join(super.getShape(state, level, pos, context), Shapes.block(), BooleanOp.AND);
    }

    @Override
    public RenderShape getRenderShape(@Nonnull BlockState state) {
        return RenderShape.ENTITYBLOCK_ANIMATED;
    }

    @Override
    public boolean isPathfindable(@Nonnull BlockState state, BlockGetter level, BlockPos pos, @Nonnull PathComputationType type) {
        return false;
    }

    @Override
    public void onPlace(@Nonnull BlockState state, @Nonnull Level level, @Nonnull BlockPos pos,
                           @Nonnull BlockState oldState, boolean isMoving) {
        super.onPlace(state, level, pos, oldState, isMoving);
        if (level.isClientSide || state.getValue(PART) != Part.MAIN) {
            return;
        }

        Direction facing = state.getValue(FACING);
        for (CellOffset offset : occupiedOffsets(facing)) {
            if (offset.dx() == 0 && offset.dy() == 0 && offset.dz() == 0) {
                continue;
            }
            BlockPos extensionPos = pos.offset(offset.dx(), offset.dy(), offset.dz());
            BlockState extensionState = level.getBlockState(extensionPos);
            if (extensionState.is(this)
                && extensionState.getValue(PART) == Part.EXTENSION
                && extensionState.getValue(FACING) == facing) {
                continue;
            }
            if (!extensionState.canBeReplaced()) {
                continue;
            }
            level.setBlock(extensionPos, state.setValue(PART, Part.EXTENSION), 3);
        }
    }

    @Override
    @SuppressWarnings("unchecked")
    public <T extends BlockEntity> net.minecraft.world.level.block.entity.BlockEntityTicker<T> getTicker(
            Level level, BlockState state, net.minecraft.world.level.block.entity.BlockEntityType<T> type) {
        if (!(level instanceof net.minecraft.server.level.ServerLevel server) ||
                type != com.stardew.craft.blockentity.ModBlockEntities.FAIR_STRENGTH_TESTER.get()) return null;
        return (world, pos, block, machine) -> FairStrengthTesterBlockEntity.tick(server, (FairStrengthTesterBlockEntity)machine);
    }

    @Override
    @Nullable
    public BlockEntity newBlockEntity(@Nonnull BlockPos pos, @Nonnull BlockState state) {
        if (state.getValue(PART) != Part.MAIN) {
            return null;
        }
        return new FairStrengthTesterBlockEntity(pos, state);
    }

    @Override
    public List<ItemStack> getDrops(@Nonnull BlockState state, @Nonnull LootParams.Builder params) {
        return List.of();
    }
}
