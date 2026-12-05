package com.stardew.craft.block.decor;

import com.stardew.craft.api.v1.world.StardewLocations;
import com.stardew.craft.blockentity.BirdHouseVisitor;
import com.stardew.craft.blockentity.ModBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.shapes.Shapes;

import javax.annotation.Nullable;

public final class BirdHouseBlock extends PaintedBookcaseBlock implements EntityBlock {
    private static final IntegerProperty SECTION = IntegerProperty.create("cell", 0, 2);

    public BirdHouseBlock(Properties properties) {
        super(properties, "bird_house/original", Shapes.or(
                box(3,0,4,13,2,12), box(5,2,5,11,4,11), box(6,4,6,10,22,10),
                box(5,22,5,11,24,11), box(2,24,3,14,26,13), box(7,26,1,9,27,4),
                box(3,26,4,6,35,12), box(10,26,4,13,35,12), box(6,26,10,10,35,12),
                box(6,26,4,10,28,6), box(6,32,4,10,35,6),
                box(.25,33,2,3,35,14), box(13,33,2,15.75,35,14),
                box(2,35,2,14,37,14), box(4,37,2,12,39,14),
                box(6,39,2,10,41,14), box(7,40,1,9,42,15)));
    }

    @Override protected IntegerProperty cellProperty() { return SECTION; }

    public static boolean outdoors(Level level, BlockPos root) {
        return StardewLocations.find(level, root).map(location -> !location.indoor())
                .orElseGet(() -> level.dimensionType().hasSkyLight() &&
                        level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, root.getX(), root.getZ()) <= root.getY()+3);
    }

    @Override public @Nullable BlockState getStateForPlacement(BlockPlaceContext context) {
        return outdoors(context.getLevel(), context.getClickedPos()) ? super.getStateForPlacement(context) : null;
    }

    @Override public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return state.getValue(PART) == Part.MAIN ? new BirdHouseVisitor(pos, state) : null;
    }

    @Override public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity placer, ItemStack stack) {
        super.setPlacedBy(level, pos, state, placer, stack);
        if (placer != null && level.getBlockEntity(pos) instanceof BirdHouseVisitor visitor) visitor.justPlaced();
    }

    @Override public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        if (level.isClientSide || type != ModBlockEntities.BIRD_HOUSE.get()) return null;
        return (world, pos, block, entity) -> ((BirdHouseVisitor) entity).tick();
    }
}
