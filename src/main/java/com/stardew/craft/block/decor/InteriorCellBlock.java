package com.stardew.craft.block.decor;

import com.google.gson.Gson;
import com.google.gson.JsonArray;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.pathfinder.PathComputationType;
import net.minecraft.world.phys.shapes.BooleanOp;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Objects;

/** Prebaked geometry, movement clearance and light for a fixed interior. */
public abstract class InteriorCellBlock extends Block {
    protected record Part(int light, VoxelShape shape, boolean clear) {}
    protected static Part[] pieces(String name) {
        return load(name, JsonArray.class).asList().stream().map(entry -> {
            var row = entry.getAsJsonArray();
            var shape = Shapes.empty();
            for (var element : row.get(1).getAsJsonArray()) {
                var b = element.getAsJsonArray();
                shape = Shapes.joinUnoptimized(shape, box(b.get(0).getAsDouble(), b.get(1).getAsDouble(),
                        b.get(2).getAsDouble(), b.get(3).getAsDouble(), b.get(4).getAsDouble(), b.get(5).getAsDouble()),
                        BooleanOp.OR);
            }
            shape = shape.optimize();
            // A bedpost or planter can overhang the next cell without blocking a 0.6-wide walker.
            boolean clear = !Shapes.joinIsNotEmpty(shape, box(3.19, 0, 3.19, 12.81, 16, 12.81), BooleanOp.AND);
            return new Part(row.get(0).getAsInt(), shape, clear);
        }).toArray(Part[]::new);
    }

    private final Part[] parts;
    private final IntegerProperty piece;

    protected InteriorCellBlock(Part[] parts, IntegerProperty piece) {
        super(Properties.of().noOcclusion().strength(-1, 3600000).noLootTable().sound(SoundType.WOOD)
                .lightLevel(s -> parts[s.getValue(piece)].light()));
        this.parts = parts;
        this.piece = piece;
    }

    public static <T> T load(String name, Class<T> type) {
        String path = "/data/stardewcraft/interiors/" + name + ".json";
        try (var in = new InputStreamReader(Objects.requireNonNull(InteriorCellBlock.class.getResourceAsStream(path), path),
                StandardCharsets.UTF_8)) {
            return new Gson().fromJson(in, type);
        } catch (IOException e) {
            throw new IllegalStateException(path, e);
        }
    }

    @Override public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return parts[state.getValue(piece)].shape();
    }

    @Override public boolean isPathfindable(BlockState state, BlockGetter level, BlockPos pos, PathComputationType type) {
        return type == PathComputationType.LAND && parts[state.getValue(piece)].clear();
    }
}
