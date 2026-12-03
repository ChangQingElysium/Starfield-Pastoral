package com.stardew.craft.festival;

import com.google.gson.Gson;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Objects;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.level.pathfinder.PathComputationType;
import net.minecraft.world.phys.shapes.BooleanOp;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/** A venue-owned model split into grid cells, each with local lighting and collision. */
public abstract class FestivalSceneryBlock extends Block {
    public static final DirectionProperty FACING = BlockStateProperties.HORIZONTAL_FACING;
    private record Part(double[][] boxes, int light, boolean passable) {}

    protected static final class Palette {
        private final Part[] parts;
        final IntegerProperty property;
        private final VoxelShape[][] shapes;

        public Palette(String path) {
            try (var stream = FestivalSceneryBlock.class.getResourceAsStream(path);
                 var reader = new InputStreamReader(Objects.requireNonNull(stream), StandardCharsets.UTF_8)) {
                parts = new Gson().fromJson(reader, Part[].class);
            } catch (Exception ex) {
                throw new IllegalStateException("Cannot load scenery shapes from " + path, ex);
            }
            property = IntegerProperty.create("part", 0, parts.length - 1);
            shapes = new VoxelShape[parts.length][4];
            for (int i = 0; i < parts.length; i++) {
                Direction facing = Direction.NORTH;
                VoxelShape shape = Shapes.empty();
                for (double[] b : parts[i].boxes()) {
                    shape = Shapes.joinUnoptimized(shape, box(b[0], b[1], b[2], b[3], b[4], b[5]), BooleanOp.OR);
                }
                for (int turn = 0; turn < 4; turn++) {
                    shapes[i][facing.get2DDataValue()] = shape.optimize();
                    VoxelShape[] next = { Shapes.empty() };
                    shape.forAllBoxes((x0,y0,z0,x1,y1,z1) -> next[0] = Shapes.joinUnoptimized(next[0],
                            Shapes.box(1-z1,y0,x0,1-z0,y1,x1), BooleanOp.OR));
                    shape = next[0];
                    facing = facing.getClockWise();
                }
            }
        }

        private Part part(BlockState state) { return parts[state.getValue(property)]; }
    }

    protected FestivalSceneryBlock(Palette palette, SoundType sound) {
        super(Properties.of().noOcclusion().noLootTable().strength(-1, 3600000).sound(sound)
                .pushReaction(PushReaction.BLOCK).lightLevel(s -> palette.part(s).light()));
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(palette.property, 0));
    }

    // Block constructs its state definition before subclass instance fields are set.
    protected abstract Palette palette();

    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(palette().property, FACING);
    }
    @Override public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        Palette p = palette();
        return p.shapes[state.getValue(p.property)][state.getValue(FACING).get2DDataValue()];
    }
    @Override public VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return palette().part(state).passable() ? Shapes.empty() : getShape(state, level, pos, context);
    }
    @Override public boolean isPathfindable(BlockState state, BlockGetter level, BlockPos pos, PathComputationType type) {
        Part part = palette().part(state);
        return type == PathComputationType.LAND && (part.passable() || part.boxes().length == 0);
    }
    @Override public BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
    }
    @Override public BlockState mirror(BlockState state, Mirror mirror) {
        return rotate(state, mirror.getRotation(state.getValue(FACING)));
    }
}
