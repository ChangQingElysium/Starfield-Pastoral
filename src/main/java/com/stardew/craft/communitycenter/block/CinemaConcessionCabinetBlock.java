package com.stardew.craft.communitycenter.block;

import com.stardew.craft.block.shape.ModelVoxelShapeCache;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/** The fixed service counter below the till, paper goods and snack displays. */
public final class CinemaConcessionCabinetBlock extends Block {
    public enum Section implements StringRepresentable {
        RUN("run"), DISPLAY("display"), BEND("bend"), END("end");

        private final String id;
        private final VoxelShape[] jojaShapes;
        private final VoxelShape[] communityShapes;

        Section(String id) {
            this.id = id;
            this.jojaShapes = ModelVoxelShapeCache.horizontalShapes(
                    "stardewcraft:block/cinema/concession_cabinet/" + id, Direction.NORTH);
            this.communityShapes = ModelVoxelShapeCache.horizontalShapes(
                    "stardewcraft:block/cinema/concession_cabinet/community/" + id, Direction.NORTH);
        }

        @Override public String getSerializedName() { return id; }
    }

    public static final BooleanProperty COMMUNITY = BooleanProperty.create("community");
    public static final DirectionProperty FACING = BlockStateProperties.HORIZONTAL_FACING;
    public static final EnumProperty<Section> SECTION = EnumProperty.create("section", Section.class);

    public CinemaConcessionCabinetBlock() {
        super(Properties.of().strength(-1, 3600000).noOcclusion().noLootTable()
                .sound(SoundType.METAL).pushReaction(PushReaction.BLOCK));
        registerDefaultState(defaultBlockState().setValue(SECTION, Section.RUN).setValue(FACING, Direction.NORTH).setValue(COMMUNITY, false));
    }

    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(SECTION, FACING, COMMUNITY);
    }

    @Override protected BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
    }

    @Override protected VoxelShape getShape(BlockState state, BlockGetter reader, BlockPos pos, CollisionContext context) {
        var section = state.getValue(SECTION);
        var shapes = state.getValue(COMMUNITY) ? section.communityShapes : section.jojaShapes;
        return shapes[ModelVoxelShapeCache.horizontalIndex(state.getValue(FACING))];
    }
}
