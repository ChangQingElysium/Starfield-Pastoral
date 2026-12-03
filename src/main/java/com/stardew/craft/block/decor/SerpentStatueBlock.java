package com.stardew.craft.block.decor;

import com.stardew.craft.port.PortItemData;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import com.stardew.craft.port.net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.ItemStack;
import com.stardew.craft.port.net.minecraft.world.item.component.BlockItemStateProperties;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/** Two mirrored carvings. Each occupied cell retains the finish of the plinth. */
public final class SerpentStatueBlock extends DesertPrizeFurniture {
    public static final BooleanProperty VIOLET = BooleanProperty.create("violet");
    private static final VoxelShape SHAPE = Shapes.or(
            box(1, 0, 2, 15, 4, 14), box(3, 4, 4, 13, 27, 13),
            box(1, 27, 1, 15, 32, 11), box(4, 32, 5, 12, 35, 12));

    public SerpentStatueBlock() {
        super(Properties.of().mapColor(MapColor.STONE).sound(SoundType.STONE).noOcclusion().strength(1.5f, 4f),
                "stardewcraft:block/cinema/serpent_statue/green_0", 1, 3, 1, Mount.FLOOR, 1, 0, 1, 15, 35, 14);
        registerDefaultState(defaultBlockState().setValue(VIOLET, false));
    }

    @Override protected VoxelShape canonicalShape() { return SHAPE; }

    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(VIOLET);
    }

    public static boolean violet(ItemStack stack) {
        return Boolean.TRUE.equals(PortItemData.getOrDefault(stack, DataComponents.BLOCK_STATE, BlockItemStateProperties.EMPTY).get(VIOLET));
    }

    public ItemStack statue(boolean violet) {
        ItemStack stack = new ItemStack(this);
        if (violet) PortItemData.set(stack, DataComponents.BLOCK_STATE, BlockItemStateProperties.EMPTY.with(VIOLET, defaultBlockState().setValue(VIOLET, true)));
        return stack;
    }

    @Override public @Nullable BlockState getStateForPlacement(BlockPlaceContext context) {
        var state = super.getStateForPlacement(context);
        return state == null ? null : state.setValue(VIOLET, violet(context.getItemInHand()));
    }

    @Override public List<ItemStack> getDrops(BlockState state, LootParams.Builder params) {
        return state.getValue(PART) == Part.MAIN ? List.of(statue(state.getValue(VIOLET))) : List.of();
    }

    @Override protected ItemStack extensionRemovalDrop(Level level, BlockPos root) {
        return statue(level.getBlockState(root).getValue(VIOLET));
    }

    @Override public ItemStack getCloneItemStack(net.minecraft.world.level.BlockGetter level, BlockPos pos, BlockState state) {
        return statue(state.getValue(VIOLET));
    }
}
