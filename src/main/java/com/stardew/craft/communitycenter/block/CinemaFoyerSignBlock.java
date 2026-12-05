package com.stardew.craft.communitycenter.block;

import com.stardew.craft.block.shape.ModelVoxelShapeCache;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

public final class CinemaFoyerSignBlock extends Block {
    public enum Design implements StringRepresentable {
        REEL_ARROW("reel_arrow", 5), SODA_LIGHT("soda_light", 8), BRAND_PLAQUE("brand_plaque", 4),
        LOBBY_PRINT("lobby_print", 0), JOJA_LOBBY_PRINT("joja_lobby_print", 0), RETURN_GRILLE("return_grille", 0),
        JOJA_RETURN_GRILLE("joja_return_grille", 0);

        private final String id;
        private final int light;
        private final VoxelShape[] shapes;

        Design(String id, int light) {
            this.id = id;
            this.light = light;
            shapes = ModelVoxelShapeCache.horizontalShapes("stardewcraft:block/cinema/foyer_signs/" + id, Direction.NORTH);
        }

        @Override public String getSerializedName() { return id; }
    }

    public static final EnumProperty<Design> DESIGN = EnumProperty.create("design", Design.class);
    public static final DirectionProperty FACING = BlockStateProperties.HORIZONTAL_FACING;

    public CinemaFoyerSignBlock() {
        super(Properties.of().strength(-1, 3600000).noLootTable().noOcclusion().sound(SoundType.METAL)
                .lightLevel(state -> state.getValue(DESIGN).light).pushReaction(PushReaction.BLOCK));
        registerDefaultState(defaultBlockState().setValue(DESIGN, Design.REEL_ARROW).setValue(FACING, Direction.NORTH));
    }

    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, DESIGN);
    }

    @Override protected VoxelShape getShape(BlockState state, BlockGetter world, BlockPos pos, CollisionContext context) {
        return state.getValue(DESIGN).shapes[ModelVoxelShapeCache.horizontalIndex(state.getValue(FACING))];
    }

    @Override protected BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
    }

    @Override protected BlockState mirror(BlockState state, Mirror mirror) {
        return state.setValue(FACING, mirror.mirror(state.getValue(FACING)));
    }
}
