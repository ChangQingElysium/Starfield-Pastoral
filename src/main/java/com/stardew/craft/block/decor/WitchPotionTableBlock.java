package com.stardew.craft.block.decor;

import com.stardew.craft.block.ModBlocks;
import com.stardew.craft.block.utility.OakTableBlock;
import com.stardew.craft.blockentity.TableDisplayBlockEntity;
import com.stardew.craft.network.ObjectDialogueService;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

public final class WitchPotionTableBlock extends MapDecorStaticBlock {
    private static final BlockPos SITE = new BlockPos(56, 40, -248);
    private static final IntegerProperty CELL = IntegerProperty.create("cell", 0, 6);
    private static final VoxelShape[] CELLS = {
            base(1, 1, false), base(13, 1, false), base(1, 13, true), base(13, 13, true),
            Shapes.or(Block.box(7, 0, 2, 12, 3, 6), Block.box(6, .5, 5, 10, 2.5, 11), Block.box(3, 0, 11, 9, 3, 15)),
            Shapes.or(Block.box(5.5, 0, 9.5, 12.5, 5, 14.5), Block.box(7.5, 5, 10.5, 10.5, 12, 13.5)),
            Shapes.or(Block.box(8, 0, 4, 16, 5, 10), Block.box(10.5, 5, 5.5, 13.5, 10, 8.5))
    };

    // NW, NE, SW, SE are the four ordinary spruce tabletop sections. The back-left
    // bone, back-right bottle and near-left bottle own only the three occupied cells above.
    private static VoxelShape base(int x, int z, boolean carved) {
        var shape = Shapes.or(Block.box(0, 14, 0, 16, 16, 16), Block.box(x, 0, z, x + 2, 14, z + 2));
        if (carved) shape = Shapes.or(shape, Block.box(x == 1 ? 3 : 0, 9, 12, x == 1 ? 16 : 13, 14, 14));
        return shape;
    }

    public WitchPotionTableBlock(Properties properties) {
        super(properties, "stardewcraft:block/witch_hut/potion_table/part_0");
        registerDefaultState(defaultBlockState().setValue(CELL, 0));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(CELL);
    }

    @Override
    protected VoxelShape canonicalShape() {
        var shape = Shapes.empty();
        for (int i = 0; i < CELLS.length; i++)
            shape = Shapes.or(shape, CELLS[i].move(i & 1, i >> 2, (i >> 1) & 1));
        return shape;
    }

    @Override
    protected BlockState extensionState(BlockState main, BlockPos offset) {
        var relative = new CellOffset(offset.getX(), offset.getY(), offset.getZ()).unrotateY(main.getValue(FACING));
        return super.extensionState(main, offset).setValue(CELL, relative.dx() + 2 * relative.dz() + 4 * relative.dy());
    }

    @Override
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return rotateShapeForFacing(CELLS[state.getValue(CELL)], state.getValue(FACING));
    }

    /** Buildings-layer investigations follow the object or carved face under the crosshair. */
    public static String inspection(BlockState state, BlockHitResult hit) {
        return switch (state.getValue(CELL)) {
            case 4 -> "stardewcraft.witch_hut.potion_table.bone";
            case 5, 6 -> "stardewcraft.witch_hut.potion_table.bottles";
            case 2, 3 -> hit.getDirection() == state.getValue(FACING).getOpposite()
                    ? "stardewcraft.witch_hut.potion_table.front" : null;
            default -> null;
        };
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        String key = inspection(state, hit);
        if (key == null || player.isSpectator()) return InteractionResult.PASS;
        if (player instanceof ServerPlayer reader) ObjectDialogueService.show(reader, key);
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    protected List<ItemStack> getDrops(BlockState state, LootParams.Builder params) { return List.of(); }

    public void installAtHut(ServerLevel level) {
        if (!level.hasChunkAt(SITE) || !level.getBlockState(SITE).is(ModBlocks.SPRUCE_TABLE.get())) return;
        var main = defaultBlockState();
        var original = new LinkedHashMap<BlockPos, BlockState>();
        for (var cell : placementPositions(SITE, Direction.NORTH)) {
            var state = level.getBlockState(cell);
            if (cell.getY() == SITE.getY()) {
                if (!untouchedTable(level, cell, state)) return;
            } else if (!state.isAir()) return;
            original.put(cell, state);
        }
        // The unused fourth tabletop square can also hold a player's decoration.
        if (!level.isEmptyBlock(SITE.offset(1, 1, 1))) return;
        int flags = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE;
        for (var cell : original.keySet()) {
            var state = cell.equals(SITE) ? main : extensionState(main, cell.subtract(SITE));
            if (level.setBlock(cell, state, flags)) continue;
            for (var old : original.entrySet())
                if (level.getBlockState(old.getKey()).is(this))
                    replaceStructureCell(level, old.getKey(), old.getValue(), flags);
            for (var restored : original.keySet()) level.updateNeighborsAt(restored, level.getBlockState(restored).getBlock());
            return;
        }
        for (var cell : original.keySet()) level.updateNeighborsAt(cell, this);
        var seat = SITE.offset(1, 0, 2);
        if (level.isEmptyBlock(seat) && level.getBlockState(seat.below()).is(Blocks.SPRUCE_PLANKS)) {
            level.setBlockAndUpdate(seat, ModBlocks.WITCH_POTION_STOOL.get().defaultBlockState()
                    .setValue(FACING, Direction.SOUTH));
        }
    }

    private static boolean untouchedTable(ServerLevel level, BlockPos pos, BlockState state) {
        if (!state.is(ModBlocks.SPRUCE_TABLE.get()) || state.getValue(OakTableBlock.HAS_CLOTH)
                || !level.getBlockState(pos.below()).is(Blocks.SPRUCE_PLANKS)
                || !(level.getBlockEntity(pos) instanceof TableDisplayBlockEntity table)
                || table.hasDisplayItem() || table.getFestivalSetting() != null
                || table.getClothColor() != OakTableBlock.DEFAULT_CLOTH_COLOR) return false;
        if (!Set.of("ClothColor","HasDisplayItem").containsAll(table.saveWithoutMetadata(level.registryAccess()).getAllKeys()))
            return false;
        // Leave extensions of a player-built larger table alone as well.
        return state.getValue(OakTableBlock.WEST_CONNECTED) == (pos.getX() != SITE.getX())
                && state.getValue(OakTableBlock.EAST_CONNECTED) == (pos.getX() == SITE.getX())
                && state.getValue(OakTableBlock.NORTH_CONNECTED) == (pos.getZ() != SITE.getZ())
                && state.getValue(OakTableBlock.SOUTH_CONNECTED) == (pos.getZ() == SITE.getZ());
    }
}
