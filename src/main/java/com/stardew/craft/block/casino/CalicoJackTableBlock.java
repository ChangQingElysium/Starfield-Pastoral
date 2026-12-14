package com.stardew.craft.block.casino;

import com.stardew.craft.port.PortItemData;
import com.stardew.craft.casino.CasinoService;
import com.stardew.craft.casino.CasinoAccessService;
import com.stardew.craft.core.ModDimensions;
import com.stardew.craft.block.decor.FurnitureStyle;
import com.stardew.craft.block.decor.WoodFinishFurniture;
import com.stardew.craft.block.shape.ModelVoxelShapeCache;
import com.stardew.craft.block.shape.StateShapeCache;
import java.util.List;
import net.minecraft.core.Direction;
import com.stardew.craft.port.net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.ItemStack;
import com.stardew.craft.port.net.minecraft.world.item.component.BlockItemStateProperties;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.BlockHitResult;

import javax.annotation.Nonnull;

/** One original table model; map builders select the 1000-coin table with high_stakes=true. */
@SuppressWarnings("null")
public final class CalicoJackTableBlock extends CasinoInteractiveBlock implements WoodFinishFurniture {
    public static final BooleanProperty HIGH_STAKES = BooleanProperty.create("high_stakes");

    private static final String MODEL = "stardewcraft:casino/calico_jack_table";
    private final StateShapeCache<Direction, VoxelShape> highShapes = new StateShapeCache<>();

    public CalicoJackTableBlock(Properties properties) {
        super(properties,
                MODEL,
                -16.0D, 0.0D, 0.0D, 16.0D, 15.0D, 32.0D,
                Kind.CALICO_JACK);
        registerDefaultState(defaultBlockState().setValue(HIGH_STAKES, false).setValue(FurnitureStyle.STYLE, 0));
    }

    @Override
    protected void createBlockStateDefinition(@Nonnull StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(HIGH_STAKES, FurnitureStyle.STYLE);
    }

    @Override public IntegerProperty woodFinishProperty() {
        return FurnitureStyle.STYLE;
    }

    @Override public boolean canPaintFurniture(ServerPlayer player, BlockPos root) {
        return (player.level().dimension() != ModDimensions.STARDEW_VALLEY
                || !CasinoAccessService.isCasinoPosition(root.getX(), root.getY(), root.getZ()))
                && super.canPaintFurniture(player, root);
    }

    private ItemStack tableItem(BlockState state) {
        var stack = FurnitureStyle.stack(this, state.getValue(FurnitureStyle.STYLE));
        if (state.getValue(HIGH_STAKES)) {
            var properties = PortItemData.getOrDefault(stack, DataComponents.BLOCK_STATE, BlockItemStateProperties.EMPTY);
            PortItemData.set(stack, DataComponents.BLOCK_STATE, properties.with(HIGH_STAKES, true));
        }
        return stack;
    }

    @Override public ItemStack getCloneItemStack(BlockGetter level, BlockPos pos, BlockState state) {
        var root = findMainPos(level, pos, state);
        return tableItem(root == null || root.equals(pos) ? state : level.getBlockState(root));
    }

    @Override public List<ItemStack> getDrops(BlockState state, LootParams.Builder params) {
        return state.getValue(PART) == Part.MAIN ? List.of(tableItem(state)) : List.of();
    }

    @Override protected ItemStack extensionRemovalDrop(Level level, BlockPos root) {
        return tableItem(level.getBlockState(root));
    }

    @Override public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        var root = findMainPos(level, pos, state);
        if (root == null) return Shapes.empty();
        // Legacy high-stakes tables only stored the stake on the main cell.
        var main = root.equals(pos) ? state : level.getBlockState(root);
        if (!main.getValue(HIGH_STAKES)) return super.getShape(state, level, pos, context);
        var shape = highShapes.get(state.getValue(FACING), facing ->
                rotateShapeForFacing(ModelVoxelShapeCache.shapeFromModelId(MODEL + "_high_stakes"), facing));
        return shape.move(root.getX() - pos.getX(), root.getY() - pos.getY(), root.getZ() - pos.getZ());
    }

    @Override
    public InteractionResult useWithoutItem(
            @Nonnull BlockState state,
            @Nonnull Level level,
            @Nonnull BlockPos pos,
            @Nonnull Player player,
            @Nonnull BlockHitResult hit
    ) {
        if (level.dimension() != ModDimensions.STARDEW_VALLEY
                || !CasinoAccessService.isCasinoPosition(pos.getX(), pos.getY(), pos.getZ())) return InteractionResult.PASS;
        if (state.getValue(PART) == Part.EXTENSION) {
            return super.useWithoutItem(state, level, pos, player, hit);
        }
        if (!level.isClientSide && player instanceof ServerPlayer serverPlayer) {
            CasinoService.openCalicoJack(serverPlayer, pos, state.getValue(HIGH_STAKES));
        }
        return InteractionResult.SUCCESS;
    }
}
