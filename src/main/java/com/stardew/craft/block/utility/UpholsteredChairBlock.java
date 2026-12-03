package com.stardew.craft.block.utility;

import com.stardew.craft.port.PortItemData;
import com.stardew.craft.port.PortEntities;
import com.stardew.craft.block.decor.FurnitureStyle;
import com.stardew.craft.event.FarmAreaProtectionEvents;
import com.stardew.craft.network.payload.OpenSofaColorScreenPayload;
import com.stardew.craft.block.shape.ModelVoxelShapeCache;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.core.Direction;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.minecraft.core.BlockPos;
import com.stardew.craft.port.net.minecraft.core.component.DataComponents;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import com.stardew.craft.port.net.minecraft.world.item.component.BlockItemStateProperties;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.storage.loot.LootParams;
import com.stardew.craft.port.net.neoforged.neoforge.network.PacketDistributor;

/** Zero retains the artist's original fabric, including its hue changes and highlights. */
public class UpholsteredChairBlock extends FloorDiningChairBlock {
    public static final IntegerProperty UPHOLSTERY = IntegerProperty.create("upholstery", 0, WoodenChestColorPalette.size());

    public UpholsteredChairBlock(Properties properties, String model, double seatSurface) {
        super(properties, model, seatSurface - 12.0 / 16.0 + PortEntities.PLAYER_VEHICLE_ATTACHMENT.y);
        registerDefaultState(defaultBlockState().setValue(UPHOLSTERY, 0));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(UPHOLSTERY);
    }

    public static int itemFinish(ItemStack stack) {
        Integer value = PortItemData.getOrDefault(stack, DataComponents.BLOCK_STATE, BlockItemStateProperties.EMPTY).get(UPHOLSTERY);
        return value == null ? 0 : value;
    }

    private ItemStack packed(BlockState state) {
        ItemStack stack = new ItemStack(this);
        BlockItemStateProperties values = BlockItemStateProperties.EMPTY;
        if (state.getValue(UPHOLSTERY) != 0) values = values.with(UPHOLSTERY, state);
        if (state.hasProperty(FurnitureStyle.STYLE) && state.getValue(FurnitureStyle.STYLE) != 0)
            values = values.with(FurnitureStyle.STYLE, state);
        if (!values.equals(BlockItemStateProperties.EMPTY)) PortItemData.set(stack, DataComponents.BLOCK_STATE, values);
        return stack;
    }

    @Override public ItemStack getCloneItemStack(BlockGetter level, BlockPos pos, BlockState state) { return packed(state); }
    @Override public List<ItemStack> getDrops(BlockState state, LootParams.Builder params) {
        return state.getValue(PART) == Part.MAIN ? List.of(packed(state)) : List.of();
    }
    @Override protected ItemStack extensionRemovalDrop(Level level, BlockPos pos) { return packed(level.getBlockState(pos)); }

    @Override
    public InteractionResult brushWood(Level level, BlockPos pos, BlockState state, Player player) {
        BlockPos root = findMainPos(level, pos, state);
        if (root == null) return InteractionResult.FAIL;
        if (player instanceof ServerPlayer painter) {
            if (!canPaint(painter, root)) return InteractionResult.FAIL;
            BlockState main = level.getBlockState(root);
            if (player.isShiftKeyDown() && main.hasProperty(FurnitureStyle.STYLE)) {
                updateChair(level, root, main.cycle(FurnitureStyle.STYLE).setValue(UPHOLSTERY, 0));
            } else {
                PacketDistributor.sendToPlayer(painter, new OpenSofaColorScreenPayload(root, main.getValue(UPHOLSTERY) - 1));
            }
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    public void paint(ServerPlayer player, BlockPos pos, BlockState clicked, int selection) {
        Level level = player.level();
        BlockPos root = findMainPos(level, pos, clicked);
        if (root != null && canPaint(player, root) && selection >= -1 && selection < WoodenChestColorPalette.size())
            updateChair(level, root, level.getBlockState(root).setValue(UPHOLSTERY, selection + 1));
    }

    private static boolean canPaint(ServerPlayer player, BlockPos root) {
        return player.mayBuild() && FarmAreaProtectionEvents.canModifyDecorationAt(player, player.serverLevel(), root);
    }

    private void updateChair(Level level, BlockPos root, BlockState next) {
        var cells = placementPositions(root, next.getValue(FACING));
        for (var cell : cells) {
            BlockState current = level.getBlockState(cell);
            if (!current.is(this) || !root.equals(findMainPos(level, cell, current))) return;
        }
        for (var cell : cells) {
            level.setBlockAndUpdate(cell, cell.equals(root) ? next : next.setValue(PART, Part.EXTENSION));
        }
    }

    /** Two source presets of one purchasable seat. */
    public static final class WithPresets extends UpholsteredChairBlock {
        private final String alternateGeometry;
        private final Map<Direction, VoxelShape> alternateShapes = new ConcurrentHashMap<>();

        public WithPresets(Properties properties, String model, double seatSurface) {
            this(properties, model, seatSurface, null);
        }

        public WithPresets(Properties properties, String model, double seatSurface, String alternateGeometry) {
            super(properties, model, seatSurface);
            this.alternateGeometry = alternateGeometry;
            registerDefaultState(defaultBlockState().setValue(FurnitureStyle.STYLE, 0));
        }
        @Override
        public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
            VoxelShape base = super.getShape(state, level, pos, context);
            if (alternateGeometry == null || state.getValue(FurnitureStyle.STYLE) == 0 || base.isEmpty()) return base;
            VoxelShape alternate = alternateShapes.computeIfAbsent(state.getValue(FACING),
                    facing -> rotateShapeForFacing(ModelVoxelShapeCache.shapeFromModelId(alternateGeometry), facing));
            return state.getValue(PART) == Part.MAIN ? alternate : alternate.move(0, -1, 0);
        }

        @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
            super.createBlockStateDefinition(builder);
            builder.add(FurnitureStyle.STYLE);
        }
    }
}
