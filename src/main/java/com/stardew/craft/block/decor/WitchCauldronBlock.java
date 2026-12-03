package com.stardew.craft.block.decor;

import java.util.ArrayList;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.BarrelBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.shapes.BooleanOp;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/** The empty iron vessel beside the ink table in WitchHut. */
public final class WitchCauldronBlock extends MapDecorStaticBlock {
    private static final BlockPos HUT_POS = new BlockPos(45, 40, -246);
    private static final IntegerProperty CELL = IntegerProperty.create("cell", 0, 7);

    private static final VoxelShape SHELL = Shapes.join(
            Shapes.or(Block.box(3, 0, 9, 29, 16, 23), Block.box(5, 0, 5, 27, 16, 27),
                    Block.box(9, 0, 3, 23, 16, 29), Block.box(4, 16, 11, 28, 19, 21),
                    Block.box(6, 16, 6, 26, 19, 26), Block.box(11, 16, 4, 21, 19, 28)),
            Shapes.or(Block.box(6, 7, 12, 26, 20, 20), Block.box(8, 7, 8, 24, 20, 24),
                    Block.box(12, 7, 6, 20, 20, 26)), BooleanOp.ONLY_FIRST).optimize();

    public WitchCauldronBlock(Properties properties) {
        super(properties, "stardewcraft:block/witch_hut/cauldron/part_0");
        registerDefaultState(defaultBlockState().setValue(CELL, 0));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(CELL);
    }

    @Override
    protected VoxelShape canonicalShape() {
        return SHELL;
    }

    @Override
    protected BlockState extensionState(BlockState main, BlockPos offset) {
        var local = new CellOffset(offset.getX(), offset.getY(), offset.getZ()).unrotateY(main.getValue(FACING));
        return super.extensionState(main, offset).setValue(CELL, local.dx() + 2 * local.dz() + 4 * local.dy());
    }

    public void installAtHut(ServerLevel level) {
        if (!level.hasChunkAt(HUT_POS) || !level.getBlockState(HUT_POS).is(Blocks.BARREL)) return;
        var main = defaultBlockState().setValue(FACING, Direction.NORTH);
        var cells = placementPositions(HUT_POS, Direction.NORTH);
        for (BlockPos cell : cells) {
            if (!level.hasChunkAt(cell) || !isOriginalEmptyBarrel(level, cell)) return;
            if (cell.getY() == HUT_POS.getY() && !level.getBlockState(cell.below()).is(Blocks.SPRUCE_PLANKS)) return;
        }

        var replaced = new ArrayList<BlockPos>();
        for (BlockPos cell : cells) {
            var state = cell.equals(HUT_POS) ? main : extensionState(main, cell.subtract(HUT_POS));
            if (!level.setBlock(cell, state, Block.UPDATE_CLIENTS)) {
                for (BlockPos previous : replaced) {
                    replaceStructureCell(level, previous, Blocks.BARREL.defaultBlockState()
                            .setValue(BarrelBlock.FACING, Direction.UP), Block.UPDATE_CLIENTS);
                }
                return;
            }
            replaced.add(cell);
        }
        for (BlockPos cell : cells) level.updateNeighborsAt(cell, this);
    }

    private static boolean isOriginalEmptyBarrel(ServerLevel level, BlockPos pos) {
        var state = level.getBlockState(pos);
        if (!state.is(Blocks.BARREL) || state.getValue(BarrelBlock.FACING) != Direction.UP
                || state.getValue(BarrelBlock.OPEN)
                || !(level.getBlockEntity(pos) instanceof BarrelBlockEntity barrel)) return false;
        // Read saved contents without opening a loot table or discarding custom components.
        var tag = barrel.saveWithoutMetadata(level.registryAccess());
        return Set.of("Items").containsAll(tag.getAllKeys()) && tag.getList("Items", 10).isEmpty();
    }
}
