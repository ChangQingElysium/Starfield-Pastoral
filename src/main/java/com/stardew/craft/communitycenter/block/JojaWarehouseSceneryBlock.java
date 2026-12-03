package com.stardew.craft.communitycenter.block;

import com.google.gson.Gson;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Objects;

/** Fixed stock in CommunityCenter_Joja. Each cell's model and solid bounds share a layout. */
public class JojaWarehouseSceneryBlock extends Block {
    private static final VoxelShape[] SHAPES = readShapes("warehouse_shapes");
    public static final IntegerProperty PIECE = IntegerProperty.create("piece", 0, SHAPES.length - 1);

    public JojaWarehouseSceneryBlock() {
        super(Properties.of().noOcclusion().noLootTable().strength(-1, 3600000)
                .sound(SoundType.WOOD).pushReaction(PushReaction.BLOCK));
    }
    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(PIECE);
    }
    @Override protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPES[state.getValue(PIECE)];
    }
    protected static VoxelShape[] readShapes(String file) {
        var stream = JojaWarehouseSceneryBlock.class.getResourceAsStream("/data/stardewcraft/communitycenter/" + file + ".json");
        try (var reader = new InputStreamReader(Objects.requireNonNull(stream), StandardCharsets.UTF_8)) {
            var boxes = new Gson().fromJson(reader, double[][][].class);
            var shapes = new VoxelShape[boxes.length];
            for (int i = 0; i < boxes.length; i++) {
                var shape = Shapes.empty();
                for (var b : boxes[i]) shape = Shapes.or(shape, Block.box(b[0],b[1],b[2],b[3],b[4],b[5]));
                shapes[i] = shape.optimize();
            }
            return shapes;
        } catch (java.io.IOException e) {
            throw new IllegalStateException("Cannot read warehouse fixture bounds", e);
        }
    }
}
