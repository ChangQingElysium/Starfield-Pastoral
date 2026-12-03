package com.stardew.craft.festival.fair;

import com.google.gson.Gson;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Objects;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.phys.shapes.VoxelShape;

final class FairSceneryShapes {
    private FairSceneryShapes() {}

    static VoxelShape[] load(String name) {
        var stream = FairSceneryShapes.class.getResourceAsStream("/data/stardewcraft/fair_scenery/" + name + ".json");
        try (var reader = new InputStreamReader(Objects.requireNonNull(stream), StandardCharsets.UTF_8)) {
            double[][][] cells = new Gson().fromJson(reader, double[][][].class);
            var shapes = new VoxelShape[cells.length];
            for (int i = 0; i < cells.length; i++) {
                var shape = Shapes.empty();
                for (double[] b : cells[i]) {
                    shape = Shapes.or(shape, Block.box(b[0], b[1], b[2], b[3], b[4], b[5]));
                }
                shapes[i] = shape;
            }
            return shapes;
        } catch (Exception e) {
            throw new IllegalStateException("Cannot load fair scenery " + name, e);
        }
    }
}
