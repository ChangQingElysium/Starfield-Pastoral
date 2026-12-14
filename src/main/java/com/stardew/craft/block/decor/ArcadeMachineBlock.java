package com.stardew.craft.block.decor;

import com.stardew.craft.block.shape.ModelVoxelShapeCache;
import com.stardew.craft.block.shape.StateShapeCache;
import java.util.Set;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.shapes.BooleanOp;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/** The portable console occupies one cell. The saloon's installed racing cabinet occupies two. */
public final class ArcadeMachineBlock extends MapDecorStaticBlock implements WoodFinishFurniture {
    public static final BooleanProperty KART = BooleanProperty.create("kart");
    private static final String CONSOLE_MODEL = "stardewcraft:decor/common/arcade_machine";
    private static final CellOffset UPPER = new CellOffset(0, 1, 0);
    private static final Set<CellOffset> CABINET_CELLS = Set.of(CellOffset.ZERO, UPPER);
    private final StateShapeCache<BlockState, VoxelShape> cabinetShapes = new StateShapeCache<>();

    public ArcadeMachineBlock(Properties properties) {
        super(properties, CONSOLE_MODEL);
        registerDefaultState(defaultBlockState().setValue(KART, false).setValue(FurnitureStyle.STYLE, 0));
    }

    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(KART, FurnitureStyle.STYLE);
    }

    @Override public IntegerProperty woodFinishProperty() {
        return FurnitureStyle.STYLE;
    }

    @Override public boolean canPaintFurniture(ServerPlayer player, BlockPos root) {
        return !player.level().getBlockState(root).getValue(KART) && super.canPaintFurniture(player, root);
    }

    @Override public ItemStack getCloneItemStack(LevelReader level, BlockPos pos, BlockState state) {
        return FurnitureStyle.stack(this, state.getValue(FurnitureStyle.STYLE));
    }

    @Override protected List<ItemStack> getDrops(BlockState state, LootParams.Builder params) {
        return state.getValue(PART) == Part.MAIN
                ? List.of(FurnitureStyle.stack(this, state.getValue(FurnitureStyle.STYLE))) : List.of();
    }

    @Override protected boolean hasExtensions() {
        return true;
    }

    @Override protected Set<CellOffset> savedOffsets(BlockState state) {
        return state.getValue(KART) ? CABINET_CELLS : super.savedOffsets(state);
    }

    @Override protected boolean matchesSavedExtension(BlockState main, CellOffset offset, BlockState candidate) {
        return super.matchesSavedExtension(main, offset, candidate) && main.getValue(KART) && candidate.getValue(KART);
    }

    @Override protected CellOffset findOffsetForExtension(BlockGetter level, BlockPos pos, BlockState extension) {
        if (!extension.getValue(KART)) return null;
        var lower = level.getBlockState(pos.below());
        return lower.is(this) && lower.getValue(PART) == Part.MAIN && matchesSavedExtension(lower, UPPER, extension)
                ? UPPER : null;
    }

    @Override public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        if (!state.getValue(KART)) return super.getShape(state, level, pos, context);
        return cabinetShapes.get(state, key -> {
            var shape = rotateShapeForFacing(ModelVoxelShapeCache.shapeFromModelId(CONSOLE_MODEL + "_kart"), key.getValue(FACING));
            if (key.getValue(PART) == Part.EXTENSION) shape = shape.move(0, -1, 0);
            return Shapes.join(shape, Shapes.block(), BooleanOp.AND);
        });
    }
}
