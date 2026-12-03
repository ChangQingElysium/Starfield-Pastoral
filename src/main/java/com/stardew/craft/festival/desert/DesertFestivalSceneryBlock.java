package com.stardew.craft.festival.desert;

import com.google.gson.Gson;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Objects;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.phys.shapes.BooleanOp;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/** Map-owned pieces. Each grid cell can draw several adjacent props using their native block models. */
public final class DesertFestivalSceneryBlock extends Block {
    private record Cell(double[][] boxes, int light, boolean walkThrough) {}
    private static final Cell[] CELLS = readCells();
    public static final IntegerProperty PART = IntegerProperty.create("part", 0, CELLS.length - 1);
    private static final VoxelShape[] SHAPES = new VoxelShape[CELLS.length];

    private static Cell[] readCells() {
        try (var stream = DesertFestivalSceneryBlock.class.getResourceAsStream("/data/stardewcraft/desert_festival/scenery.json");
             var reader = new InputStreamReader(Objects.requireNonNull(stream), StandardCharsets.UTF_8)) {
            return new Gson().fromJson(reader, Cell[].class);
        } catch (Exception e) {
            throw new IllegalStateException("Failed to load desert festival scenery", e);
        }
    }

    static {
        for (int i = 0; i < CELLS.length; i++) {
            VoxelShape shape = Shapes.empty();
            for (var b : CELLS[i].boxes())
                shape = Shapes.joinUnoptimized(shape, box(b[0], b[1], b[2], b[3], b[4], b[5]), BooleanOp.OR);
            SHAPES[i] = shape.optimize();
        }
    }

    public DesertFestivalSceneryBlock() {
        super(Properties.of().noOcclusion().noLootTable().strength(-1, 3600000).sound(SoundType.WOOD)
                .pushReaction(PushReaction.BLOCK).lightLevel(s -> CELLS[s.getValue(PART)].light()));
    }

    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(PART);
    }

    @Override public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPES[state.getValue(PART)];
    }

    @Override public VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return CELLS[state.getValue(PART)].walkThrough() ? Shapes.empty() : SHAPES[state.getValue(PART)];
    }

    @Override public boolean isPathfindable(BlockState state, BlockGetter pathLevel, BlockPos pathPos, net.minecraft.world.level.pathfinder.PathComputationType type) {
        return type == net.minecraft.world.level.pathfinder.PathComputationType.LAND && CELLS[state.getValue(PART)].walkThrough();
    }

    @Override public String getDescriptionId() { return "stardewcraft.festival.calendar.desertfestival"; }
}
