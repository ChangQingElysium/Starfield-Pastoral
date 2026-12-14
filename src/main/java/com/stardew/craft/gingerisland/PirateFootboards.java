package com.stardew.craft.gingerisland;

import com.stardew.craft.block.ModBlocks;
import com.stardew.craft.block.shape.ModelVoxelShapeCache;
import java.util.List;
import java.util.Locale;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.phys.shapes.BooleanOp;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/** Loose timber runs painted onto Back in IslandSouthEastCave_pirates. Each run switches as a unit. */
public final class PirateFootboards extends Block {
    public enum Pattern implements StringRepresentable {
        WIDE(2, 1), LANDING(2, 1), ALONG(1, 2), TURN(2, 2);

        private final int width;
        private final VoxelShape[] shapes;

        Pattern(int width, int depth) {
            this.width = width;
            this.shapes = new VoxelShape[width * depth];
        }

        @Override public String getSerializedName() { return name().toLowerCase(Locale.ROOT); }

        VoxelShape shape(int part) {
            if (part >= shapes.length) return Shapes.empty();
            if (shapes[part] == null) {
                var whole = ModelVoxelShapeCache.requiredShape("stardewcraft:block/ginger_island/pirate_footboards_" + getSerializedName());
                if (this == ALONG) whole = ModelVoxelShapeCache.rotateY(whole, 1);
                var local = whole.move(-(part % width), 0, -(part / width));
                shapes[part] = Shapes.join(local, Shapes.block(), BooleanOp.AND);
            }
            return shapes[part];
        }
    }

    private record Run(BlockPos origin, Pattern pattern) {
        Run(int tileX, int tileZ, int floorY, Pattern pattern) {
            this(new BlockPos(233 + tileX, floorY, 1885 + tileZ), pattern);
        }

        BlockPos cell(int part) { return origin.offset(part % pattern.width, 0, part / pattern.width); }
    }

    private static final List<Run> ROUTE = List.of(
            new Run(17, 9, 51, Pattern.TURN), new Run(19, 10, 50, Pattern.WIDE),
            new Run(21, 10, 50, Pattern.WIDE), new Run(24, 9, 51, Pattern.LANDING),
            new Run(21, 11, 50, Pattern.ALONG), new Run(21, 13, 50, Pattern.ALONG),
            new Run(21, 16, 50, Pattern.ALONG), new Run(21, 18, 50, Pattern.TURN),
            new Run(25, 18, 50, Pattern.WIDE));
    public static final EnumProperty<Pattern> PATTERN = EnumProperty.create("pattern", Pattern.class);
    public static final IntegerProperty PART = IntegerProperty.create("part", 0, 3);

    public PirateFootboards() {
        super(Properties.of().sound(SoundType.WOOD).noOcclusion().strength(-1, 3600000)
                .noLootTable().pushReaction(PushReaction.BLOCK));
        registerDefaultState(defaultBlockState().setValue(PATTERN, Pattern.WIDE).setValue(PART, 0));
    }

    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(PATTERN, PART);
    }

    @Override public String getDescriptionId() { return ModBlocks.OLD_PLANK.get().getDescriptionId(); }

    @Override protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return state.getValue(PATTERN).shape(state.getValue(PART));
    }

    private static boolean supported(ServerLevel level, Run run, int part, BlockPos ground) {
        var floor = level.getBlockState(ground);
        if (floor.isFaceSturdy(level, ground, Direction.UP)) return true;
        // Only the upper (west) half of the existing entrance stairs bears the end of this diagonal.
        return run.pattern == Pattern.TURN && (part % 2 == 1) && floor.is(Blocks.SPRUCE_STAIRS)
                && floor.getValue(StairBlock.FACING) == Direction.WEST && floor.getValue(StairBlock.HALF) == Half.BOTTOM;
    }

    void updateRoom(ServerLevel level, boolean party) {
        updateRoom(level, BlockPos.ZERO, party);
    }

    void updateRoom(ServerLevel level, BlockPos offset, boolean party) {
        for (var run : ROUTE) reconcile(level, new Run(run.origin().offset(offset), run.pattern()), party);
    }

    private void reconcile(ServerLevel level, Run run, boolean party) {
        int count = run.pattern.shapes.length;
        boolean place = party;
        for (int part = 0; part < count; part++) {
            var cell = run.cell(part);
            if (!level.hasChunkAt(cell) || !level.isPositionEntityTicking(cell)) return;
            if (place) {
                var state = level.getBlockState(cell);
                place = (state.isAir() || state.is(this)) && supported(level, run, part, cell.below());
            }
        }
        for (int part = 0; part < count; part++) {
            var cell = run.cell(part);
            var existing = level.getBlockState(cell);
            if (place) {
                var desired = defaultBlockState().setValue(PATTERN, run.pattern).setValue(PART, part);
                if (existing != desired) level.setBlockAndUpdate(cell, desired);
            } else if (existing.is(this)) {
                level.removeBlock(cell, false);
            }
        }
    }
}
